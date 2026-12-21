package io.github.edocap2710.fiveeapp.feature.characters.portrait

import coil3.ComponentRegistry
import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.key.Keyer
import coil3.request.Options
import io.github.edocap2710.fiveeapp.core.data.character.CharacterRepository
import io.github.edocap2710.fiveeapp.core.data.character.PortraitRef
import okio.Buffer

/** Lets the app's image loader show the portraits of saved characters by their [PortraitRef]. */
fun ComponentRegistry.Builder.addCharacterPortraits(repository: () -> CharacterRepository): ComponentRegistry.Builder =
    add(PortraitFetcherFactory(repository), PortraitRef::class).add(PortraitKeyer, PortraitRef::class)

private object PortraitKeyer : Keyer<PortraitRef> {
    override fun key(
        data: PortraitRef,
        options: Options,
    ): String = "portrait:${data.characterId}:${data.changedAt}"
}

private class PortraitFetcherFactory(
    private val repository: () -> CharacterRepository,
) : Fetcher.Factory<PortraitRef> {
    override fun create(
        data: PortraitRef,
        options: Options,
        imageLoader: ImageLoader,
    ): Fetcher =
        object : Fetcher {
            override suspend fun fetch(): FetchResult? {
                val portrait = repository().portrait(data.characterId) ?: return null
                val source = ImageSource(Buffer().write(portrait.jpeg), options.fileSystem)
                return SourceFetchResult(source, "image/jpeg", DataSource.DISK)
            }
        }
}
