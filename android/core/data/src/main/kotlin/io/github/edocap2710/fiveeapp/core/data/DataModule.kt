package io.github.edocap2710.fiveeapp.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.work.WorkManager
import io.github.edocap2710.fiveeapp.core.data.character.AndroidPortraitCodec
import io.github.edocap2710.fiveeapp.core.data.character.CharacterDrafts
import io.github.edocap2710.fiveeapp.core.data.character.CharacterRepository
import io.github.edocap2710.fiveeapp.core.data.character.CharacterTransfer
import io.github.edocap2710.fiveeapp.core.data.character.CharacteristicSource
import io.github.edocap2710.fiveeapp.core.data.character.DetailsDrafts
import io.github.edocap2710.fiveeapp.core.data.character.FileCharacterDrafts
import io.github.edocap2710.fiveeapp.core.data.character.FileDetailsDrafts
import io.github.edocap2710.fiveeapp.core.data.character.PortraitCodec
import io.github.edocap2710.fiveeapp.core.data.character.RoomCharacterRepository
import io.github.edocap2710.fiveeapp.core.data.character.RulesCharacteristicSource
import io.github.edocap2710.fiveeapp.core.data.db.ContentDatabase
import io.github.edocap2710.fiveeapp.core.data.db.FiveeDatabaseFactory
import io.github.edocap2710.fiveeapp.core.data.db.inspectDatabaseFile
import io.github.edocap2710.fiveeapp.core.data.explain.ExplanationSource
import io.github.edocap2710.fiveeapp.core.data.explain.RoomExplanationSource
import io.github.edocap2710.fiveeapp.core.data.files.AndroidUserFiles
import io.github.edocap2710.fiveeapp.core.data.files.UserFiles
import io.github.edocap2710.fiveeapp.core.data.image.DataStoreImageSettingsRepository
import io.github.edocap2710.fiveeapp.core.data.image.ImageSettingsRepository
import io.github.edocap2710.fiveeapp.core.data.image.connectionFlow
import io.github.edocap2710.fiveeapp.core.data.library.LibraryRepository
import io.github.edocap2710.fiveeapp.core.data.library.RoomLibraryRepository
import io.github.edocap2710.fiveeapp.core.data.names.AssetNameSource
import io.github.edocap2710.fiveeapp.core.data.names.NameSource
import io.github.edocap2710.fiveeapp.core.data.officialsheet.FileOfficialSheetRepository
import io.github.edocap2710.fiveeapp.core.data.officialsheet.OfficialSheetRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.AppCompatLanguageRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.AppLanguageRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.AppearancePreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.BookPresetRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.DataStoreAppearancePreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.DataStoreBookPresetRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.DataStoreRecentEntriesRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.DataStoreSubclassChoiceRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.DataStoreUserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.RecentEntriesRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.SubclassChoiceRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.repository.EntryRepository
import io.github.edocap2710.fiveeapp.core.data.repository.RoomEntryRepository
import io.github.edocap2710.fiveeapp.core.data.rules.CharacterLibrary
import io.github.edocap2710.fiveeapp.core.data.rules.CharacterRulesLoader
import io.github.edocap2710.fiveeapp.core.data.rules.DefaultCharacterLibrary
import io.github.edocap2710.fiveeapp.core.data.rules.RoomRulesSource
import io.github.edocap2710.fiveeapp.core.data.rules.RulesSource
import io.github.edocap2710.fiveeapp.core.data.sheet.CharacterSheetLoader
import io.github.edocap2710.fiveeapp.core.data.sheet.RoomSheetSource
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetSource
import io.github.edocap2710.fiveeapp.core.data.update.DataUpdateRepository
import io.github.edocap2710.fiveeapp.core.data.update.DataUpdateRunner
import io.github.edocap2710.fiveeapp.core.data.update.DataUpdateScheduler
import io.github.edocap2710.fiveeapp.core.data.update.DataUpdateStore
import io.github.edocap2710.fiveeapp.core.data.update.DataUpdater
import io.github.edocap2710.fiveeapp.core.data.update.HttpUrlConnectionUpdateHttp
import io.github.edocap2710.fiveeapp.core.data.update.InstalledData
import io.github.edocap2710.fiveeapp.core.data.update.RoomDatabaseVerifier
import io.github.edocap2710.fiveeapp.core.data.update.UpdateEndpoint
import io.github.edocap2710.fiveeapp.core.data.update.WorkManagerDataUpdateRepository
import io.github.edocap2710.fiveeapp.core.data.update.ZstdDecompressor
import io.github.edocap2710.fiveeapp.core.data.update.allocatableBytes
import io.github.edocap2710.fiveeapp.core.data.update.apiBaseUrl
import io.github.edocap2710.fiveeapp.core.data.user.UserDatabase
import io.github.edocap2710.fiveeapp.core.data.user.UserDatabaseFactory
import io.github.edocap2710.fiveeapp.core.sheet.pdf.PdfSheetFiller
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.withContext
import org.koin.android.ext.koin.androidContext
import org.koin.core.qualifier.named
import org.koin.dsl.module
import java.io.File
import java.time.Instant
import java.time.format.DateTimeParseException

