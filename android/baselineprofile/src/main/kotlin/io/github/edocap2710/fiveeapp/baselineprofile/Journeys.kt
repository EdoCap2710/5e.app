package io.github.edocap2710.fiveeapp.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import java.util.regex.Pattern

/** Application id of the app under test. */
internal const val PACKAGE_NAME = "io.github.edocap2710.fiveeapp"

private const val TIMEOUT_MS = 10_000L

// User journeys shared by the baseline profile generator and the benchmarks. They find elements by
// their English text, so the device must run the app in English.

/** Waits for an element matching [selector] and returns it; fails the run when it does not appear. */
internal fun MacrobenchmarkScope.waitFor(selector: BySelector): UiObject2 =
    checkNotNull(device.wait(Until.findObject(selector), TIMEOUT_MS)) {
        val shown = device.findObjects(By.textContains("")).mapNotNull { it.text }.take(SHOWN_TEXTS)
        "Not found on screen: $selector; screen shows $shown"
    }

/**
 * Clicks the element matching [selector], looking it up again when the list it is in was redrawn between
 * finding and clicking it (results of a search that just changed, for instance).
 */
internal fun MacrobenchmarkScope.clickFresh(selector: BySelector) {
    repeat(CLICK_ATTEMPTS - 1) {
        try {
            waitFor(selector).click()
            return
        } catch (_: StaleObjectException) {
            device.waitForIdle()
        }
    }
    waitFor(selector).click()
}

private const val CLICK_ATTEMPTS = 3

/** How many texts of the screen a failed [waitFor] reports. */
private const val SHOWN_TEXTS = 12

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
 * Shows the top of the categories home: selects its tab, goes back while a screen with a Back button is
 * shown (the tab keeps whatever was opened on it, such as a search or a list; the home itself has none),
 * then scrolls the home back up to its search field (it keeps its scroll position too).
 */
internal fun MacrobenchmarkScope.openHome() {
    openTab("Categories")
    repeat(MAX_STEPS) {
        // The home may still be animating in (Back from a list): wait for it before deciding what to do.
        if (device.wait(Until.hasObject(SEARCH_LAUNCHER), HOME_WAIT_MS)) return
        if (device.hasObject(BACK_BUTTON)) {
            device.pressBack()
        } else {
            val x = device.displayWidth / 2
            device.swipe(x, device.displayHeight / 4, x, device.displayHeight * 3 / 4, SCROLL_STEPS)
        }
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

private const val MAX_STEPS = 8
private const val HOME_WAIT_MS = 2_000L

/** A slow swipe (about 150 ms), so the home scrolls up without flinging. */
private const val SCROLL_STEPS = 30
private val BACK_BUTTON = By.desc("Back")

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

/**
 * Searches for [query] and waits for a result named [resultName]. With [kindChip] (e.g. "Classes") the
 * results are first restricted to that kind, so [resultName] is the entry of that kind and not a table
 * or a feature of the same name.
 */
internal fun MacrobenchmarkScope.searchFor(
    query: String,
    resultName: String,
    kindChip: String? = null,
) {
    openSearch()
    typeSearch(query)
    if (kindChip != null) {
        // The chips come before the group headings of the results, so the first match is the chip.
        clickFresh(By.text(kindChip))
        waitFor(By.checked(true).hasDescendant(By.text(kindChip)))
        device.waitForIdle()
    }
    waitFor(By.text(resultName))
}

/** Opens the browse list labelled [kindLabel] (e.g. "Monsters") and waits for its first rows. */
internal fun MacrobenchmarkScope.openKindList(kindLabel: String) {
    // From the home, so that a search left open on the tab (with a "Monsters" chip of its own) is closed.
    openHome()
    clickFresh(By.text(kindLabel))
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
 * Opens the result named [name] and waits for its detail page: the favorite action of the top bar is
 * shown only there (list rows also show "·" between merged sources).
 */
internal fun MacrobenchmarkScope.openEntry(name: String) {
    clickFresh(By.text(name))
    waitFor(DETAIL_FAVORITE)
    device.waitForIdle()
}

private val DETAIL_FAVORITE = By.desc(Pattern.compile("(Add to|Remove from) favorites"))

/** Goes back to the previous screen. */
internal fun MacrobenchmarkScope.back() {
    device.pressBack()
    device.waitForIdle()
}
