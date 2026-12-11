package com.xx.blbl.ui.fragment.main.home

import android.os.Bundle
import android.text.TextUtils
import android.view.View
import com.xx.blbl.model.video.VideoModel
import com.xx.blbl.network.NetResultCallback
import com.xx.blbl.network.NetworkManager
import com.xx.blbl.network.response.BaseResponse
import com.xx.blbl.network.response.RecommendListDataModel
import com.xx.blbl.ui.BaseListAdapter
import com.xx.blbl.ui.fragment.BaseListFragment
import com.xx.blbl.session.SessionState
import com.xx.blbl.ui.adapter.video.VideoCardAdapter as VideoAdapter
import kotlinx.coroutines.launch
import org.greenrobot.eventbus.EventBus
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode
import org.koin.java.KoinJavaComponent

/**
 * Home tab that lists the account's recommended videos.
 *
 * <p>Paging mirrors the shipped fragment: page one replaces the adapter and
 * writes the raw response to the screen cache, later pages append, and a short
 * raw page marks the list complete. The screen reloads on sign-in/user events
 * and scrolls back to the top on the page-level "backPressed" action, but only
 * while this tab is the visible one.</p>
 */
class RecommendVideosFragment : BaseListFragment<VideoModel>() {

    /** Video adapter, created lazily by [j0]. */
    @JvmField
    var videoAdapter: VideoAdapter? = null

    /** Lazily resolved network service. */
    @JvmField
    val networkManager: Lazy<NetworkManager> =
        lazy { KoinJavaComponent.get(NetworkManager::class.java) }

    /** Session/playback state, resolved from Koin when the page is built. */
    @JvmField
    val session: SessionState = KoinJavaComponent.get(SessionState::class.java)

    /** Number of items requested per page. */
    @JvmField
    val pageSize: Int = 24

    /**
     * Desktop feed cursor. It is independent of the adapter page: it advances
     * on every successful response, including refreshes, so the feed keeps
     * handing out unseen items instead of repeating the first batch.
     */
    @Volatile
    private var freshIndex: Int = 0

    /** Distinguishes the first page-one request (fresh_type=0) from a refresh (3). */
    @Volatile
    private var hasRequestedFirstPage: Boolean = false

    /** The shipped page saves nothing of its own. */
    override fun onSaveInstanceState(outState: Bundle) {
    }

    override fun onStart() {
        super.onStart()
        EventBus.getDefault().register(this)
    }

    override fun onStop() {
        super.onStop()
        EventBus.getDefault().unregister(this)
    }

    override fun cacheKey(): String = "recommendCacheList"

    override fun onCacheRestored(obj: Any) {
        if (obj is List<*>) {
            try {
                val adapter = videoAdapter ?: throw UninitializedPropertyAccessException(
                    "lateinit property adapter has not been initialized",
                )
                adapter.replaceItems(obj)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    override fun bindContentView(view: View) {
        super.bindContentView(view)
        setHasMorePages(session.isSignedIn)
    }

    override fun createAdapter(): BaseListAdapter {
        val adapter = VideoAdapter(0)
        videoAdapter = adapter
        return adapter
    }

    override fun loadPage(page: Int) {
        if (page == 1) {
            restoreCacheOnce()
        }
        isLoadingMore = true
        getIoScope().launch { fetch(page) }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onMessageEvent(str: String) {
        if ((str == "signIn" || str == "updateUserInfo" || str == "clickTab0" ||
                str == "clickTopTab0" || str == "keyMenuPress") && !isHidden) {
            setHasMorePages(session.isSignedIn)
            reloadFirstPage()
        } else {
            if (str != "backPressed" || isHidden) {
                return
            }
            scrollToTop()
        }
    }

    /** Requests one page of recommendations on the IO scope. */
    private suspend fun fetch(page: Int) {
        // 0 = first load, 3 = refresh, 4 = load more; the cursor itself is
        // independent of the adapter page and advances on every success.
        val freshType = when {
            !hasRequestedFirstPage -> 0
            page == 1 -> 3
            else -> 4
        }
        val requestIndex = freshIndex
        networkManager.value.getRecommendVideos(
            requestIndex,
            pageSize,
            freshType,
            object : NetResultCallback<BaseResponse<RecommendListDataModel<VideoModel>>> {
                override fun onResponse(
                    response: BaseResponse<RecommendListDataModel<VideoModel>>?,
                ) {
                    freshIndex = requestIndex + 1
                    if (page == 1) {
                        hasRequestedFirstPage = true
                    }
                    isLoadingMore = false
                    mainScope.launch { handleResponse(page, response) }
                }

                override fun onFailure(throwable: Throwable?) {
                    mainScope.launch { handleFailure(page) }
                    isLoadingMore = false
                }
            },
        )
    }

    /** Failure path: page one with an empty adapter shows the network error. */
    private fun handleFailure(page: Int) {
        if (page == 1) {
            val adapter = videoAdapter ?: throw UninitializedPropertyAccessException(
                "lateinit property adapter has not been initialized",
            )
            if (adapter.items.size < 1) {
                showNetworkError()
            }
        }
        setLoading(false)
    }

    /**
     * Success path.
     *
     * <p>Items without a title or bvid are dropped before reaching the
     * adapter, but the raw page still drives the cache write and the
     * end-of-list check.</p>
     */
    private fun handleResponse(
        page: Int,
        response: BaseResponse<RecommendListDataModel<VideoModel>>?,
    ) {
        setLoading(false)
        val item = response?.data?.item ?: return
        val filtered = ArrayList<VideoModel>()
        for (video in item) {
            if (!TextUtils.isEmpty(video.title) && !TextUtils.isEmpty(video.bvid)) {
                filtered.add(video)
            }
        }
        if (filtered.isNotEmpty()) {
            showContent()
            if (page == 1) {
                val adapter = videoAdapter ?: throw UninitializedPropertyAccessException(
                    "lateinit property adapter has not been initialized",
                )
                adapter.replaceItems(filtered)
                setHasMorePages(true)
                saveCache(item)
                scrollToTop()
            } else {
                val adapter = videoAdapter ?: throw UninitializedPropertyAccessException(
                    "lateinit property adapter has not been initialized",
                )
                adapter.appendItems(filtered)
            }
            if (item.size < pageSize) {
                setHasMorePages(false)
            }
        } else if (page == 1) {
            showEmpty()
        }
    }
}
