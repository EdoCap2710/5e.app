import com.android.build.api.dsl.CommonExtension
import com.android.build.api.dsl.TestExtension
import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test
import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.gradle.api.tasks.testing.logging.TestLogEvent
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.withType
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
        // Building a tag again must give the same result: what came out since is told, but is no error.
        if (providers.gradleProperty("fivee.pinnedVersions").isPresent) informational += VERSION_CHECKS
    }
    configureTestReports()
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

/** Lint checks whose result depends on what was published today, not on the code. */
private val VERSION_CHECKS = setOf("AndroidGradlePluginVersion", "GradleDependency", "NewerVersionAvailable")

/** A failed test tells its reason in the output of the build, also with `--quiet`. */
internal fun Project.configureTestReports() {
    tasks.withType<Test>().configureEach {
        testLogging {
            quiet {
                events(TestLogEvent.FAILED)
                exceptionFormat = TestExceptionFormat.FULL
            }
        }
    }
}

/**
 * Enables Jetpack Compose with Material 3, the previews and the UI tests, which run on the JVM with Robolectric among
 * the unit tests: `scripts/check.sh` runs them, while what is in `androidTest` it only compiles.
 */
internal fun Project.configureCompose(android: CommonExtension) {
    pluginManager.apply(plugin("kotlin-compose"))
    android.buildFeatures.compose = true
    android.testOptions.unitTests.isIncludeAndroidResources = true
    android.sourceSets
        .getByName("test")
        .resources
        .srcDir(rootProject.file("config/robolectric"))
    dependencies {
        add("implementation", platform(library("androidx-compose-bom")))
        add("implementation", library("androidx-compose-ui"))
        add("implementation", library("androidx-compose-ui-tooling-preview"))
        add("implementation", library("androidx-compose-material3"))
        add("debugImplementation", library("androidx-compose-ui-tooling"))
        add("testImplementation", platform(library("androidx-compose-bom")))
        add("testImplementation", library("androidx-compose-ui-test-junit4"))
        add("testImplementation", library("androidx-test-ext-junit"))
        add("testImplementation", library("robolectric"))
        add("debugImplementation", library("androidx-compose-ui-test-manifest"))
    }
}
