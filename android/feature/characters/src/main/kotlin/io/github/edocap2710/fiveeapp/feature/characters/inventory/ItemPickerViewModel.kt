package io.github.edocap2710.fiveeapp.feature.characters.inventory

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.edocap2710.fiveeapp.core.data.character.CharacterRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.repository.EntryRepository
import io.github.edocap2710.fiveeapp.core.data.rules.CharacterLibrary
import io.github.edocap2710.fiveeapp.core.data.rules.CharacterRulesLoader
import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.facets.EntryFilter
import io.github.edocap2710.fiveeapp.core.model.facets.NumRange
import io.github.edocap2710.fiveeapp.core.rules.Inventory
import io.github.edocap2710.fiveeapp.core.rules.InventoryLine
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.ui.books.BookChange
import io.github.edocap2710.fiveeapp.core.ui.books.BookShelf
import io.github.edocap2710.fiveeapp.core.ui.filter.FacetCatalog
import io.github.edocap2710.fiveeapp.core.ui.filter.FacetState
import io.github.edocap2710.fiveeapp.core.ui.filter.updated
import io.github.edocap2710.fiveeapp.feature.characters.booksAfter
import io.github.edocap2710.fiveeapp.feature.characters.shelfOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

/** The items that can be added to a character, as far as they are loaded. */
data class ItemPickerUiState(
    val query: String = "",
    val filter: EntryFilter = EntryFilter.None,
    val items: List<EntrySummary> = emptyList(),
    /** How many of each item the character already has. */
    val carried: Map<EntryId, Int> = emptyMap(),
    val isLoading: Boolean = true,
    val facets: List<FacetState> = emptyList(),
    /** The books of the character. */
    val shelf: BookShelf? = null,
    /** How many of an item a tap adds, one of [AMOUNTS]. */
    val amount: Int = AMOUNTS.first(),
    /** The last thing added, while that can be undone. */
    val added: AddedItem? = null,
) {
    val matchCount: Int? get() = items.size.takeUnless { isLoading }

    val quickFacets: List<FacetState> get() = facets.filter { it.spec.quick && it.options.isNotEmpty() }

    companion object {
        val AMOUNTS = listOf(1, 5, 10)
    }
}

/** An item just added, [quantity] times; [count] tells two of the same apart. */
data class AddedItem(
    val name: String,
    val quantity: Int,
    val count: Int,
)

/**
 * State holder of the list of compendium items to add to a character: the same facets as the item category,
 * and words of the name. It lists the books of the character.
 */
