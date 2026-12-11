package io.github.edocap2710.fiveeapp.core.data.update

/** Where data releases are listed (decision-data-updates.md: unauthenticated GitHub releases API). */
internal object UpdateEndpoint {
    /** The GitHub REST API; debug builds can override it, see `debugApiBaseUrl`. */
    const val DEFAULT_API_BASE_URL = "https://api.github.com"

    /** The repository that publishes the data releases. */
    const val REPOSITORY = "EdoCap2710/5e.app"

    /** Releases are listed newest first; 30 covers weeks of daily builds plus app releases. */
    private const val RELEASES_PER_PAGE = 30

    fun releasesUrl(apiBaseUrl: String): String =
        "${apiBaseUrl.trimEnd('/')}/repos/$REPOSITORY/releases?per_page=$RELEASES_PER_PAGE"
}
