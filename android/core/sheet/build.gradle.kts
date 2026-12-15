plugins {
    alias(libs.plugins.fivee.android.library)
}

android {
    defaultConfig {
        consumerProguardFiles("consumer-rules.pro")
    }
}

dependencies {
    api(project(":core:rules"))
    // BouncyCastle only serves PdfBox's PublicKeySecurityHandler (PDFs encrypted for certificate holders), which
    // blank sheets never are. Leaving it out saves about 8 MB of jars and its trust-all TLS helpers (lint error).
    implementation(libs.pdfbox.android) {
        exclude(group = "org.bouncycastle")
    }
}
