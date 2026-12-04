package com.xx.blbl.ui.fragment.main.me

import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.xx.blbl.model.series.FollowStatusFilter
import com.xx.blbl.ui.dialog.FollowStatusDialog
import com.xx.blbl.R
import com.xx.blbl.model.series.SeriesModel
import com.xx.blbl.network.NetResultCallback
import com.xx.blbl.network.NetworkManager
import com.xx.blbl.network.response.BaseResponse
import com.xx.blbl.network.response.MyFollowingResponseWrapper
import com.xx.blbl.ui.BaseListAdapter
import com.xx.blbl.ui.fragment.BaseListFragment
import com.xx.blbl.session.SessionState
import com.xx.blbl.ui.adapter.video.SeriesCardAdapter as SeriesAdapter
import java.io.Serializable
import kotlinx.coroutines.launch
import org.greenrobot.eventbus.EventBus
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode
import org.koin.java.KoinJavaComponent

/**
 * The "following" tab: followed series or followed animation.
 *
 * <p>The same fragment is created twice by the pager with {@code type=1}
 * (series) and {@code type=2} (animation); the type selects the request and the
 * cache key. Page one replaces the adapter and caches the list, later pages
 * append, and a short page marks the list complete. An empty page shows the
 * empty panel and stops paging. The screen reloads on sign-in/user/tab
 * events.</p>
 */
class FollowedSeriesFragment : BaseListFragment<SeriesModel>() {

    /** Following adapter, created by [j0]. */
    @JvmField
    var seriesAdapter: SeriesAdapter? = null

    /** Lazily resolved network service. */
    @JvmField
    val networkManager: Lazy<NetworkManager> =
        lazy { KoinJavaComponent.get(NetworkManager::class.java) }

    /** Session state, resolved lazily from Koin. */
    @JvmField
    val session: Lazy<SessionState> =
        lazy { KoinJavaComponent.get(SessionState::class.java) }

    /** Number of items requested per page. */
    @JvmField
    val pageSize: Int = 20

    /** Following type: 1 bangumi, 2 cinema (from the fragment arguments). */
    @JvmField
    var seriesType: Int = 1

    @JvmField
    var followStatusFilter: FollowStatusFilter = FollowStatusFilter.ALL

    private var statusButton: TextView? = null

    private var fetchGeneration: Int = 0

