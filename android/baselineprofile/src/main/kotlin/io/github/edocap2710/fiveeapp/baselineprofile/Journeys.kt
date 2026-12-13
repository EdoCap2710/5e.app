package io.github.edocap2710.fiveeapp.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until

/** Application id of the app under test. */
internal const val PACKAGE_NAME = "io.github.edocap2710.fiveeapp"

private const val TIMEOUT_MS = 10_000L

// User journeys shared by the baseline profile generator and the benchmarks. They find elements by
// their English text, so the device must run the app in English.

/** Waits for an element matching [selector] and returns it; fails the run when it does not appear. */
internal fun MacrobenchmarkScope.waitFor(selector: BySelector): UiObject2 =
    checkNotNull(device.wait(Until.findObject(selector), TIMEOUT_MS)) { "Not found on screen: $selector" }

/**
 * Selects the top-level destination labelled [label] (Categories, Favorites, Settings). The
 * navigation bar is the last element of the window, so its label is the last match: the categories
 * home also shows a "Categories" heading.
 */
internal fun MacrobenchmarkScope.openTab(label: String) {
    waitFor(By.text(label))
    device.findObjects(By.text(label)).last().click()
    device.waitForIdle()
}

/**
 * Shows the categories home: selects its tab and goes back until its search field shows (the tab keeps
 * whatever was opened on it, such as a search or a list).
 */
internal fun MacrobenchmarkScope.openHome() {
    openTab("Categories")
    repeat(MAX_BACKS) {
        if (device.wait(Until.hasObject(SEARCH_LAUNCHER), SHORT_WAIT_MS)) return
        device.pressBack()
        device.waitForIdle()
    }
    waitFor(SEARCH_LAUNCHER)
}

/** Opens the search screen from the field at the top of the categories home. */
internal fun MacrobenchmarkScope.openSearch() {
    openHome()
    waitFor(SEARCH_LAUNCHER).click()
    waitFor(SEARCH_FIELD)
}

private const val MAX_BACKS = 4
private const val SHORT_WAIT_MS = 1_000L

/** The search field on the categories home, a button that opens the search screen. */
private val SEARCH_LAUNCHER = By.text("Search spells, monsters, rules…")

/**
 * Clears the search field and types [query] into it with key events, one character at a time, as a
 * user would. Setting the whole text of each prefix through accessibility was unreliable: the
 * search screen sometimes kept the results of an earlier prefix.
 */
internal fun MacrobenchmarkScope.typeSearch(query: String) {
    val field = waitFor(SEARCH_FIELD)
    field.click()
    field.clear()
    query.forEach { char ->
        device.executeShellCommand("input text ${if (char == ' ') "%s" else char.toString()}")
    }
    waitFor(By.clazz(EDIT_TEXT).text(query))
}

private const val EDIT_TEXT = "android.widget.EditText"
private val SEARCH_FIELD = By.clazz(EDIT_TEXT)

/** Searches for [query] and waits for a result named [resultName]. */
internal fun MacrobenchmarkScope.searchFor(
    query: String,
    resultName: String,
) {
    openSearch()
    typeSearch(query)
    waitFor(By.text(resultName))
}

/** Opens the browse list labelled [kindLabel] (e.g. "Monsters") and waits for its first rows. */
internal fun MacrobenchmarkScope.openKindList(kindLabel: String) {
    // From the home, so that a search left open on the tab (with a "Monsters" chip of its own) is closed.
    openHome()
    waitFor(By.text(kindLabel)).click()
    waitFor(By.scrollable(true).hasDescendant(By.clickable(true)))
    device.waitForIdle()
}

/**
 * Flings the main list of the screen down [times] times with a quick upward swipe across the middle
 * of the window. A screen-level swipe is used instead of a [UiObject2] of the list, which goes stale
 * as soon as the list loads its next page.
 */
internal fun MacrobenchmarkScope.flingList(times: Int) {
    waitFor(By.scrollable(true))
    val x = device.displayWidth / 2
    repeat(times) {
        device.swipe(x, device.displayHeight * 3 / 4, x, device.displayHeight / 4, FLING_STEPS)
        device.waitForIdle()
    }
}

/** Swipe steps of a fling: each step takes about 5 ms, so a 50 ms swipe ends at fling speed. */
private const val FLING_STEPS = 10

/**
 * Opens the result named [name] and waits for its detail page: the "kind · source" line under the
 * title is shown only there.
 */
internal fun MacrobenchmarkScope.openEntry(name: String) {
    waitFor(By.text(name)).click()
    waitFor(By.textContains(" · "))
    device.waitForIdle()
}

/** Goes back to the previous screen. */
internal fun MacrobenchmarkScope.back() {
    device.pressBack()
    device.waitForIdle()
}