class ItemPickerViewModel(
    characterId: Long,
    private val characters: CharacterRepository,
    private val entries: EntryRepository,
    preferences: UserPreferencesRepository,
    rulesLoader: CharacterRulesLoader,
    private val library: CharacterLibrary,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    private val editor = CharacterEditor(characterId, characters, preferences, rulesLoader, library)
    private val specs = FacetCatalog.forKind(Kind.Item).filter { it.key != ORIGIN }
    private val conditions = MutableStateFlow(restored())
    private val state =
        MutableStateFlow(
            ItemPickerUiState(
                query = conditions.value.name,
                filter = conditions.value.copy(name = ""),
                facets = specs.map { FacetState(it) },
                amount = savedState[KEY_AMOUNT] ?: ItemPickerUiState.AMOUNTS.first(),
            ),
        )
    val uiState: StateFlow<ItemPickerUiState> = state.asStateFlow()

    /** The inventory before the last addition, to go back to. */
    private var before: Inventory? = null
    private var additions = 0

    init {
        viewModelScope.launch {
            combine(characters.character(characterId), preferences.preferences) { character, settings ->
                val log = character?.log ?: return@combine settings.visibility
                val books = library.visibility(log, settings.visibility)
                state.update { it.copy(shelf = library.catalog().shelfOf(log, books)) }
                books
            }.distinctUntilChanged()
                .let { visibilities -> combine(visibilities, conditions, ::Pair) }
                .collectLatest { (books, filter) ->
                    state.update { it.copy(items = emptyList(), isLoading = true) }
                    val items = entries.listByKind(Kind.Item, books, filter.ofRealItems)
                    state.update { it.copy(items = items, isLoading = false) }
                    loadFacets(books, filter)
                }
        }
        viewModelScope.launch {
            characters.character(characterId).collectLatest { character ->
                val log = character?.log ?: return@collectLatest
                val lines = editor.rules(log).inventoryOf(log).lines
                state.update { it.copy(carried = quantities(lines)) }
            }
        }
    }

    private fun quantities(lines: List<InventoryLine>): Map<EntryId, Int> =
        lines
            .mapNotNull { line -> line.itemId?.let { EntryId(it) to line.quantity } }
            .groupingBy { it.first }
            .fold(0) { total, (_, quantity) -> total + quantity }

    // What is listed

    /** Changes the books of the character, here and wherever it is built. */
    fun onBooks(change: BookChange) {
        val shelf = state.value.shelf ?: return
        viewModelScope.launch {
            val catalog = library.catalog()
            editor.edit { it.copy(books = catalog.booksAfter(it, shelf, change)) }
        }
    }

    fun onQuery(query: String) {
        state.update { it.copy(query = query) }
        setConditions(conditions.value.copy(name = query.trim()))
    }

    fun onToggleValue(
        key: String,
        value: String,
    ) = setConditions(conditions.value.toggle(key, value))

    fun onRange(
        key: String,
        range: NumRange?,
    ) = setConditions(conditions.value.withRange(key, range))

    fun onClearFacet(key: String) = setConditions(conditions.value.without(key))

    fun onClearAll() = setConditions(EntryFilter(name = conditions.value.name))

    private fun setConditions(filter: EntryFilter) {
        savedState[KEY_CONDITIONS] = json.encodeToString(EntryFilter.serializer(), filter)
        conditions.value = filter
        state.update { it.copy(filter = filter.copy(name = "")) }
    }

    private fun restored(): EntryFilter =
        savedState.get<String>(KEY_CONDITIONS)?.let { saved ->
            runCatching { json.decodeFromString(EntryFilter.serializer(), saved) }.getOrNull()
        } ?: EntryFilter.None

    /** "+1 Armor" is a template for other items, not one to carry. */
    private val EntryFilter.ofRealItems: EntryFilter get() = copy(values = values + (ORIGIN to REAL_ORIGINS))

    private suspend fun loadFacets(
        books: ContentVisibility,
        conditions: EntryFilter,
    ) {
        val keys = specs.map { it.key }.toSet()
        val options = entries.facetOptions(Kind.Item, keys, books, conditions.ofRealItems)
        state.update { current ->
            current.copy(facets = current.facets.map { it.updated(options[it.spec.key].orEmpty(), conditions) })
        }
    }

    // Adding

    fun onAmount(amount: Int) {
        savedState[KEY_AMOUNT] = amount
        state.update { it.copy(amount = amount) }
    }

    /** Adds the chosen amount of [item]. */
    fun onAdd(item: EntrySummary) =
        add(InventoryLine(key = 0, itemId = item.id.value, quantity = state.value.amount), item.name)

    /** Adds something the compendium does not have. */
    fun onAddByHand(text: ItemText) {
        if (text.isValid) add(text.toLine(), text.name.trim())
    }

    private fun add(
        line: InventoryLine,
        name: String,
    ) {
        viewModelScope.launch {
            editor.editInventory { inventory ->
                before = inventory
                inventory.add(line)
            }
            state.update { it.copy(added = AddedItem(name, line.quantity, ++additions)) }
        }
    }

    fun onUndo() {
        val inventory = before ?: return
        onAddSeen()
        viewModelScope.launch { editor.editInventory { inventory } }
    }

    fun onAddSeen() {
        before = null
        state.update { it.copy(added = null) }
    }

    private companion object {
        const val KEY_CONDITIONS = "conditions"
        const val KEY_AMOUNT = "amount"
        const val ORIGIN = "origin"
        val REAL_ORIGINS = setOf("base", "item", "group", "variant")
        val json = Json { ignoreUnknownKeys = true }
    }
}
