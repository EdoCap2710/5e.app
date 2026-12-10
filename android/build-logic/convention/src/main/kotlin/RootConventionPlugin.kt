import com.diffplug.gradle.spotless.SpotlessExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/** Root project: one Spotless (ktlint) configuration for every Kotlin source and build script. */
class RootConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply(plugin("spotless"))
            val ktlintVersion = libs.findVersion("ktlint").get().requiredVersion
            val excluded = listOf("**/build/**", "**/.gradle/**", "**/.kotlin/**")
            extensions.configure<SpotlessExtension> {
                kotlin {
                    target("**/*.kt")
                    targetExclude(excluded)
                    ktlint(ktlintVersion)
                }
                kotlinGradle {
                    target("**/*.gradle.kts")
                    targetExclude(excluded)
                    ktlint(ktlintVersion)
                }
            }
        }
    }
}
