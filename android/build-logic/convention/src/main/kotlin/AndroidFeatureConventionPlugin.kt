import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

/**
 * Feature module: Compose library wired to the core modules, lifecycle, Koin and Navigation 3.
 *
 * A feature exposes its Navigation 3 route and entry, its Koin module and its screen; it never
 * depends on another feature (cross-feature navigation goes through callbacks wired in `:app`).
 */
class AndroidFeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("fivee.android.library.compose")
            dependencies {
                add("implementation", project(":core:model"))
                add("implementation", project(":core:ui"))
                add("implementation", project(":core:data"))

                add("implementation", library("androidx-lifecycle-runtime-compose"))
                add("implementation", library("androidx-lifecycle-viewmodel-compose"))
                add("implementation", library("androidx-navigation3-runtime"))
                add("implementation", library("kotlinx-serialization-json"))
                add("implementation", library("kotlinx-coroutines-android"))
                add("implementation", platform(library("koin-bom")))
                add("implementation", library("koin-android"))
                add("implementation", library("koin-compose-viewmodel"))

                add("testImplementation", library("kotlinx-coroutines-test"))
            }
        }
    }
}
