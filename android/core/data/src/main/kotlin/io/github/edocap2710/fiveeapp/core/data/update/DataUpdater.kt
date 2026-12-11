package io.github.edocap2710.fiveeapp.core.data.update

import io.github.edocap2710.fiveeapp.core.data.db.InstalledDatabaseInfo
import io.github.edocap2710.fiveeapp.core.data.db.SCHEMA_VERSION
import io.github.edocap2710.fiveeapp.core.data.db.deleteSideFiles
import io.github.edocap2710.fiveeapp.core.data.db.deleteWithSideFiles
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

/** Opens an HTTP GET body; throws [IOException] on a transport error or a non-2xx status. */
internal fun interface UpdateHttp {
    fun open(url: String): InputStream
}

/** Wraps a compressed stream into a decompressing one; decoding errors surface as [IOException]. */
internal fun interface Decompressor {
    fun decompress(input: InputStream): InputStream
}

/** Checks of a decompressed database that need SQLite and Room (contract §8.2). */
internal interface DatabaseVerifier {
    /** Reads `PRAGMA user_version` and `meta`; `null` when the file is not a readable database. */
    fun inspect(file: File): InstalledDatabaseInfo?

    /** Opens [file] with Room, which validates every table against the entities. */
    suspend fun passesRoomValidation(file: File): Boolean
}

/** What a data update check ended with. */
sealed interface UpdateOutcome {
    /** No newer data of the app's schema is published. */
    data object UpToDate : UpdateOutcome

    /** Nothing newer for this app, but data of a newer schema exists: updating the app gets it. */
    data object AppUpdateRequired : UpdateOutcome

    /** A newer database was downloaded and verified; it is applied at the next start. */
    data class Staged(
        val dataVersion: String,
    ) : UpdateOutcome

    /** The check stopped; the current database is kept. */
    data class Failed(
        val failure: UpdateFailure,
    ) : UpdateOutcome
}

/** What a running check is doing. */
sealed interface UpdateProgress {
    data object Checking : UpdateProgress

    data class Downloading(
        val bytesRead: Long,
        val totalBytes: Long,
    ) : UpdateProgress

    data object Verifying : UpdateProgress
}

/**
 * Finds, downloads and verifies a newer content database (decision-data-updates.md, contract §8.2).
 *
 * Steps: list the releases at [releasesUrl], pick the newest of this schema ([selectDataRelease]),
 * read its `manifest.json`, download the compressed file while hashing it, decompress it next to
 * [staged] while hashing the output, check `PRAGMA user_version`/`meta` and Room validation, then
 * rename it to [staged] in one atomic move. [PrepackagedDatabaseInstaller][io.github.edocap2710.fiveeapp.core.data.db.PrepackagedDatabaseInstaller]
 * moves it into place at the next start. Any failed rule deletes the partial files and keeps the
 * current database; nothing here touches the installed file or the user database.
 *
 * [currentBuildId] is the highest `build_id` the app has (installed, staged or bundled): a release
 * must be newer. [freeBytes] is the space the app may still use on the volume of a directory.
 * Blocking I/O: call from a background dispatcher.
 */
