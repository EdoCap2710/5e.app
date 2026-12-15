plugins {
    alias(libs.plugins.fivee.android.library)
    alias(libs.plugins.fivee.android.room)
}

android {
    defaultConfig {
        consumerProguardFiles("consumer-rules.pro")
    }
}

dependencies {
    api(project(":core:model"))
    api(project(":core:rules"))
    implementation(project(":core:sheet"))
    implementation(platform(libs.koin.bom))
    implementation(libs.koin.android)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)
    // The Android AAR (native decoder per ABI); the default jar carries desktop libraries only.
    implementation(libs.zstd.jni) { artifact { type = "aar" } }

    testImplementation(libs.kotlinx.coroutines.test)
}
