package io.github.edocap2710.fiveeapp.core.data.update

import io.github.edocap2710.fiveeapp.core.data.db.InstalledDatabaseInfo
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * [DataUpdater] against an in-memory release server. Gzip stands in for zstd (the codec is injected),
 * so a truncated or garbage download fails to decode exactly like a corrupt `.zst` would.
 */
class DataUpdaterTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val schema = 2
    private val buildId = 20261211120000
    private val tag = "data-s2-v2.42.0-$buildId"
    private val database = "content of build $buildId".repeat(50).toByteArray()
    private val compressed = gzip(database)

    private val databases: File get() = File(folder.root, "databases").apply { mkdirs() }
    private val staged: File get() = File(databases, "5e.sqlite.staged")
    private val downloads: File get() = File(folder.root, "no_backup/data-update")

    /** URL -> body served by the fake server; a missing URL is a network error. */
    private val server = mutableMapOf<String, ByteArray>()
    private var current: Long? = 20261201000000
    private var inspected: InstalledDatabaseInfo? =
        InstalledDatabaseInfo(
            schemaVersion = schema,
            buildId = buildId,
            metaSchemaVersion = schema,
            dataVersion = "v2.42.0+$buildId",
        )
    private var roomValid = true
    private var freeSpace = Long.MAX_VALUE

    private val verifier =
        object : DatabaseVerifier {
            override fun inspect(file: File): InstalledDatabaseInfo? = inspected

            override suspend fun passesRoomValidation(file: File): Boolean {
                // Like Room 3, which keeps a lock file next to every database it opens.
                File(file.path + ".lck").writeText("")
                return roomValid
            }
        }

    private fun updater() =
        DataUpdater(
            releasesUrl = RELEASES_URL,
            http = { url -> server[url]?.inputStream() ?: throw IOException("404 $url") },
            decompressor = { input -> GZIPInputStream(input) },
            verifier = verifier,
            currentBuildId = { current },
            staged = staged,
            downloadDirectory = downloads,
            schemaVersion = schema,
            freeBytes = { freeSpace },
        )

    private fun publish(
        manifest: String = manifest(),
        file: ByteArray = compressed,
        releaseTag: String = tag,
    ) {
        server[RELEASES_URL] =
            """
            [{"tag_name": "$releaseTag", "draft": false, "prerelease": false, "assets": [
              {"name": "manifest.json", "browser_download_url": "$BASE/$releaseTag/manifest.json", "size": 1},
              {"name": "5e.sqlite.zst", "browser_download_url": "$BASE/$releaseTag/5e.sqlite.zst", "size": 1}
            ]}]
            """.trimIndent().toByteArray()
        server["$BASE/$releaseTag/manifest.json"] = manifest.toByteArray()
        server["$BASE/$releaseTag/5e.sqlite.zst"] = file
    }

    private fun manifest(
        schemaVersion: Int = schema,
        manifestBuildId: Long = buildId,
        dbSize: Long = database.size.toLong(),
        dbSha: String = sha256(database),
        fileSize: Long = compressed.size.toLong(),
        fileSha: String = sha256(compressed),
        compression: String = "zstd",
    ) = """
        {"schema_version": $schemaVersion, "build_id": $manifestBuildId,
         "data_version": "v2.42.0+$manifestBuildId", "upstream_tag": "v2.42.0",
         "built_at": "2026-12-11T12:00:00Z",
         "db": {"size": $dbSize, "sha256": "$dbSha"},
         "file": {"name": "5e.sqlite.zst", "url": "$BASE/$tag/5e.sqlite.zst", "compression": "$compression",
                  "size": $fileSize, "sha256": "$fileSha"}}
        """.trimIndent()

    private suspend fun run(): UpdateOutcome = updater().run()

    private suspend fun assertRejected(failure: UpdateFailure) {
        assertEquals(UpdateOutcome.Failed(failure), run())
        assertFalse("nothing staged", staged.exists())
        assertNoPartialFiles()
    }

    private fun assertNoPartialFiles() {
        assertEquals(listOfNotNull(staged.name.takeIf { staged.exists() }), databases.list()?.toList().orEmpty())
        assertEquals(emptyList<String>(), downloads.list()?.toList().orEmpty())
    }

    @Test
    fun newerReleaseIsDownloadedVerifiedAndStaged() =
        runTest {
            publish()
            val progress = mutableListOf<UpdateProgress>()

            val outcome = updater().run { progress += it }

            assertEquals(UpdateOutcome.Staged("v2.42.0+$buildId"), outcome)
            assertTrue(staged.readBytes().contentEquals(database))
            assertNoPartialFiles()
            assertEquals(UpdateProgress.Checking, progress.first())
            assertEquals(
                UpdateProgress.Downloading(compressed.size.toLong(), compressed.size.toLong()),
                progress[
                    progress.size -
                        2,
                ],
            )
            assertEquals(UpdateProgress.Verifying, progress.last())
        }

    @Test
    fun firstDownloadWithNoDatabaseAtAllIsStaged() =
        runTest {
            current = null
            publish()

            assertEquals(UpdateOutcome.Staged("v2.42.0+$buildId"), run())
        }

    @Test
    fun releaseNotNewerThanTheCurrentDataIsUpToDate() =
        runTest {
            current = buildId
            publish()

            assertEquals(UpdateOutcome.UpToDate, run())
            assertFalse(staged.exists())
        }

    @Test
    fun onlyANewerSchemaPublishedNeedsAnAppUpdate() =
        runTest {
            publish(releaseTag = "data-s3-v2.50.0-20270101000000")

            assertEquals(UpdateOutcome.AppUpdateRequired, run())
        }

    @Test
    fun manifestOfAnotherSchemaIsRejected() =
        runTest {
            publish(manifest = manifest(schemaVersion = 3))

            assertRejected(UpdateFailure.SchemaMismatch)
        }

    @Test
    fun manifestOlderThanTheCurrentDataIsRejected() =
        runTest {
            current = 20261205000000
            publish(manifest = manifest(manifestBuildId = 20261204000000))

            assertRejected(UpdateFailure.NotNewer)
        }

    @Test
    fun manifestDisagreeingWithItsTagIsRejected() =
        runTest {
            publish(manifest = manifest(manifestBuildId = buildId + 1))

            assertRejected(UpdateFailure.InvalidResponse)
        }

    @Test
    fun unknownCompressionIsRejected() =
        runTest {
            publish(manifest = manifest(compression = "xz"))

            assertRejected(UpdateFailure.InvalidResponse)
        }

    @Test
    fun downloadOfTheWrongSizeIsRejected() =
        runTest {
            publish(manifest = manifest(fileSize = compressed.size - 1L))

            assertRejected(UpdateFailure.SizeMismatch)
        }

    @Test
    fun downloadWithTheWrongChecksumIsRejected() =
        runTest {
            publish(manifest = manifest(fileSha = "0".repeat(64)))

            assertRejected(UpdateFailure.ChecksumMismatch)
        }

    @Test
    fun decompressedDatabaseOfTheWrongSizeIsRejected() =
        runTest {
            publish(manifest = manifest(dbSize = database.size + 1L))

            assertRejected(UpdateFailure.SizeMismatch)
        }

    @Test
    fun decompressedDatabaseWithTheWrongChecksumIsRejected() =
        runTest {
            publish(manifest = manifest(dbSha = "f".repeat(64)))

            assertRejected(UpdateFailure.ChecksumMismatch)
        }

    @Test
    fun corruptDownloadIsRejected() =
        runTest {
            val garbage = "not a compressed database".toByteArray()
            publish(manifest = manifest(fileSize = garbage.size.toLong(), fileSha = sha256(garbage)), file = garbage)

            assertRejected(UpdateFailure.CorruptFile)
        }

    @Test
    fun unreadableDatabaseIsRejected() =
        runTest {
            inspected = null
            publish()

            assertRejected(UpdateFailure.CorruptFile)
        }

    @Test
    fun databaseWhoseMetaDisagreesWithTheManifestIsRejected() =
        runTest {
            val good = inspected!!
            listOf(
                good.copy(schemaVersion = 3),
                good.copy(metaSchemaVersion = null),
                good.copy(buildId = buildId - 1),
                good.copy(dataVersion = "v2.41.0+$buildId"),
            ).forEach { info ->
                inspected = info
                publish()

                assertRejected(UpdateFailure.InvalidDatabase)
            }
        }

    @Test
    fun databaseRejectedByRoomIsRejected() =
        runTest {
            roomValid = false
            publish()

            assertRejected(UpdateFailure.InvalidDatabase)
        }

    @Test
    fun unreachableServerIsANetworkFailure() =
        runTest {
            assertRejected(UpdateFailure.Network)
        }

    @Test
    fun missingDownloadIsANetworkFailure() =
        runTest {
            publish()
            server.remove("$BASE/$tag/5e.sqlite.zst")

            assertRejected(UpdateFailure.Network)
        }

    @Test
    fun notEnoughFreeSpaceIsAStorageFailure() =
        runTest {
            freeSpace = 1024
            publish()

            assertRejected(UpdateFailure.Storage)
        }

    @Test
    fun failedCheckKeepsAnEarlierStagedUpdate() =
        runTest {
            staged.writeText("earlier verified update")
            publish(manifest = manifest(fileSha = "0".repeat(64)))

            assertEquals(UpdateOutcome.Failed(UpdateFailure.ChecksumMismatch), run())
            assertEquals("earlier verified update", staged.readText())
            assertNoPartialFiles()
        }

    private companion object {
        const val BASE = "https://example.test/download"
        const val RELEASES_URL = "https://example.test/repos/owner/repo/releases?per_page=30"

        fun gzip(bytes: ByteArray): ByteArray =
            ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(bytes) } }.toByteArray()

        fun sha256(bytes: ByteArray): String =
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    }
}
