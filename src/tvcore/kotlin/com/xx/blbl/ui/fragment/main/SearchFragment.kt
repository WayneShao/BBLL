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
import com.xx.blbl.model.search.SearchVideoFilter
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
 * <p>The screen has two states. While the user types, [keyboardView] owns the input and
 * the page shows the hot words in [hotWordRecyclerView] plus suggestions or recent searches in
 * [suggestRecyclerView]. Submitting a keyword hides all three and reveals [resultContainer], the result
 * pager, whose first tab also carries the order control ([orderButton]).</p>
 *
 * <p>Input reaches the page from two places and must converge on one search:
 * the on-screen keyboard calls [m0] to append a key, [l0] to delete one, [k0]
 * to reset the input and [o0] to submit, while the IME action and the
 * keyboard's search key both go through [submitSearchInput]. Both submit paths
 * trim the text exactly like the shipped Java page, then call [o0] once.</p>
 *
 * <p>Field names are the shipped ones, as in [com.xx.blbl.ui.j]: the click and
 * response callbacks [D] and [G] in this package are the original named
 * classes and still read [searchEditText], [suggestRecyclerView], [suggestAdapter], [hotWordAdapter], [resultsPager], [session], [currentKeyword] and [recentKeywords]
 * directly, so those fields stay Java-visible.</p>
 */
class SearchFragment : com.xx.blbl.ui.fragment.BaseTabFragment(), com.xx.blbl.ui.view.keyboard.SearchKeyboardListener, View.OnClickListener {

    /** Search box. The keyboard and the IME action both write through it. */
    @JvmField
    var searchEditText: AppCompatEditText? = null

    /** On-screen keyboard; reports every key to this page through [s5.a]. */
    @JvmField
    var keyboardView: KeyboardView? = null

    /** Centre list: suggestions while typing, recent searches when idle. */
    @JvmField
    var suggestRecyclerView: RecyclerView? = null

    /** End list: hot words. */
    @JvmField
    var hotWordRecyclerView: RecyclerView? = null

    /** Adapter of [suggestRecyclerView]. */
    @JvmField
    var suggestAdapter: HotWordAdapter? = null

    /** Adapter of [hotWordRecyclerView]. */
    @JvmField
    var hotWordAdapter: HotWordAdapter? = null

    /** Result container; hidden until a search has something to show. */
    @JvmField
    var resultContainer: ConstraintLayout? = null

    /** Result tab strip, filled by [SearchResultsPager.titleAt]. */
    @JvmField
    var resultTabLayout: TabLayout? = null

    /** Result pager. */
    @JvmField
    var resultViewPager: ViewPager2? = null

    /** Order button; only the first result tab shows it. */
    @JvmField
    var orderButton: LinearLayoutCompat? = null

    /** Current order label inside [orderButton]. */
    @JvmField
    var orderTextView: AppCompatTextView? = null

    /** Filter button shown alongside [orderButton] on the video result tab. */
    @JvmField
    var filterButton: LinearLayoutCompat? = null

    @JvmField
    var filterTextView: AppCompatTextView? = null

    /** Result pager adapter. */
    @JvmField
    var resultsPager: SearchResultsPager? = null

    /** Network manager, resolved lazily from Koin. */
    @JvmField
    val networkManager: Lazy<NetworkManager> = lazy { KoinJavaComponent.get(NetworkManager::class.java) }

    /** Session state and its disk cache, resolved lazily from Koin. */
    @JvmField
    val session: Lazy<SessionState> = lazy { KoinJavaComponent.get(SessionState::class.java) }

    /** Keyword of the search on screen; empty until the first submission. */
    @JvmField
    var currentKeyword: String = ""

    /**
     * Generation of the in-flight "search all" request. Incremented on every
     * submission and invalidated in [onDestroyView]; a response whose captured
     * generation no longer matches must not touch history or the result pager.
     */
    @JvmField
    var searchAllGen: Int = 0

    /** Recent searches, oldest first; also the cache payload. */
    @JvmField
    val recentKeywords: ArrayList<String> = ArrayList()

    /** Row click target of both lists and the hot-word response callback. */
    private val hotWordCallback = SearchHotWordCallback(this)

    /** Result tab mediator, detached with the view. */
    private var tabs: TabLayoutMediator? = null

