import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class SigningCredentialsTest {
    private val fileContents =
        mapOf(
            "storeFile" to "/keys/release.jks",
            "storePassword" to "file-store-secret",
            "keyAlias" to "file-alias",
            "keyPassword" to "file-key-secret",
        )

    private fun resolve(
        settings: Map<String, String>,
        file: Map<String, String> = fileContents,
    ) = SigningCredentials.resolve(settings::get) { path ->
        assertEquals("/keys/signing.properties", path)
        file
    }

    @Test
    fun `nothing configured leaves the build unsigned`() {
        assertNull(resolve(emptyMap()))
    }

    @Test
    fun `blank values count as not configured`() {
        assertNull(resolve(mapOf(SigningCredentials.STORE_FILE to "", SigningCredentials.KEY_ALIAS to "  ")))
    }

    @Test
    fun `all four settings are enough`() {
        val credentials =
            resolve(
                mapOf(
                    SigningCredentials.STORE_FILE to "k.jks",
                    SigningCredentials.STORE_PASSWORD to "sp",
                    SigningCredentials.KEY_ALIAS to "alias",
                    SigningCredentials.KEY_PASSWORD to "kp",
                ),
            )
        assertEquals("k.jks", credentials?.storeFile)
        assertEquals("sp", credentials?.storePassword)
        assertEquals("alias", credentials?.keyAlias)
        assertEquals("kp", credentials?.keyPassword)
    }

    @Test
    fun `a properties file supplies the values`() {
        val credentials = resolve(mapOf(SigningCredentials.PROPERTIES_FILE to "/keys/signing.properties"))
        assertEquals("/keys/release.jks", credentials?.storeFile)
        assertEquals("file-store-secret", credentials?.storePassword)
        assertEquals("file-alias", credentials?.keyAlias)
        assertEquals("file-key-secret", credentials?.keyPassword)
    }

    @Test
    fun `explicit settings win over the properties file`() {
        val credentials =
            resolve(
                mapOf(
                    SigningCredentials.PROPERTIES_FILE to "/keys/signing.properties",
                    SigningCredentials.KEY_ALIAS to "other-alias",
                ),
            )
        assertEquals("other-alias", credentials?.keyAlias)
        assertEquals("file-store-secret", credentials?.storePassword)
    }

    @Test
    fun `a partial configuration names what is missing and no value`() {
        val error =
            assertThrows(IllegalArgumentException::class.java) {
                resolve(
                    mapOf(
                        SigningCredentials.STORE_FILE to "k.jks",
                        SigningCredentials.STORE_PASSWORD to "secret-value",
                    ),
                )
            }
        assertEquals(
            "Release signing is partly configured, missing: " +
                "${SigningCredentials.KEY_ALIAS}, ${SigningCredentials.KEY_PASSWORD}",
            error.message,
        )
    }

    @Test
    fun `the passwords never appear in the string form`() {
        val credentials = resolve(mapOf(SigningCredentials.PROPERTIES_FILE to "/keys/signing.properties"))
        val text = credentials.toString()
        assertFalse(text.contains("file-store-secret"))
        assertFalse(text.contains("file-key-secret"))
    }
}
