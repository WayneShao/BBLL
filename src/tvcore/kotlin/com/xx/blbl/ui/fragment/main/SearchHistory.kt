@file:JvmName("SearchHistory")

package com.xx.blbl.ui.fragment.main

import com.xx.blbl.session.SessionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Cache key shared with the search restore path. */
private const val RECENT_SEARCH_KEY = "recentSearch"

/**
 * Budget check applied to the entries already in [history], before the new
 * keyword is appended.
 */
private const val RECENT_SEARCH_MAX_LENGTH = 90

/**
 * Record [keyword] in [history] and persist the updated list exactly once.
 *
 * This is the shared body of the regular and T9 search callbacks. It mirrors
 * the shipped 1.5.2 sequence: remove the first entry equal to [keyword], then,
 * if the remaining entries already exceed [RECENT_SEARCH_MAX_LENGTH]
 * characters, remove exactly one more entry (index 0). The keyword is appended
 * afterwards, so the result may still be over the budget. The list is mutated
 * in place so the screen that renders it sees the same order the cache
 * receives, and the write happens whether or not the response carried
 * renderable data.
 */
fun recordRecentSearch(
    scope: CoroutineScope,
    store: Lazy<SessionState>,
    history: ArrayList<String>,
    keyword: String,
) {
    val duplicate = history.indexOfFirst { it == keyword }
    if (duplicate >= 0) {
        history.removeAt(duplicate)
    }
    if (history.sumOf { it.length } > RECENT_SEARCH_MAX_LENGTH) {
        history.removeAt(0)
    }
    history.add(keyword)
    scope.launch {
        store.value.diskCache.put(RECENT_SEARCH_KEY, history)
    }
}
