package io.github.edocap2710.fiveeapp.feature.settings

import io.github.edocap2710.fiveeapp.core.data.image.ImageSettingsRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.BookPresetRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferences
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.repository.EntryRepository
import io.github.edocap2710.fiveeapp.core.data.update.DataUpdateRepository
import io.github.edocap2710.fiveeapp.core.data.update.DataUpdateState
import io.github.edocap2710.fiveeapp.core.model.BookPreset
import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.Entry
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.EntryVersion
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.SourceBook
import io.github.edocap2710.fiveeapp.core.model.SourceType
import io.github.edocap2710.fiveeapp.core.model.facets.EntryFilter
import io.github.edocap2710.fiveeapp.core.model.facets.FacetOption
import io.github.edocap2710.fiveeapp.core.model.image.ImageLoading
import io.github.edocap2710.fiveeapp.core.model.image.ImageSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

internal class FakePreferences : UserPreferencesRepository {
    val current = MutableStateFlow(UserPreferences())
    override val preferences: Flow<UserPreferences> = current

    override suspend fun setEdition(edition: Edition) {
        current.value = current.value.copy(edition = edition)
    }

    override suspend fun updateDisabledSources(transform: (Set<String>) -> Set<String>) {
        current.value = current.value.copy(disabledSources = transform(current.value.disabledSources))
    }
}

internal class FakeBookPresets : BookPresetRepository {
    var books: Map<BookPreset, List<SourceBook>> = emptyMap()
    override val selected = MutableStateFlow<BookPreset?>(null)

    override suspend fun contents(): Map<BookPreset, List<SourceBook>> = books

    override suspend fun apply(preset: BookPreset) {
        selected.value = preset
    }

    override suspend fun refresh() = Unit
}

internal class FakeImageSettings : ImageSettingsRepository {
    override val loading = MutableStateFlow(ImageLoading.Default)
    override val settings: Flow<ImageSettings> = MutableStateFlow(ImageSettings.Disabled)

    override suspend fun setLoading(loading: ImageLoading) {
        this.loading.value = loading
    }
}

internal class FakeDataUpdates : DataUpdateRepository {
    val current = MutableStateFlow(DataUpdateState())
    var checks = 0
    override val state: Flow<DataUpdateState> = current

    override suspend fun setAutomatic(enabled: Boolean) {
        current.value = current.value.copy(settings = current.value.settings.copy(automatic = enabled))
    }

    override suspend fun setWifiOnly(enabled: Boolean) {
        current.value = current.value.copy(settings = current.value.settings.copy(wifiOnly = enabled))
    }

    override fun checkNow() {
        checks++
    }
}

/** Serves [books] from [EntryRepository.sources]; every other query is empty. */
internal class FakeEntryRepository(
    private val books: List<SourceBook> = emptyList(),
) : EntryRepository {
    override suspend fun isContentAvailable(): Boolean = books.isNotEmpty()

    override suspend fun search(
        query: String,
        visibility: ContentVisibility,
        kinds: Set<Kind>,
        limit: Int,
    ): List<EntrySummary> = emptyList()

    override suspend fun getEntry(id: EntryId): Entry? = null

    override suspend fun resolveLink(
        id: EntryId,
        visibility: ContentVisibility,
    ): EntryId = id

    override suspend fun referencedBy(
        id: EntryId,
        visibility: ContentVisibility,
        limit: Int,
    ): List<EntrySummary> = emptyList()

    override suspend fun listByKind(
        kind: Kind,
        visibility: ContentVisibility,
        filter: EntryFilter,
        after: EntrySummary?,
        limit: Int,
    ): List<EntrySummary> = emptyList()

    override suspend fun countMatching(
        kind: Kind,
        visibility: ContentVisibility,
        filter: EntryFilter,
    ): Int = 0

    override suspend fun facetOptions(
        kind: Kind,
        keys: Set<String>,
        visibility: ContentVisibility,
        filter: EntryFilter,
    ): Map<String, List<FacetOption>> = emptyMap()

    override suspend fun countByKind(visibility: ContentVisibility): Map<Kind, Int> = emptyMap()

    override suspend fun sources(): List<SourceBook> = books

    override suspend fun versions(
        id: EntryId,
        visibility: ContentVisibility,
    ): List<EntryVersion> = emptyList()

    override suspend fun visibleAmong(
        ids: Collection<EntryId>,
        visibility: ContentVisibility,
    ): List<EntrySummary> = emptyList()

    override suspend fun levels(ids: Collection<EntryId>): Map<EntryId, Int> = emptyMap()

    override suspend fun subclassFeatureLevels(subclassIds: Collection<EntryId>): Map<EntryId, Set<Int>> = emptyMap()
}

internal fun book(
    id: String,
    edition: Edition,
    type: SourceType,
    name: String = id,
) = SourceBook(
    id = id,
    name = name,
    abbreviation = id,
    edition = edition,
    published = null,
    type = type,
    entryCount = 1,
)
