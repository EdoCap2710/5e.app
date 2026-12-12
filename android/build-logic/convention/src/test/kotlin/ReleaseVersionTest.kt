import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseVersionTest {
    @Test
    fun `first release is 1_0 with code 1`() {
        assertEquals(ReleaseVersion("1.0", 1), ReleaseVersion.fromTag("v1.0", listOf("v1.0")))
    }

    @Test
    fun `tag is counted even when git does not list it yet`() {
        assertEquals(ReleaseVersion("1.0", 1), ReleaseVersion.fromTag("v1.0", emptyList()))
    }

    @Test
    fun `code counts the release tags up to and including the tag`() {
        val tags = listOf("v1.0", "v1.1", "v1.1.1", "v2.0")
        assertEquals(ReleaseVersion("1.0", 1), ReleaseVersion.fromTag("v1.0", tags))
        assertEquals(ReleaseVersion("1.1", 2), ReleaseVersion.fromTag("v1.1", tags))
        assertEquals(ReleaseVersion("1.1.1", 3), ReleaseVersion.fromTag("v1.1.1", tags))
        assertEquals(ReleaseVersion("2.0", 4), ReleaseVersion.fromTag("v2.0", tags))
    }

    @Test
    fun `versions are compared as numbers, not text`() {
        val tags = listOf("v1.2", "v1.10", "v1.9")
        assertEquals(3, ReleaseVersion.fromTag("v1.10", tags).code)
        assertEquals(1, ReleaseVersion.fromTag("v1.2", tags).code)
    }

    @Test
    fun `a missing patch number equals zero and is not counted twice`() {
        assertEquals(1, ReleaseVersion.fromTag("v1.0", listOf("v1.0", "v1.0.0")).code)
    }

    @Test
    fun `data release tags are ignored`() {
        val tags = listOf("v1.0", "data-s2-v2.42.0-20261211205701", "v1.1")
        assertEquals(2, ReleaseVersion.fromTag("v1.1", tags).code)
        assertFalse(ReleaseVersion.isReleaseTag("data-s2-v2.42.0-20261211205701"))
    }

    @Test
    fun `only vX_Y and vX_Y_Z are release tags`() {
        assertTrue(ReleaseVersion.isReleaseTag("v10.20.30"))
        listOf("1.0", "v1", "v1.0.0.0", "v1.0-rc1", "vfoo", "").forEach {
            assertFalse(it, ReleaseVersion.isReleaseTag(it))
        }
    }

    @Test
    fun `a tag that is not a release tag is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { ReleaseVersion.fromTag("v1.0-rc1", emptyList()) }
    }

    @Test
    fun `builds without a tag are the dev version`() {
        assertEquals(ReleaseVersion("1.0-dev", 1), ReleaseVersion.DEV)
    }
}
