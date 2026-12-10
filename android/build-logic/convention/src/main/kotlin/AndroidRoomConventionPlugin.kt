import androidx.room3.gradle.RoomExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

/** Room 3 with KSP; schemas are exported to `<module>/schemas` and committed. */
class AndroidRoomConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply(plugin("ksp"))
            pluginManager.apply(plugin("room3"))
            extensions.configure<RoomExtension> {
                schemaDirectory("$projectDir/schemas")
            }
            dependencies {
                add("implementation", library("androidx-room3-runtime"))
                add("implementation", library("androidx-sqlite-bundled"))
                add("ksp", library("androidx-room3-compiler"))
            }
        }
    }
}
