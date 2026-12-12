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
 * Selects the top-level destination labelled [label] (Search, Browse, Favorites, Settings). The
 * navigation bar is the last element of the window, so its label is the last match: an empty
 * search screen also shows a "Search" heading.
 */
internal fun MacrobenchmarkScope.openTab(label: String) {
    waitFor(By.text(label))
    device.findObjects(By.text(label)).last().click()
    device.waitForIdle()
}

/** Types [query] one character at a time into the search field, as a user would. */
internal fun MacrobenchmarkScope.typeSearch(query: String) {
    val field = waitFor(By.clazz("android.widget.EditText"))
    field.click()
    query.indices.forEach { end ->
        field.text = query.substring(0, end + 1)
    }
}

/** Searches for [query] and waits for a result named [resultName]. */
internal fun MacrobenchmarkScope.searchFor(
    query: String,
    resultName: String,
) {
    openTab("Search")
    typeSearch(query)
    waitFor(By.text(resultName))
}

/** Opens the browse list labelled [kindLabel] (e.g. "Monsters") and waits for its first rows. */
internal fun MacrobenchmarkScope.openKindList(kindLabel: String) {
    openTab("Browse")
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
