# PdfBox-Android references BouncyCastle only from PublicKeySecurityHandler (certificate-encrypted PDFs).
# :core:sheet leaves BouncyCastle out on purpose (see build.gradle.kts); PdfSheetFiller reports such PDFs as encrypted.
-dontwarn org.bouncycastle.**

# JPEG 2000 images need the optional jp2-android decoder, which PdfBox-Android does not ship. Filling a form never
# decodes page images, so the JPXFilter references stay unresolved.
-dontwarn com.gemalto.jp2.**
