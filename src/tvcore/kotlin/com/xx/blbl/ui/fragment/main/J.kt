package com.xx.blbl.ui.fragment.main

import android.view.View
import androidx.appcompat.widget.AppCompatEditText
import androidx.appcompat.widget.AppCompatTextView
import androidx.appcompat.widget.LinearLayoutCompat
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.xx.blbl.session.SessionState
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayoutMediator
import com.xx.blbl.R
import com.xx.blbl.model.search.HotWordModel
import com.xx.blbl.network.NetResultCallback
import com.xx.blbl.network.NetworkManager
import com.xx.blbl.ui.adapter.search.SearchResultsPager
import com.xx.blbl.ui.view.InAppToast
import com.xx.blbl.ui.view.keyboard.KeyboardView
import com.xx.blbl.ui.adapter.search.SearchKeywordAdapter as HotWordAdapter
import kotlinx.coroutines.launch
import org.koin.java.KoinJavaComponent

/**
 * T9 search screen: on-screen keyboard, suggestion/history/hot-word lists and
 * the tabbed result pager.
 *
 * <p>The screen has two states. While the user types, [H0] owns the input and
 * the page shows the hot words in [J0] plus suggestions or recent searches in
 * [I0]. Submitting a keyword hides all three and reveals [M0], the result
 * pager, whose first tab also carries the order control ([P0]).</p>
 *
 * <p>Input reaches the page from two places and must converge on one search:
 * the on-screen keyboard calls [m0] to append a key, [l0] to delete one, [k0]
 * to reset the input and [o0] to submit, while the IME action and the
 * keyboard's search key both go through [submitSearchInput]. Both submit paths
 * trim the text exactly like the shipped Java page, then call [o0] once.</p>
 *
 * <p>Field names are the shipped ones, as in [com.xx.blbl.ui.j]: the click and
 * response callbacks [D] and [G] in this package are the original named
 * classes and still read [G0], [I0], [K0], [L0], [R0], [T0], [U0] and [V0]
 * directly, so those fields stay Java-visible.</p>
 */
class J : com.xx.blbl.ui.fragment.BaseTabFragment(), com.xx.blbl.ui.view.keyboard.SearchKeyboardListener, View.OnClickListener {

    /** Search box. The keyboard and the IME action both write through it. */
    @JvmField
    var G0: AppCompatEditText? = null

    /** On-screen keyboard; reports every key to this page through [s5.a]. */
    @JvmField
    var H0: KeyboardView? = null

    /** Centre list: suggestions while typing, recent searches when idle. */
    @JvmField
    var I0: RecyclerView? = null

    /** End list: hot words. */
    @JvmField
    var J0: RecyclerView? = null

    /** Adapter of [I0]. */
    @JvmField
    var K0: HotWordAdapter? = null

    /** Adapter of [J0]. */
    @JvmField
    var L0: HotWordAdapter? = null

    /** Result container; hidden until a search has something to show. */
    @JvmField
    var M0: ConstraintLayout? = null

    /** Result tab strip, filled by [SearchResultsPager.titleAt]. */
    @JvmField
    var N0: TabLayout? = null

    /** Result pager. */
    @JvmField
    var O0: ViewPager2? = null

    /** Order button; only the first result tab shows it. */
    @JvmField
    var P0: LinearLayoutCompat? = null

    /** Current order label inside [P0]. */
    @JvmField
    var Q0: AppCompatTextView? = null

    /** Result pager adapter. */
    @JvmField
    var R0: SearchResultsPager? = null

    /** Network manager, resolved lazily from Koin. */
    @JvmField
    val S0: Lazy<NetworkManager> = lazy { KoinJavaComponent.get(NetworkManager::class.java) }

    /** Session state and its disk cache, resolved lazily from Koin. */
    @JvmField
    val T0: Lazy<SessionState> = lazy { KoinJavaComponent.get(SessionState::class.java) }

    /** Keyword of the search on screen; empty until the first submission. */
    @JvmField
    var U0: String = ""

    /** Recent searches, oldest first; also the cache payload. */
    @JvmField
    val V0: ArrayList<String> = ArrayList()

