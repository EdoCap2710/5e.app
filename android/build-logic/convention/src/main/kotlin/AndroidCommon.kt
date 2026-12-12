import com.android.build.api.dsl.CommonExtension
import com.android.build.api.dsl.TestExtension
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension

/** Configuration shared by Android application and library modules. */
internal fun Project.configureAndroid(android: CommonExtension) {
    android.namespace = moduleNamespace
    android.compileSdk {
        version = release(AndroidConfig.COMPILE_SDK) { minorApiLevel = AndroidConfig.COMPILE_SDK_MINOR }
    }
    android.defaultConfig.apply {
        minSdk = AndroidConfig.MIN_SDK
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    android.compileOptions.apply {
        sourceCompatibility = AndroidConfig.javaVersion
        targetCompatibility = AndroidConfig.javaVersion
    }
    android.lint.apply {
        warningsAsErrors = true
        abortOnError = true
    }
    extensions.configure<KotlinAndroidProjectExtension> {
        compilerOptions {
            jvmTarget.set(JvmTarget.fromTarget(AndroidConfig.javaVersion.toString()))
            allWarningsAsErrors.set(true)
        }
    }
    // A test module (com.android.test) is itself the test APK: it has no unit or androidTest sources.
    if (android !is TestExtension) {
        dependencies {
            add("testImplementation", library("junit"))
            add("androidTestImplementation", library("androidx-test-ext-junit"))
            add("androidTestImplementation", library("androidx-test-runner"))
        }
    }
}

/** Enables Jetpack Compose with Material 3 and the preview/test tooling. */
internal fun Project.configureCompose(android: CommonExtension) {
    pluginManager.apply(plugin("kotlin-compose"))
    android.buildFeatures.compose = true
    dependencies {
        add("implementation", platform(library("androidx-compose-bom")))
        add("implementation", library("androidx-compose-ui"))
        add("implementation", library("androidx-compose-ui-tooling-preview"))
        add("implementation", library("androidx-compose-material3"))
        add("debugImplementation", library("androidx-compose-ui-tooling"))
        add("androidTestImplementation", platform(library("androidx-compose-bom")))
        add("androidTestImplementation", library("androidx-compose-ui-test-junit4"))
        add("debugImplementation", library("androidx-compose-ui-test-manifest"))
    }
}