/**
 * Koin bindings of `:core:data`. The content database is installed and opened lazily, off the main
 * thread, on the first repository call; without a bundled asset the repositories return empty results.
 * The user database (favorites, collections) is a separate file that content updates never touch.
 * The data updater is created at start so its periodic job follows the settings from the first run.
 */
val dataModule =
    module {
        single<ContentDatabase> {
            val context = androidContext()
            ContentDatabase { FiveeDatabaseFactory.open(context) }
        }
        single<EntryRepository> {
            val database = get<ContentDatabase>()
            RoomEntryRepository { database.entryDao() }
        }
        single<RulesSource> { RoomRulesSource(get(), get()) }
        single<ExplanationSource> { RoomExplanationSource(get()) }
        single<CharacterLibrary> { DefaultCharacterLibrary({ get<EntryRepository>().sources() }, get(), get()) }
        // One loader per builder screen: it caches what it read for that character.
        factory { CharacterRulesLoader(get()) }
        single<SheetSource> { RoomSheetSource(get(), get(), get()) }
        factory { CharacterSheetLoader(get()) }
        single<UserDatabase> { UserDatabaseFactory.create(androidContext()) }
        single<LibraryRepository> {
            val content = get<ContentDatabase>()
            RoomLibraryRepository(
                dao = get<UserDatabase>().userDao(),
                lookup = { ids -> content.lookupDao()?.summariesByIds(ids).orEmpty() },
            )
        }
        single<CharacterRepository> { RoomCharacterRepository(get<UserDatabase>().characterDao()) }
        single<NameSource> { AssetNameSource(androidContext().assets) }
        single<CharacteristicSource> { RulesCharacteristicSource(get()) }
        // Drafts stay out of backups: an unsaved character means nothing on another device.
        single<DetailsDrafts> {
            val folder = androidContext().noBackupFilesDir
            FileDetailsDrafts(
                directory = File(folder, "details-drafts"),
                inUse = { key -> FileCharacterDrafts.fileOf(File(folder, CHARACTER_DRAFTS), key).exists() },
            )
        }
        single<CharacterDrafts> {
            FileCharacterDrafts(File(androidContext().noBackupFilesDir, CHARACTER_DRAFTS), get())
        }
        single<PortraitCodec> { AndroidPortraitCodec() }
        single { CharacterTransfer(get(), get()) }
        single<OfficialSheetRepository> {
            val context = androidContext()
            val pdf by lazy { PdfSheetFiller(context) }
            // Out of backups: the sheets are large, and can be downloaded and imported again.
            FileOfficialSheetRepository(
                directory = File(context.noBackupFilesDir, "official-sheets"),
                pdf = { pdf },
                portraits = { get<CharacterRepository>().portrait(it.characterId) },
            )
        }
        single<UserFiles> { AndroidUserFiles(androidContext()) }
        single<DataStore<Preferences>>(named(USER_PREFERENCES)) {
            val context = androidContext()
            PreferenceDataStoreFactory.create(produceFile = { context.preferencesDataStoreFile(USER_PREFERENCES) })
        }
        single<UserPreferencesRepository> { DataStoreUserPreferencesRepository(get(named(USER_PREFERENCES))) }
        single<BookPresetRepository> {
            val database = get<ContentDatabase>()
            DataStoreBookPresetRepository(
                dataStore = get(named(USER_PREFERENCES)),
                books = { get<EntryRepository>().sources() },
                booksWith = { kinds -> database.entryDao()?.sourcesWithKinds(kinds.map { it.id }).orEmpty() },
            )
        }
        single<SubclassChoiceRepository> { DataStoreSubclassChoiceRepository(get(named(USER_PREFERENCES))) }
        single<RecentEntriesRepository> { DataStoreRecentEntriesRepository(get(named(USER_PREFERENCES))) }
        single<ImageSettingsRepository> {
            val content = get<ContentDatabase>()
            DataStoreImageSettingsRepository(
                dataStore = get(named(USER_PREFERENCES)),
                connection =
                    connectionFlow(androidContext())
                        .shareIn(
                            CoroutineScope(SupervisorJob() + Dispatchers.Default),
                            SharingStarted.WhileSubscribed(),
                            1,
                        ),
                baseUrl = { content.get()?.metaDao()?.get("image_base_url") },
            )
        }
        single<AppearancePreferencesRepository> {
            val context = androidContext()
            DataStoreAppearancePreferencesRepository(
                PreferenceDataStoreFactory.create(produceFile = { context.preferencesDataStoreFile("appearance") }),
            )
        }
        single<AppLanguageRepository> { AppCompatLanguageRepository(androidContext()) }
        single<DataUpdateStore> {
            val context = androidContext()
            DataUpdateStore(
                PreferenceDataStoreFactory.create(produceFile = { context.preferencesDataStoreFile("data_updates") }),
            )
        }
        single<DataUpdateRunner> {
            val context = androidContext()
            DataUpdateRunner(updater = { dataUpdater(context) }, store = get())
        }
        single<DataUpdateRepository>(createdAtStart = true) {
            val context = androidContext()
            val content = get<ContentDatabase>()
            WorkManagerDataUpdateRepository(
                store = get(),
                runner = get(),
                scheduler = DataUpdateScheduler { WorkManager.getInstance(context) },
                installedData = { content.installedData() },
                pendingDataVersion = {
                    withContext(Dispatchers.IO) {
                        FiveeDatabaseFactory
                            .stagedFile(
                                context,
                            ).takeIf(File::exists)
                            ?.let(::inspectDatabaseFile)
                            ?.dataVersion
                    }
                },
                scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
            )
        }
    }