    /** Row click target of both lists and the hot-word response callback. */
    private val W0 = D(this)

    /** Result tab mediator, detached with the view. */
    private var tabs: TabLayoutMediator? = null

    /**
     * Keeps the order button on the first result tab only: it sorts the video
     * tab, and the other tabs would apply it to a list it does not order.
     */
    private val showSortOnFirstPage = object : ViewPager2.OnPageChangeCallback() {
        override fun onPageSelected(position: Int) {
            P0?.visibility = if (position == 0) View.VISIBLE else View.GONE
        }
    }

    /**
     * Opens the keyword the screen was started with. Posted on the pager so it
     * runs after the first layout, and removed again in [onDestroyView].
     */
    private val openInitialKeyword = Runnable {
        val keyword = arguments?.getString("keyword")
        if (keyword.isNullOrEmpty()) {
            return@Runnable
        }
        U0 = keyword
        G0?.setText(keyword)
        onSubmitSearch()
    }

    override fun contentLayoutRes(): Int = R.layout.fragment_search_new

    override fun bindContentView(view: View) {
        G0 = view.findViewById(R.id.edit_text)
        H0 = view.findViewById<KeyboardView>(R.id.view_keyboard)?.also {
            it.setKeySelectListener(this)
        }

        I0 = view.findViewById<RecyclerView>(R.id.recycler_view_center)?.also {
            it.layoutManager = LinearLayoutManager(view.context)
        }
        K0 = HotWordAdapter(1).also { adapter -> I0?.adapter = adapter }

        J0 = view.findViewById<RecyclerView>(R.id.recycler_view_end)?.also {
            it.layoutManager = LinearLayoutManager(view.context)
        }
        L0 = HotWordAdapter(1).also { adapter -> J0?.adapter = adapter }

        M0 = view.findViewById(R.id.view_search_result)
        N0 = view.findViewById(R.id.tab_search_result)
        O0 = view.findViewById(R.id.view_pager_result)
        P0 = view.findViewById<LinearLayoutCompat>(R.id.button_order)?.also {
            it.setOnClickListener(this)
        }
        Q0 = view.findViewById(R.id.text_order)

        val results = SearchResultsPager()
        R0 = results
        O0?.let { pager ->
            pager.adapter = results
            N0?.let { strip ->
                tabs = TabLayoutMediator(strip, pager) { tab, index ->
                    tab.text = results.titleAt(index)
                }
                tabs?.attach()
            }
            pager.registerOnPageChangeCallback(showSortOnFirstPage)
            pager.post(openInitialKeyword)
        }

        S0.value.getSearchHotWord(W0)
        onClearInput()
        L0?.itemClickListener = W0
        K0?.itemClickListener = W0
        G0?.setOnEditorActionListener { _, _, _ ->
            submitSearchInput()
            false
        }
    }

    /**
     * Rebuilds the centre list from the recent searches.
     *
     * <p>The in-memory list wins. When it is still empty the session cache key
     * {@code "recentSearch"} - written by [recordRecentSearch] - is read once;
     * a hit repopulates [V0], a miss means there is no history at all, so the
     * empty centre list is hidden instead of left as a blank strip under the
     * keyboard. The rebuild itself runs on the main scope because it touches
     * the adapters.</p>
     */
    override fun onClearInput() {
        getIoScope().launch {
            if (V0.isNotEmpty()) {
                publishRecentSearches()
                return@launch
            }
            val cached = T0.value.diskCache.getObject("recentSearch")
            when {
                cached == null -> mainScope.launch { I0?.visibility = View.GONE }
                cached is List<*> && cached.isNotEmpty() -> {
                    @Suppress("UNCHECKED_CAST")
                    val keywords = cached as List<String>
                    V0.clear()
                    V0.addAll(keywords)
                    publishRecentSearches()
                }
            }
        }
    }

