package io.github.edocap2710.fiveeapp.core.data.names

import android.content.res.AssetManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Where the name generator gets its names. */
fun interface NameSource {
    suspend fun book(): NameBook
}

/** Reads the names in the app's assets, once. */
internal class AssetNameSource(
    private val assets: AssetManager,
) : NameSource {
    private val reading = Mutex()
    private var book: NameBook? = null

    override suspend fun book(): NameBook =
        reading.withLock {
            book ?: withContext(Dispatchers.IO) {
                assets.open(NameBook.ASSET_PATH).bufferedReader().useLines { NameBook.parse(it) }
            }.also { book = it }
        }
}
