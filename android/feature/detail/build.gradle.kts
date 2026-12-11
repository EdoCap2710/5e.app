plugins {
    alias(libs.plugins.fivee.android.feature)
}

dependencies {
    implementation(project(":core:render"))
    implementation(libs.androidx.compose.material3.adaptive.navigation3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material.icons.core)
}
