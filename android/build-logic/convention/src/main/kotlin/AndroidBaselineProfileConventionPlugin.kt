import androidx.baselineprofile.gradle.producer.BaselineProfileProducerExtension
import com.android.build.api.dsl.TestExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

/**
 * Macrobenchmark and baseline profile module: a self-instrumenting test APK that drives the
 * minified `:app` (the `benchmarkRelease` and `nonMinifiedRelease` build types added by the
 * baseline profile plugin) on a connected device.
 */
class AndroidBaselineProfileConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply(plugin("android-test"))
            pluginManager.apply(plugin("androidx-baselineprofile"))
            extensions.configure<TestExtension> {
                configureAndroid(this)
                defaultConfig.targetSdk = AndroidConfig.TARGET_SDK
                targetProjectPath = ":app"
                // Runs the test APK in its own process, so it can kill and restart the app under test.
                experimentalProperties["android.experimental.self-instrumenting"] = true
            }
            extensions.configure<BaselineProfileProducerExtension> {
                useConnectedDevices = true
            }
            dependencies {
                add("implementation", library("androidx-benchmark-macro-junit4"))
                add("implementation", library("androidx-test-uiautomator"))
                add("implementation", library("androidx-test-ext-junit"))
                add("implementation", library("androidx-test-runner"))
            }
        }
    }
}
