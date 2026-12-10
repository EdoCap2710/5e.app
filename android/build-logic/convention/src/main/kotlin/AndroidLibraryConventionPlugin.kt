import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/**
 * Android library module: shared SDK levels, lint and Kotlin settings.
 *
 * Compose is added by `fivee.android.library.compose`, Room by `fivee.android.room`.
 */
class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply(plugin("android-library"))
            pluginManager.apply(plugin("kotlin-serialization"))
            extensions.configure<LibraryExtension> {
                configureAndroid(this)
            }
        }
    }
}