/** The DataStore file of the user's settings (backed up with `files/datastore/`). */
private const val USER_PREFERENCES = "user_preferences"

private fun dataUpdater(context: Context): DataUpdater {
    val installer = FiveeDatabaseFactory.installer(context)
    return DataUpdater(
        releasesUrl = UpdateEndpoint.releasesUrl(apiBaseUrl(context)),
        http = HttpUrlConnectionUpdateHttp(userAgent = "${context.packageName} data updater"),
        decompressor = ZstdDecompressor,
        verifier = RoomDatabaseVerifier(context),
        currentBuildId = installer::currentBuildId,
        staged = FiveeDatabaseFactory.stagedFile(context),
        downloadDirectory = File(context.noBackupFilesDir, "data-update"),
        freeBytes = { directory -> allocatableBytes(context, directory) },
    )
}

private suspend fun ContentDatabase.installedData(): InstalledData? {
    val meta = get()?.metaDao() ?: return null
    val dataVersion = meta.get("data_version") ?: return null
    return InstalledData(
        dataVersion = dataVersion,
        upstreamTag = meta.get("upstream_tag"),
        builtAt =
            meta.get("built_at")?.let {
                try {
                    Instant.parse(it)
                } catch (_: DateTimeParseException) {
                    null
                }
            },
    )
}

private const val CHARACTER_DRAFTS = "character-drafts"