    /**
     * Keeps the order button on the first result tab only: it sorts the video
     * tab, and the other tabs would apply it to a list it does not order.
     */
    private val showSortOnFirstPage = object : ViewPager2.OnPageChangeCallback() {
        override fun onPageSelected(position: Int) {
            val vis = if (resultsPager?.isVideoTab(position) == true) View.VISIBLE else View.GONE
            orderButton?.visibility = vis
            filterButton?.visibility = vis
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
        currentKeyword = keyword
        searchEditText?.setText(keyword)
        onSubmitSearch()
    }

    override fun contentLayoutRes(): Int = R.layout.fragment_search_new

    override fun bindContentView(view: View) {
        searchEditText = view.findViewById(R.id.edit_text)
        keyboardView = view.findViewById<KeyboardView>(R.id.view_keyboard)?.also {
            it.setKeySelectListener(this)
        }

        suggestRecyclerView = view.findViewById<RecyclerView>(R.id.recycler_view_center)?.also {
            it.layoutManager = LinearLayoutManager(view.context)
        }
        suggestAdapter = HotWordAdapter(1).also { adapter -> suggestRecyclerView?.adapter = adapter }

        hotWordRecyclerView = view.findViewById<RecyclerView>(R.id.recycler_view_end)?.also {
            it.layoutManager = LinearLayoutManager(view.context)
        }
        hotWordAdapter = HotWordAdapter(1).also { adapter -> hotWordRecyclerView?.adapter = adapter }

        resultContainer = view.findViewById(R.id.view_search_result)
        resultTabLayout = view.findViewById(R.id.tab_search_result)
        resultViewPager = view.findViewById(R.id.view_pager_result)
        orderButton = view.findViewById<LinearLayoutCompat>(R.id.button_order)?.also {
            it.setOnClickListener(this)
        }
        orderTextView = view.findViewById(R.id.text_order)
        filterButton = view.findViewById<LinearLayoutCompat>(R.id.button_filter)?.also {
            it.setOnClickListener(this)
        }
        filterTextView = view.findViewById(R.id.text_filter)

        val results = SearchResultsPager()
        resultsPager = results
        resultViewPager?.let { pager ->
            pager.adapter = results
            resultTabLayout?.let { strip ->
                tabs = TabLayoutMediator(strip, pager) { tab, index ->
                    tab.text = results.titleAt(index)
                }
                tabs?.attach()
            }
            pager.registerOnPageChangeCallback(showSortOnFirstPage)
            pager.post(openInitialKeyword)
        }

        networkManager.value.getSearchHotWord(hotWordCallback)
        onClearInput()
        hotWordAdapter?.itemClickListener = hotWordCallback
        suggestAdapter?.itemClickListener = hotWordCallback
        searchEditText?.setOnEditorActionListener { _, _, _ ->
            submitSearchInput()
            false
        }
    }

    /**
     * Rebuilds the centre list from the recent searches.
     *
     * <p>The in-memory list wins. When it is still empty the session cache key
     * {@code "recentSearch"} - written by [recordRecentSearch] - is read once;
     * a hit repopulates [recentKeywords], a miss means there is no history at all, so the
     * empty centre list is hidden instead of left as a blank strip under the
     * keyboard. The rebuild itself runs on the main scope because it touches
     * the adapters.</p>
     */
    override fun onClearInput() {
        getIoScope().launch {
            if (recentKeywords.isNotEmpty()) {
                publishRecentSearches()
                return@launch
            }
            val cached = session.value.diskCache.getObject("recentSearch")
            when {
                cached == null -> mainScope.launch { suggestRecyclerView?.visibility = View.GONE }
                cached is List<*> && cached.isNotEmpty() -> {
                    @Suppress("UNCHECKED_CAST")
                    val keywords = cached as List<String>
                    recentKeywords.clear()
                    recentKeywords.addAll(keywords)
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
        searchEditText?.setText(shortened)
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
        searchEditText?.setText(combined)
        if (combined.length > 1) {
            networkManager.value.getSearchSuggest(combined, SearchResultCallback(this, 0).asCallback())
        }
    }

    /** Swaps the keyboard/suggestion state for the result pager, or back. */
    fun setResultsVisible(show: Boolean) {
        val typing = if (show) View.GONE else View.VISIBLE
        resultContainer?.visibility = if (show) View.VISIBLE else View.GONE
        keyboardView?.visibility = typing
        suggestRecyclerView?.visibility = typing
        hotWordRecyclerView?.visibility = typing
    }

    /** Submits [currentKeyword] to the search endpoint, or reports the missing keyword. */
    override fun onSubmitSearch() {
        if (currentKeyword.isNotEmpty()) {
            searchAllGen++
            networkManager.value.searchAll(currentKeyword, SearchResultCallback(this, 1).asCallback())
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
        searchEditText?.setText("")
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
        currentKeyword = currentInput()
        onSubmitSearch()
    }

    override fun onClick(view: View) {
        val context = context ?: return
        if (view == orderButton) {
            SearchSortDialog.show(context, orderTextView) { order -> resultsPager?.setVideoOrder(order) }
            return
        }
        if (view == filterButton) {
            val current = resultsPager?.getVideoFilter() ?: SearchVideoFilter.DEFAULT
            SearchFilterDialog.show(context, current) { nextFilter ->
                filterTextView?.text = nextFilter.summaryLabel()
                resultsPager?.setVideoFilter(nextFilter)
            }
        }
    }

    override fun onDestroyView() {
        searchAllGen++
        resultViewPager?.let { pager ->
            pager.removeCallbacks(openInitialKeyword)
            pager.unregisterOnPageChangeCallback(showSortOnFirstPage)
        }
        tabs?.detach()
        tabs = null
        filterButton = null
        filterTextView = null
        super.onDestroyView()
    }

    /**
     * Renders [recentKeywords] as history rows and hands them to the centre list.
     *
     * <p>Port of the shipped static history helper and its coroutine hop:
     * every keyword becomes a chip with the history icon
     * ({@code hot_id = "-1"}) and the keyword as both value and label, and the
     * list is shown only when it has rows.</p>
     */
    private fun publishRecentSearches() {
        val rows = recentKeywords.map { text ->
            HotWordModel().apply {
                keyword = text
                show_name = text
                hot_id = "-1"
            }
        }
        mainScope.launch {
            suggestAdapter?.submitItems(rows)
            suggestRecyclerView?.visibility = if (rows.isEmpty()) View.GONE else View.VISIBLE
        }
    }

    /**
     * Current input, trimmed like the shipped Java code: every code unit up to
     * and including U+0020, not Kotlin's Unicode whitespace. A missing box or
     * a missing text still yields {@code "null"}, exactly as the
     * {@code String.valueOf(...)} call in the original did.
     */
    private fun currentInput(): String = searchEditText?.text.toString().trim { it <= ' ' }

    /**
     * [G] is the shipped raw-typed response callback: mode 0 shapes the
     * suggestion chips, mode 1 records the search and submits the result page.
     * Kotlin has no raw types, so each request restores the parameterization
     * its {@code NetworkManager} method declares.
     */
    @Suppress("UNCHECKED_CAST")
    private fun <T> SearchResultCallback.asCallback(): NetResultCallback<T> = this as NetResultCallback<T>
}
