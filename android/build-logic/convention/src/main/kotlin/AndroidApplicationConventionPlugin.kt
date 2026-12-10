import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/** Android application module: shared SDK levels, Compose, lint, release shrinking. */
class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply(plugin("android-application"))
            pluginManager.apply(plugin("kotlin-serialization"))
            extensions.configure<ApplicationExtension> {
                configureAndroid(this)
                namespace = BASE_PACKAGE
                configureCompose(this)
                defaultConfig.targetSdk = AndroidConfig.TARGET_SDK
                buildTypes {
                    release {
                        isMinifyEnabled = true
                        isShrinkResources = true
                        proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
                    }
                }
            }
        }
    }
}
