package io.github.edocap2710.fiveeapp

import android.app.Application
import io.github.edocap2710.fiveeapp.core.data.dataModule
import io.github.edocap2710.fiveeapp.feature.browse.browseModule
import io.github.edocap2710.fiveeapp.feature.detail.detailModule
import io.github.edocap2710.fiveeapp.feature.favorites.favoritesModule
import io.github.edocap2710.fiveeapp.feature.search.searchModule
import io.github.edocap2710.fiveeapp.feature.settings.settingsModule
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class FiveeApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@FiveeApplication)
            modules(
                dataModule,
                searchModule,
                browseModule,
                detailModule,
                favoritesModule,
                settingsModule,
            )
        }
    }
}
