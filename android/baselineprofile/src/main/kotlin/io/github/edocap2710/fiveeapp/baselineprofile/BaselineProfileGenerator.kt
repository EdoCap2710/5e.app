package io.github.edocap2710.fiveeapp.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Generates the baseline profile and the startup profile of `:app`. Run on a device or emulator
 * with API 33+ (or rooted) and the app in English:
 *
 * ```
 * ./gradlew :app:generateReleaseBaselineProfile \
 *     -Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.enabledRules=BaselineProfile
 * ```
 *
 * (the argument skips the benchmarks of this module; on an emulator also add
 * `-Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.suppressErrors=EMULATOR`).
 *
 * The result is written to `app/src/release/generated/baselineProfiles/` and committed.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    /** App start-up only: also written to the startup profile, which orders the primary dex file. */
    @Test
    fun startup() =
        rule.collect(packageName = PACKAGE_NAME, includeInStartupProfile = true) {
            pressHome()
            startActivityAndWait()
        }

    /** Search typing, two big detail pages and the two longest lists. */
    @Test
    fun journeys() =
        rule.collect(packageName = PACKAGE_NAME) {
            pressHome()
            startActivityAndWait()

            searchFor("ancient red dragon", "Ancient Red Dragon")
            openEntry("Ancient Red Dragon")
            flingList(2)
            back()

            searchFor("wizard", "Wizard", kindChip = "Classes")
            openEntry("Wizard")
            flingList(2)
            back()

            openKindList("Monsters")
            flingList(3)
            back()
            openKindList("Spells")
            flingList(3)
        }
}
