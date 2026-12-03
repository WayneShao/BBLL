@file:JvmName("RecentSearches")

package com.xx.blbl.ui.fragment.main

import kotlinx.coroutines.launch

fun B.restoreRecentSearches() {
    getIoScope().launch {
        if (a1.isEmpty()) {
            val cached = X0.value.diskCache.getObject("recentSearch")
            if (cached !is List<*> || cached.isEmpty()) return@launch
            a1.clear()
            @Suppress("UNCHECKED_CAST")
            a1.addAll(cached as List<String>)
        }
        mainScope.launch {
            RecentSearchView.show(context, M0, N0, a1) { chip ->
                b1 = 0
                val word = chip.tag as String
                Z0 = word
                J0?.setText(word)
                j0()
            }
        }
    }
}