internal class DataUpdater(
    private val releasesUrl: String,
    private val http: UpdateHttp,
    private val decompressor: Decompressor,
    private val verifier: DatabaseVerifier,
    private val currentBuildId: () -> Long?,
    private val staged: File,
    private val downloadDirectory: File,
    private val freeBytes: (File) -> Long,
    private val schemaVersion: Int = SCHEMA_VERSION,
) {
    private val stagingDirectory: File get() = staged.absoluteFile.parentFile ?: error("No parent of $staged")
    private val download: File get() = File(downloadDirectory, DOWNLOAD_NAME)
    private val decompressed: File get() = File(stagingDirectory, "${staged.name}$PARTIAL_SUFFIX")

    suspend fun run(onProgress: (UpdateProgress) -> Unit = {}): UpdateOutcome {
        cleanUp()
        return try {
            onProgress(UpdateProgress.Checking)
            check(onProgress)
        } catch (e: UpdateRejectedException) {
            UpdateOutcome.Failed(e.failure)
        } catch (_: IOException) {
            // Reads are mapped where they happen; what is left is writing to local storage.
            UpdateOutcome.Failed(UpdateFailure.Storage)
        } finally {
            cleanUp()
        }
    }

    private suspend fun check(onProgress: (UpdateProgress) -> Unit): UpdateOutcome {
        val selection = selectDataRelease(GitHubRelease.parseList(fetchText(releasesUrl)), schemaVersion)
        val current = currentBuildId()
        val release = selection.latest?.takeIf { current == null || it.tag.buildId > current }
        if (release == null) {
            return if (selection.newerSchemaPublished) UpdateOutcome.AppUpdateRequired else UpdateOutcome.UpToDate
        }
        val manifestUrl = release.asset(MANIFEST_ASSET_NAME)?.downloadUrl ?: rejectResponse("No manifest asset")
        val manifest = DataManifest.parse(fetchText(manifestUrl))
        checkManifest(manifest, release, current)
        val asset = release.asset(manifest.file.name) ?: rejectResponse("No asset ${manifest.file.name}")
        if (freeBytes(stagingDirectory) < manifest.file.size + manifest.db.size + SPACE_MARGIN_BYTES) {
            throw UpdateRejectedException(UpdateFailure.Storage, "Not enough free space")
        }
        downloadVerified(asset.downloadUrl, manifest.file, onProgress)
        onProgress(UpdateProgress.Verifying)
        decompressVerified(manifest.db)
        download.delete()
        verifyDatabase(decompressed, manifest)
        deleteSideFiles(decompressed)
        deleteWithSideFiles(staged)
        Files.move(decompressed.toPath(), staged.toPath(), StandardCopyOption.ATOMIC_MOVE)
        return UpdateOutcome.Staged(manifest.dataVersion)
    }

    private fun checkManifest(
        manifest: DataManifest,
        release: DataRelease,
        current: Long?,
    ) {
        if (manifest.schemaVersion != schemaVersion) {
            throw UpdateRejectedException(
                UpdateFailure.SchemaMismatch,
                "Manifest schema ${manifest.schemaVersion}, app schema $schemaVersion",
            )
        }
        if (current != null && manifest.buildId <= current) {
            throw UpdateRejectedException(
                UpdateFailure.NotNewer,
                "Build ${manifest.buildId} is not newer than $current",
            )
        }
        if (manifest.buildId != release.tag.buildId) rejectResponse("Manifest build differs from the tag")
        if (manifest.file.compression != DataManifest.COMPRESSION_ZSTD) {
            rejectResponse("Unsupported compression ${manifest.file.compression}")
        }
    }

    private suspend fun downloadVerified(
        url: String,
        expected: DataManifest.CompressedFile,
        onProgress: (UpdateProgress) -> Unit,
    ) {
        downloadDirectory.mkdirs()
        val (size, sha256) =
            transport { http.open(url) }.use { input ->
                copyHashing(input, download, limit = expected.size, readFailure = UpdateFailure.Network) { read ->
                    onProgress(UpdateProgress.Downloading(read, expected.size))
                }
            }
        verifyDigest("download", size, sha256, expected.size, expected.sha256)
    }

    private suspend fun decompressVerified(expected: DataManifest.DatabaseDigest) {
        val (size, sha256) =
            download.inputStream().use { compressed ->
                readOrReject(UpdateFailure.CorruptFile) { decompressor.decompress(compressed) }.use { input ->
                    copyHashing(input, decompressed, limit = expected.size, readFailure = UpdateFailure.CorruptFile) {}
                }
            }
        verifyDigest("database", size, sha256, expected.size, expected.sha256)
    }

    private suspend fun verifyDatabase(
        file: File,
        manifest: DataManifest,
    ) {
        val info =
            verifier.inspect(file)
                ?: throw UpdateRejectedException(UpdateFailure.CorruptFile, "Not a readable content database")
        val agrees =
            info.schemaVersion == schemaVersion &&
                info.metaSchemaVersion == schemaVersion &&
                info.buildId == manifest.buildId &&
                info.dataVersion == manifest.dataVersion
        if (!agrees) {
            throw UpdateRejectedException(
                UpdateFailure.InvalidDatabase,
                "Database disagrees with manifest: $info",
            )
        }
        if (!verifier.passesRoomValidation(file)) {
            throw UpdateRejectedException(UpdateFailure.InvalidDatabase, "Room rejected the database")
        }
    }

    private fun verifyDigest(
        what: String,
        size: Long,
        sha256: String,
        expectedSize: Long,
        expectedSha256: String,
    ) {
        if (size != expectedSize) {
            throw UpdateRejectedException(UpdateFailure.SizeMismatch, "$what: $size bytes, expected $expectedSize")
        }
        if (!sha256.equals(expectedSha256, ignoreCase = true)) {
            throw UpdateRejectedException(UpdateFailure.ChecksumMismatch, "$what: SHA-256 mismatch")
        }
    }

    /**
     * Copies [input] into [output] and returns the byte count and SHA-256 hex. Stops one byte past
     * [limit]: a longer stream is wrong anyway and must not fill the disk. A read error is a
     * [readFailure]; a write error is left to [run] (storage).
     */
    private suspend fun copyHashing(
        input: InputStream,
        output: File,
        limit: Long,
        readFailure: UpdateFailure,
        onBytes: (Long) -> Unit,
    ): Pair<Long, String> {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(BUFFER_BYTES)
        var total = 0L
        var reported = -1L
        FileOutputStream(output).use { stream ->
            while (total <= limit) {
                currentCoroutineContext().ensureActive()
                val read = readOrReject(readFailure) { input.read(buffer) }
                if (read < 0) break
                digest.update(buffer, 0, read)
                stream.write(buffer, 0, read)
                total += read
                val step = total * PROGRESS_STEPS / limit.coerceAtLeast(1)
                if (step != reported) {
                    reported = step
                    onBytes(total)
                }
            }
            stream.fd.sync()
        }
        return total to digest.digest().toHex()
    }

    private fun fetchText(url: String): String =
        transport { http.open(url) }.use { input -> transport { input.readBytes().decodeToString() } }

    private fun cleanUp() {
        download.delete()
        deleteWithSideFiles(decompressed)
    }

    private fun rejectResponse(message: String): Nothing =
        throw UpdateRejectedException(UpdateFailure.InvalidResponse, message)

    private companion object {
        const val DOWNLOAD_NAME = "5e.sqlite.zst.download"
        const val PARTIAL_SUFFIX = ".partial"
        const val BUFFER_BYTES = 64 * 1024
        const val PROGRESS_STEPS = 100
        const val SPACE_MARGIN_BYTES = 16L * 1024 * 1024
    }
}

/** Runs network I/O, turning transport errors into [UpdateFailure.Network]. */
private inline fun <T> transport(block: () -> T): T = readOrReject(UpdateFailure.Network, block)

/** Runs a read, turning its [IOException] into [failure]. */
private inline fun <T> readOrReject(
    failure: UpdateFailure,
    block: () -> T,
): T =
    try {
        block()
    } catch (e: IOException) {
        throw UpdateRejectedException(failure, e.message ?: "I/O error", e)
    }

private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
