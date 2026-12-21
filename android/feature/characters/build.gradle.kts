plugins {
    alias(libs.plugins.fivee.android.feature)
}

dependencies {
    implementation(project(":core:render"))
    implementation(project(":core:rules"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3.adaptive)
    implementation(libs.androidx.compose.material3.adaptive.navigation3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.coil.compose)
}
