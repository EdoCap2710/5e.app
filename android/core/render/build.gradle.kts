plugins {
    alias(libs.plugins.fivee.android.library.compose)
}

dependencies {
    api(project(":core:model"))
    implementation(project(":core:ui"))
}