    /**
     * Deletes the last character. The shipped page trimmed the input first, so
     * a trailing space is removed by the backspace instead of surviving it.
     */
    override fun onBackspace() {
        val input = currentInput()
        if (input.isEmpty()) {
            return
        }
        val shortened = input.dropLast(1)
        G0?.setText(shortened)
        if (shortened.isEmpty()) {
            onClearInput()
        }
    }

    /**
     * Appends one keyboard key. The placeholder text of an untouched box is
     * not part of the query, and suggestions are only requested once the
     * input is longer than a single character.
     */
    override fun onAppendText(str: String) {
        var input = currentInput()
        if (input == getString(R.string.search)) {
            input = ""
        }
        val combined = input + str
        G0?.setText(combined)
        if (combined.length > 1) {
            S0.value.getSearchSuggest(combined, G(this, 0).asCallback())
        }
    }

    /** Swaps the keyboard/suggestion state for the result pager, or back. */
    fun n0(show: Boolean) {
        val typing = if (show) View.GONE else View.VISIBLE
        M0?.visibility = if (show) View.VISIBLE else View.GONE
        H0?.visibility = typing
        I0?.visibility = typing
        J0?.visibility = typing
    }

    /** Submits [U0] to the search endpoint, or reports the missing keyword. */
    override fun onSubmitSearch() {
        if (U0.isNotEmpty()) {
            S0.value.searchAll(U0, G(this, 1).asCallback())
            return
        }
        hostActivity?.let { InAppToast.show(it, getString(R.string.empty_keyword), 0) }
    }

    /**
     * Clear key: empties the box and restores the idle list once.
     *
     * <p>[k0] is the only place that rebuilds the centre list, so calling it
     * exactly once is what turns the suggestions back into the recent
     * searches.</p>
     */
    override fun clearSearchInput() {
        G0?.setText("")
        onClearInput()
    }

    /**
     * Search key and IME action: capture the box and submit it once.
     *
     * <p>This is the shipped {@code s} handler for this screen. It reads the
     * text with {@code String.valueOf} semantics, so an absent box or an
     * absent text yields the literal {@code "null"} rather than a crash, and
     * trims it the way Java's {@code String.trim()} does.</p>
     */
    override fun submitSearchInput() {
        U0 = currentInput()
        onSubmitSearch()
    }

    override fun onClick(view: View) {
        if (view != P0) {
            return
        }
        val context = context ?: return
        SearchSortDialog.show(context, Q0) { order -> R0?.setVideoOrder(order) }
    }

    override fun onDestroyView() {
        O0?.let { pager ->
            pager.removeCallbacks(openInitialKeyword)
            pager.unregisterOnPageChangeCallback(showSortOnFirstPage)
        }
        tabs?.detach()
        tabs = null
        super.onDestroyView()
    }

    /**
     * Renders [V0] as history rows and hands them to the centre list.
     *
     * <p>Port of the shipped static history helper and its coroutine hop:
     * every keyword becomes a chip with the history icon
     * ({@code hot_id = "-1"}) and the keyword as both value and label, and the
     * list is shown only when it has rows.</p>
     */
    private fun publishRecentSearches() {
        val rows = V0.map { text ->
            HotWordModel().apply {
                keyword = text
                show_name = text
                hot_id = "-1"
            }
        }
        mainScope.launch {
            K0?.submitItems(rows)
            I0?.visibility = if (rows.isEmpty()) View.GONE else View.VISIBLE
        }
    }

    /**
     * Current input, trimmed like the shipped Java code: every code unit up to
     * and including U+0020, not Kotlin's Unicode whitespace. A missing box or
     * a missing text still yields {@code "null"}, exactly as the
     * {@code String.valueOf(...)} call in the original did.
     */
    private fun currentInput(): String = G0?.text.toString().trim { it <= ' ' }

    /**
     * [G] is the shipped raw-typed response callback: mode 0 shapes the
     * suggestion chips, mode 1 records the search and submits the result page.
     * Kotlin has no raw types, so each request restores the parameterization
     * its {@code NetworkManager} method declares.
     */
    @Suppress("UNCHECKED_CAST")
    private fun <T> G.asCallback(): NetResultCallback<T> = this as NetResultCallback<T>
}
