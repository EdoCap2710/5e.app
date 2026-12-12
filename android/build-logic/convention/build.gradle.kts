plugins {
    `kotlin-dsl`
}

group = "io.github.edocap2710.fiveeapp.buildlogic"

dependencies {
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.kotlin.gradlePlugin)
    compileOnly(libs.kotlin.composeGradlePlugin)
    compileOnly(libs.kotlin.serializationGradlePlugin)
    compileOnly(libs.ksp.gradlePlugin)
    compileOnly(libs.room3.gradlePlugin)
    compileOnly(libs.spotless.gradlePlugin)
    compileOnly(libs.baselineprofile.gradlePlugin)
    testImplementation(libs.junit)
}

gradlePlugin {
    plugins {
        register("androidApplication") {
            id = "fivee.android.application"
            implementationClass = "AndroidApplicationConventionPlugin"
        }
        register("androidLibrary") {
            id = "fivee.android.library"
            implementationClass = "AndroidLibraryConventionPlugin"
        }
        register("androidLibraryCompose") {
            id = "fivee.android.library.compose"
            implementationClass = "AndroidLibraryComposeConventionPlugin"
        }
        register("androidRoom") {
            id = "fivee.android.room"
            implementationClass = "AndroidRoomConventionPlugin"
        }
        register("androidFeature") {
            id = "fivee.android.feature"
            implementationClass = "AndroidFeatureConventionPlugin"
        }
        register("androidBaselineProfile") {
            id = "fivee.android.baselineprofile"
            implementationClass = "AndroidBaselineProfileConventionPlugin"
        }
        register("jvmLibrary") {
            id = "fivee.jvm.library"
            implementationClass = "JvmLibraryConventionPlugin"
        }
        register("root") {
            id = "fivee.root"
            implementationClass = "RootConventionPlugin"
        }
    }
}
