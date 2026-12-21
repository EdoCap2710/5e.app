package io.github.edocap2710.fiveeapp

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import io.github.edocap2710.fiveeapp.core.data.dataModule
import io.github.edocap2710.fiveeapp.core.data.prefs.BookPresetRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.keepSystemAppLanguage
import io.github.edocap2710.fiveeapp.feature.browse.browseModule
import io.github.edocap2710.fiveeapp.feature.characters.charactersModule
import io.github.edocap2710.fiveeapp.feature.characters.portrait.addCharacterPortraits
import io.github.edocap2710.fiveeapp.feature.detail.detailModule
import io.github.edocap2710.fiveeapp.feature.favorites.favoritesModule
import io.github.edocap2710.fiveeapp.feature.search.searchModule
import io.github.edocap2710.fiveeapp.feature.settings.settingsModule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/**
 * Starts Koin and provides Coil's image loader: images (contract §4.3, §5.3) are downloaded over OkHttp
 * (registered by `coil-network-okhttp`) and kept in a disk cache under `cacheDir`, which backups skip
 * and the system may clear.
 */
class FiveeApplication :
    Application(),
    SingletonImageLoader.Factory {
    override fun onCreate() {
        super.onCreate()
        keepSystemAppLanguage(this)
        startKoin {
            androidContext(this@FiveeApplication)
            modules(
                appModule,
                dataModule,
                searchModule,
                browseModule,
                detailModule,
                favoritesModule,
                charactersModule,
                settingsModule,
            )
        }
        // Content updates are applied at the start, and can bring books the preset in use must turn off.
        CoroutineScope(Dispatchers.Default).launch { get<BookPresetRepository>().refresh() }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader
            .Builder(context)
            .components { addCharacterPortraits { get() } }
            .diskCache {
                DiskCache
                    .Builder()
                    .directory(context.cacheDir.resolve("image_cache"))
                    .maxSizeBytes(IMAGE_CACHE_BYTES)
                    .build()
            }.build()

    private companion object {
        const val IMAGE_CACHE_BYTES = 256L * 1024 * 1024
    }
}

/** Koin bindings of `:app` itself. */
private val appModule =
    module {
        viewModelOf(::MainViewModel)
    }
