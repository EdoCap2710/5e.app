package io.github.edocap2710.fiveeapp.baselineprofile

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Startup, scrolling, search and detail benchmarks of the `benchmarkRelease` build of `:app`, each
 * without ahead-of-time compilation and with the baseline profile. Run them with
 *
 * ```
 * ./gradlew :baselineprofile:connectedBenchmarkReleaseAndroidTest
 * ```
 *
 * On an emulator, add `-Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.suppressErrors=EMULATOR`:
 * its frame times are only comparable with each other, not with a real device.
 */
@RunWith(AndroidJUnit4::class)
class Benchmarks {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun startupNone() = startup(CompilationMode.None())

    @Test
    fun startupBaselineProfile() = startup(BASELINE_PROFILE)

    @Test
    fun scrollMonstersNone() = scrollList("Monsters", CompilationMode.None())

    @Test
    fun scrollMonstersBaselineProfile() = scrollList("Monsters", BASELINE_PROFILE)

    @Test
    fun scrollSpellsNone() = scrollList("Spells", CompilationMode.None())

    @Test
    fun scrollSpellsBaselineProfile() = scrollList("Spells", BASELINE_PROFILE)

    @Test
    fun searchNone() = search(CompilationMode.None())

    @Test
    fun searchBaselineProfile() = search(BASELINE_PROFILE)

    @Test
    fun detailNone() = detail(CompilationMode.None())

    @Test
    fun detailBaselineProfile() = detail(BASELINE_PROFILE)

    private fun startup(compilation: CompilationMode) =
        rule.measureRepeated(
            packageName = PACKAGE_NAME,
            metrics = listOf(StartupTimingMetric()),
            compilationMode = compilation,
            startupMode = StartupMode.COLD,
            iterations = ITERATIONS,
            setupBlock = { pressHome() },
        ) {
            startActivityAndWait()
        }

    private fun scrollList(
        kindLabel: String,
        compilation: CompilationMode,
    ) = rule.measureRepeated(
        packageName = PACKAGE_NAME,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = compilation,
        // Not COLD, which kills the process after setupBlock; setupBlock starts from a fresh process.
        startupMode = null,
        iterations = ITERATIONS,
        setupBlock = {
            killProcess()
            startActivityAndWait()
            openKindList(kindLabel)
        },
    ) {
        flingList(FLINGS)
    }

    private fun search(compilation: CompilationMode) =
        rule.measureRepeated(
            packageName = PACKAGE_NAME,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = compilation,
            // Not COLD, which kills the process after setupBlock; setupBlock starts from a fresh process.
            startupMode = null,
            iterations = ITERATIONS,
            setupBlock = {
                killProcess()
                startActivityAndWait()
                openSearch()
            },
        ) {
            typeSearch("ancient red dragon")
            waitFor(By.text("Ancient Red Dragon"))
        }

    /** Opens two of the largest entries: a monster with legendary actions and a class with its table. */
    private fun detail(compilation: CompilationMode) =
        rule.measureRepeated(
            packageName = PACKAGE_NAME,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = compilation,
            // Not COLD, which kills the process after setupBlock; setupBlock starts from a fresh process.
            startupMode = null,
            iterations = ITERATIONS,
            setupBlock = {
                killProcess()
                startActivityAndWait()
                searchFor("wizard", "Wizard", kindChip = "Classes")
            },
        ) {
            openEntry("Wizard")
            flingList(2)
        }

    private companion object {
        const val ITERATIONS = 5
        const val FLINGS = 6
        val BASELINE_PROFILE = CompilationMode.Partial(BaselineProfileMode.Require)
    }
}
