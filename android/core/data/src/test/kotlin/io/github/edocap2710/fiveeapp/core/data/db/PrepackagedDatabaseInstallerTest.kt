package io.github.edocap2710.fiveeapp.core.data.db

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream

class PrepackagedDatabaseInstallerTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val target: File get() = File(folder.root, "databases/5e.sqlite")
    private val staged: File get() = File(folder.root, "databases/5e.sqlite.staged")

    /** Installed files in these tests are text: `<schema version> <build id>`. */
    private fun inspect(file: File): InstalledDatabaseInfo? {
        val parts = file.readText().split(' ')
        if (parts.size != 2) return null
        return InstalledDatabaseInfo(schemaVersion = parts[0].toInt(), buildId = parts[1].toLongOrNull())
    }

    private fun bundled(
        content: String?,
        buildId: Long?,
    ) = object : BundledDatabase {
        override fun buildId(): Long? = buildId

        override fun open(): InputStream? = content?.let { ByteArrayInputStream(it.toByteArray()) }
    }

    private fun installer(bundled: BundledDatabase) =
        PrepackagedDatabaseInstaller(
            bundled = bundled,
            target = target,
            inspect = ::inspect,
            staged = staged,
            schemaVersion = 1,
        )

    private fun install(bundled: BundledDatabase) = installer(bundled).installIfNeeded()

    private fun installed(content: String) {
        target.parentFile?.mkdirs()
        target.writeText(content)
    }

    private fun staged(content: String) {
        staged.parentFile?.mkdirs()
        staged.writeText(content)
    }

    @Test
    fun firstRunCopiesTheAsset() {
        val result = install(bundled("1 200", buildId = 200))

        assertEquals(PrepackagedDatabaseInstaller.Result.Installed, result)
        assertEquals("1 200", target.readText())
    }

    @Test
    fun newerBundledBuildReplacesTheInstalledOne() {
        installed("1 100")

        val result = install(bundled("1 200", buildId = 200))

        assertEquals(PrepackagedDatabaseInstaller.Result.Installed, result)
        assertEquals("1 200", target.readText())
    }

    @Test
    fun sameOrOlderBundledBuildKeepsTheInstalledOne() {
        installed("1 300")

        assertEquals(PrepackagedDatabaseInstaller.Result.Kept, install(bundled("1 200", buildId = 200)))
        assertEquals(PrepackagedDatabaseInstaller.Result.Kept, install(bundled("1 300", buildId = 300)))
        assertEquals("1 300", target.readText())
    }

    @Test
    fun installedDatabaseOfAnotherSchemaIsReplaced() {
        installed("2 900")

        assertEquals(PrepackagedDatabaseInstaller.Result.Installed, install(bundled("1 200", buildId = 200)))
        assertEquals("1 200", target.readText())
    }

    @Test
    fun unreadableInstalledDatabaseIsReplaced() {
        installed("garbage")

        assertEquals(PrepackagedDatabaseInstaller.Result.Installed, install(bundled("1 200", buildId = 200)))
    }

    @Test
    fun missingBundledBuildIdKeepsAUsableInstalledDatabase() {
        installed("1 100")

        assertEquals(PrepackagedDatabaseInstaller.Result.Kept, install(bundled("1 200", buildId = null)))
        assertEquals("1 100", target.readText())
    }

    @Test
    fun noAssetAndNothingInstalledIsMissing() {
        assertEquals(PrepackagedDatabaseInstaller.Result.Missing, install(bundled(null, buildId = null)))
        assertFalse(target.exists())
    }

    @Test
    fun noAssetKeepsAUsableInstalledDatabase() {
        installed("1 100")

        assertEquals(PrepackagedDatabaseInstaller.Result.Kept, install(bundled(null, buildId = 200)))
    }

    @Test
    fun noAssetAndAnUnusableInstalledDatabaseIsMissing() {
        installed("2 100")

        assertEquals(PrepackagedDatabaseInstaller.Result.Missing, install(bundled(null, buildId = null)))
    }

    @Test
    fun swapRemovesStaleJournalsAndTemporaryFiles() {
        installed("1 100")
        val wal = File(target.parentFile, "5e.sqlite-wal").apply { writeText("old") }

        install(bundled("1 200", buildId = 200))

        assertFalse(wal.exists())
        assertEquals(listOf("5e.sqlite"), target.parentFile?.list()?.toList())
    }

    @Test
    fun stagedUpdateNewerThanInstalledAndBundledIsMovedIntoPlace() {
        installed("1 100")
        staged("1 300")

        assertEquals(PrepackagedDatabaseInstaller.Result.AppliedUpdate, install(bundled("1 200", buildId = 200)))
        assertEquals("1 300", target.readText())
        assertFalse(staged.exists())
    }

    @Test
    fun stagedUpdateIsAppliedWhenNothingIsInstalledOrBundled() {
        staged("1 300")

        assertEquals(PrepackagedDatabaseInstaller.Result.AppliedUpdate, install(bundled(null, buildId = null)))
        assertEquals("1 300", target.readText())
    }

    @Test
    fun stagedUpdateTiedWithTheBundledOneIsMovedRatherThanCopied() {
        installed("1 100")
        staged("1 200")

        assertEquals(
            PrepackagedDatabaseInstaller.Result.AppliedUpdate,
            install(bundled("1 200 bundled", buildId = 200)),
        )
        assertEquals("1 200", target.readText())
    }

    @Test
    fun newerBundledDatabaseBeatsAStagedUpdate() {
        installed("1 100")
        staged("1 200")

        assertEquals(PrepackagedDatabaseInstaller.Result.Installed, install(bundled("1 300", buildId = 300)))
        assertEquals("1 300", target.readText())
        assertFalse(staged.exists())
    }

    @Test
    fun stagedUpdateNotNewerThanTheInstalledOneIsDeleted() {
        installed("1 300")
        staged("1 300")

        assertEquals(PrepackagedDatabaseInstaller.Result.Kept, install(bundled("1 200", buildId = 200)))
        assertEquals("1 300", target.readText())
        assertFalse(staged.exists())
    }

    @Test
    fun stagedUpdateOfAnotherSchemaOrUnreadableIsDeleted() {
        installed("1 100")
        staged("2 900")

        assertEquals(PrepackagedDatabaseInstaller.Result.Kept, install(bundled(null, buildId = null)))
        assertFalse(staged.exists())

        staged("garbage")
        assertEquals(PrepackagedDatabaseInstaller.Result.Kept, install(bundled(null, buildId = null)))
        assertEquals("1 100", target.readText())
        assertFalse(staged.exists())
    }

    @Test
    fun currentBuildIdIsTheHighestOfInstalledStagedAndBundled() {
        assertEquals(null, installer(bundled(null, buildId = null)).currentBuildId())

        installed("1 100")
        assertEquals(200L, installer(bundled("1 200", buildId = 200)).currentBuildId())

        staged("1 300")
        assertEquals(300L, installer(bundled("1 200", buildId = 200)).currentBuildId())

        staged("2 900")
        assertEquals(100L, installer(bundled(null, buildId = null)).currentBuildId())
    }
}
