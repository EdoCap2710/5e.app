/** Release keystore location and credentials. [toString] never shows the passwords. */
internal class SigningCredentials(
    val storeFile: String,
    val storePassword: String,
    val keyAlias: String,
    val keyPassword: String,
) {
    override fun toString() = "SigningCredentials(storeFile=$storeFile, keyAlias=$keyAlias)"

    companion object {
        const val STORE_FILE = "ANDROID_KEYSTORE_FILE"
        const val STORE_PASSWORD = "ANDROID_KEYSTORE_PASSWORD"
        const val KEY_ALIAS = "ANDROID_KEY_ALIAS"
        const val KEY_PASSWORD = "ANDROID_KEY_PASSWORD"

        /** Points at a Java properties file with the keys below (the local `signing.properties`). */
        const val PROPERTIES_FILE = "ANDROID_SIGNING_PROPERTIES"

        private val FILE_KEYS =
            mapOf(
                STORE_FILE to "storeFile",
                STORE_PASSWORD to "storePassword",
                KEY_ALIAS to "keyAlias",
                KEY_PASSWORD to "keyPassword",
            )

        /**
         * Credentials from [lookup] (environment variable or Gradle property, by name) and, for values
         * [lookup] does not have, from the properties file named by [PROPERTIES_FILE]. Returns null
         * when nothing is configured, so that the release build stays unsigned; a partial
         * configuration is an error. Messages name the missing settings, never a value.
         */
        fun resolve(
            lookup: (String) -> String?,
            readPropertiesFile: (String) -> Map<String, String>,
        ): SigningCredentials? {
            val fromFile = lookup(PROPERTIES_FILE)?.let(readPropertiesFile).orEmpty()
            val values =
                FILE_KEYS.mapValues { (name, fileKey) ->
                    lookup(name)?.takeIf(String::isNotBlank) ?: fromFile[fileKey]?.takeIf(String::isNotBlank)
                }
            if (values.values.all { it == null }) return null
            val missing = values.filterValues { it == null }.keys
            require(missing.isEmpty()) { "Release signing is partly configured, missing: ${missing.joinToString()}" }

            fun value(name: String) = requireNotNull(values[name])
            return SigningCredentials(
                storeFile = value(STORE_FILE),
                storePassword = value(STORE_PASSWORD),
                keyAlias = value(KEY_ALIAS),
                keyPassword = value(KEY_PASSWORD),
            )
        }
    }
}