    /** Set once a network response was applied; a late cache restore must not overwrite it. */
    private var hasNetworkResult: Boolean = false

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (hidden) {
            return
        }
        adapter().restoreLastFocus()
    }

    override fun onStart() {
        super.onStart()
        EventBus.getDefault().register(this)
    }

    override fun onStop() {
        super.onStop()
        EventBus.getDefault().unregister(this)
    }

    override fun cacheKey(): String =
        if (seriesType == 2) "followingSeriesCacheList" else "followingAnimationCacheList"

    override fun onCacheRestored(obj: Any) {
        // A cache restore that lands after a real network page (or while a
        // non-ALL filter is active) must not replace what is on screen.
        if (followStatusFilter != FollowStatusFilter.ALL || hasNetworkResult || view == null) {
            return
        }
        if (obj is List<*>) {
            try {
                adapter().replaceItems(obj)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    override fun onRetryLoad() {
        if (session.value.isSignedIn) {
            reloadFirstPage()
            return
        }
        val activity = hostActivity
        activity?.openSignIn()
    }

    override fun bindContentView(view: View) {
        super.bindContentView(view)
        val rv = recyclerView ?: return
        val parent = rv.parent as? ViewGroup ?: return
        val ctx = view.context
        val density = ctx.resources.displayMetrics.density
        val barHeight = (44f * density + 0.5f).toInt()
        val chip = TextView(ctx).apply {
            id = View.generateViewId()
            isFocusable = true
            isClickable = true
            setBackgroundResource(R.drawable.cell_background)
            setTextColor(ContextCompat.getColor(ctx, R.color.white))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER_VERTICAL
            val hPad = (16f * density + 0.5f).toInt()
            val vPad = (6f * density + 0.5f).toInt()
            setPadding(hPad, vPad, hPad, vPad)
            text = ctx.getString(R.string.follow_status_button_prefix) + FollowStatusDialog.label(ctx, followStatusFilter)
            setOnClickListener {
                val hostCtx = context ?: return@setOnClickListener
                FollowStatusDialog.show(hostCtx, followStatusFilter) { next ->
                    if (next != followStatusFilter) {
                        followStatusFilter = next
                        text = hostCtx.getString(R.string.follow_status_button_prefix) + FollowStatusDialog.label(hostCtx, next)
                        reloadFirstPage()
                    }
                }
            }
        }
        val lp = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.TOP or Gravity.END
            topMargin = (6f * density + 0.5f).toInt()
            marginEnd = (16f * density + 0.5f).toInt()
        }
        rv.setPadding(rv.paddingLeft, rv.paddingTop + barHeight, rv.paddingRight, rv.paddingBottom)
        parent.addView(chip, lp)
        statusButton = chip
    }

    override fun createAdapter(): BaseListAdapter {
        val adapter = SeriesAdapter(0)
        seriesAdapter = adapter
        return adapter
    }

    override fun spanCount(): Int = 6

    override fun loadPage(page: Int) {
        if (!session.value.isSignedIn) {
            showErrorPanel(R.mipmap.empty, getString(R.string.need_sign_in))
        } else {
            isLoadingMore = true
            if (page == 1 && followStatusFilter == FollowStatusFilter.ALL) {
                restoreCacheOnce()
            }
            val gen = if (page == 1) ++fetchGeneration else fetchGeneration
            val status = followStatusFilter
            getIoScope().launch { fetch(page, status, gen) }
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onMessageEvent(str: String) {
        if (str == "clickTab4" || str == "updateUserInfo" || str == "signIn") {
            reloadFirstPage()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let { seriesType = it.getInt("type") }
    }

    /** Requests one following page on the IO scope. */
    private suspend fun fetch(page: Int, status: FollowStatusFilter, gen: Int) {
        networkManager.value.getMyFollowingSeries(
            seriesType,
            status.getCode(),
            page,
            pageSize,
            session.value.userMid,
            object : NetResultCallback<BaseResponse<MyFollowingResponseWrapper>> {
                override fun onResponse(
                    response: BaseResponse<MyFollowingResponseWrapper>?,
                ) {
                    if (gen != fetchGeneration) {
                        return
                    }
                    isLoadingMore = false
                    mainScope.launch { handleResponse(page, status, gen, response) }
                }

                override fun onFailure(throwable: Throwable?) {
                    if (gen != fetchGeneration) {
                        return
                    }
                    mainScope.launch { handleFailure(page, gen) }
                }
            },
        )
    }

    /**
     * Success path.
     *
     * <p>An empty page shows the empty panel and stops paging; otherwise page
     * one replaces the adapter and caches the list, later pages append, and a
     * short raw page marks the list complete.</p>
     */
    private fun handleResponse(
        page: Int,
        status: FollowStatusFilter,
        gen: Int,
        response: BaseResponse<MyFollowingResponseWrapper>?,
    ) {
        if (gen != fetchGeneration) {
            return
        }
        hasNetworkResult = true
        setLoading(false)
        val list = response?.data?.list
        if (list == null || list.isEmpty()) {
            if (page == 1) {
                adapter().replaceItems(emptyList<SeriesModel>())
                if (status == FollowStatusFilter.ALL) {
                    showEmpty()
                } else {
                    showContent()
                    context?.let { com.xx.blbl.ui.view.InAppToast.show(it, getString(R.string.search_empty), 0) }
                }
            }
            setHasMorePages(false)
            return
        }
        showContent()
        if (page == 1) {
            adapter().replaceItems(list)
            setHasMorePages(true)
            if (status == FollowStatusFilter.ALL) {
                @Suppress("UNCHECKED_CAST")
                saveCache(list as Serializable)
            }
            scrollToTop()
        } else {
            adapter().appendItems(list)
        }
        if (list.size < pageSize) {
            setHasMorePages(false)
        }
    }

    /** Failure path: page one shows the network error panel. */
    private fun handleFailure(page: Int, gen: Int) {
        if (gen != fetchGeneration) {
            return
        }
        if (page == 1) {
            showNetworkError()
        }
        setLoading(false)
        isLoadingMore = false
    }

    override fun onDestroyView() {
        // Invalidate in-flight pages and drop the chip view before the tree goes away.
        fetchGeneration++
        statusButton = null
        super.onDestroyView()
    }

    private fun adapter(): SeriesAdapter =
        seriesAdapter ?: throw UninitializedPropertyAccessException(
            "lateinit property adapter has not been initialized",
        )
}
