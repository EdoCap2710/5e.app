/** Version of the app derived from a release tag `vX.Y` or `vX.Y.Z`. */
internal data class ReleaseVersion(
    val name: String,
    val code: Int,
) {
    companion object {
        /** Version of builds that are not made from a release tag. */
        val DEV = ReleaseVersion(name = "1.0-dev", code = 1)

        private val TAG_PATTERN = Regex("""v(\d+)\.(\d+)(?:\.(\d+))?""")

        /** Whether [tag] is a release tag (`vX.Y` or `vX.Y.Z`); data releases (`data-s*`) are not. */
        fun isReleaseTag(tag: String): Boolean = TAG_PATTERN.matches(tag)

        /**
         * Version of the release [tag]: the name is the tag without its `v`, the code is the number of
         * distinct versions among the release tags in [allTags] that are not newer than it, [tag]
         * included. The first release is therefore 1 and every later one gets a higher code,
         * whatever the order of the tags in git.
         */
        fun fromTag(
            tag: String,
            allTags: Collection<String>,
        ): ReleaseVersion {
            require(isReleaseTag(tag)) { "'$tag' is not a release tag (expected vX.Y or vX.Y.Z)" }
            val versions = (allTags.filter(::isReleaseTag) + tag).map(::numbers).toSet()
            return ReleaseVersion(
                name = tag.removePrefix("v"),
                code = versions.count { compare(it, numbers(tag)) <= 0 },
            )
        }

        private fun numbers(tag: String): List<Int> {
            val parts = requireNotNull(TAG_PATTERN.matchEntire(tag)).groupValues
            // A missing patch number (vX.Y) is the same version as vX.Y.0.
            return listOf(parts[1], parts[2], parts[3].ifEmpty { "0" }).map(String::toInt)
        }

        private fun compare(
            a: List<Int>,
            b: List<Int>,
        ): Int = a.zip(b).map { (x, y) -> x.compareTo(y) }.firstOrNull { it != 0 } ?: 0
    }
}
