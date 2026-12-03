@file:JvmName("RecentSearches")

package com.xx.blbl.ui.fragment.main

import kotlinx.coroutines.launch

fun LegacySearchFragment.restoreRecentSearches() {
    getIoScope().launch {
        if (recentKeywords.isEmpty()) {
            val cached = session.value.diskCache.getObject("recentSearch")
            if (cached !is List<*> || cached.isEmpty()) return@launch
            recentKeywords.clear()
            @Suppress("UNCHECKED_CAST")
            recentKeywords.addAll(cached as List<String>)
        }
        mainScope.launch {
            RecentSearchView.show(context, recentTitleView, recentFlexLayout, recentKeywords) { chip ->
                currentOrderIndex = 0
                val word = chip.tag as String
                currentKeyword = word
                searchEditText?.setText(word)
                submitSearch()
            }
        }
    }
}
