package io.github.edocap2710.fiveeapp.core.data.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * The subclass picked on a class page. Stored by name (and the source of the version picked), not by
 * id, so the choice follows the class across its versions (*Paladin* PHB, XPHB, WoW) and content updates.
 */
data class SubclassChoice(
    val name: String,
    /** Source of the version picked when the subclass has several; `null` means the preferred one. */
    val source: String? = null,
)

/** The subclass chosen on each class page, remembered per class name. */
interface SubclassChoiceRepository {
    /** The choice for the class named [className] (case-insensitive), or `null` when none was made. */
    fun choice(className: String): Flow<SubclassChoice?>

    /** Remembers [choice] for the class named [className]; `null` forgets it. */
    suspend fun setChoice(
        className: String,
        choice: SubclassChoice?,
    )
}

/** [SubclassChoiceRepository] in the user's settings DataStore, one key per class. */
internal class DataStoreSubclassChoiceRepository(
    private val dataStore: DataStore<Preferences>,
) : SubclassChoiceRepository {
    override fun choice(className: String): Flow<SubclassChoice?> {
        val key = keyOf(className)
        return dataStore.data.map { prefs -> prefs[key]?.let(::decode) }.distinctUntilChanged()
    }

    override suspend fun setChoice(
        className: String,
        choice: SubclassChoice?,
    ) {
        val key = keyOf(className)
        dataStore.edit { prefs -> if (choice == null) prefs.remove(key) else prefs[key] = encode(choice) }
    }

    internal companion object {
        private const val SEPARATOR = '\u001F'

        fun keyOf(className: String): Preferences.Key<String> =
            stringPreferencesKey("subclass_choice:${className.trim().lowercase()}")

        fun encode(choice: SubclassChoice): String = choice.name + SEPARATOR + choice.source.orEmpty()

        fun decode(stored: String): SubclassChoice? {
            val name = stored.substringBefore(SEPARATOR)
            if (name.isBlank()) return null
            return SubclassChoice(name, stored.substringAfter(SEPARATOR, "").ifEmpty { null })
        }
    }
}
