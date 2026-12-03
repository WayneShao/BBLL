package com.xx.blbl.ui.fragment.main.home

import com.xx.blbl.model.video.VideoModel
import com.xx.blbl.network.NetResultCallback
import com.xx.blbl.network.NetworkManager
import com.xx.blbl.network.response.BaseResponse
import com.xx.blbl.network.response.ListDataModel
import com.xx.blbl.ui.MainActivity
import com.xx.blbl.ui.BaseListAdapter
import com.xx.blbl.ui.fragment.BaseListFragment
import com.xx.blbl.ui.view.InAppToast
import com.xx.blbl.ui.adapter.video.VideoCardAdapter as VideoAdapter
import kotlinx.coroutines.launch
import org.greenrobot.eventbus.EventBus
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode
import org.koin.java.KoinJavaComponent

/**
 * Home tab that lists the platform's hot videos.
 *
 * <p>Paging mirrors the shipped fragment: page one replaces the adapter and
 * writes the response to the screen cache, later pages append, and a short page
 * marks the list complete. The list reloads on the hot-tab menu events and
 * scrolls back to the top on the page-level "backPressed" action, but only
 * while this tab is the visible one.</p>
 */
class HotVideosFragment : BaseListFragment<VideoModel>() {

    /** Video adapter, created lazily by [j0]. */
    @JvmField
    var videoAdapter: VideoAdapter? = null

    /** Lazily resolved network service. */
    @JvmField
    val networkManager: Lazy<NetworkManager> =
        lazy { KoinJavaComponent.get(NetworkManager::class.java) }

    /** Number of items requested per page. */
    @JvmField
    val pageSize: Int = 24

    override fun onStart() {
        super.onStart()
        EventBus.getDefault().register(this)
    }

    override fun onStop() {
        super.onStop()
        EventBus.getDefault().unregister(this)
    }

    override fun cacheKey(): String = "hotCacheList"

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
        if ((str == "clickTab0" || str == "clickTopTab1" || str == "keyMenuPress") &&
            !isHidden
        ) {
            reloadFirstPage()
        } else {
            if (str != "backPressed" || isHidden) {
                return
            }
            scrollToTop()
        }
    }

    /** Requests one page of hot videos on the IO scope. */
    private suspend fun fetch(page: Int) {
        networkManager.value.getHotVideos(
            page,
            pageSize,
            object : NetResultCallback<BaseResponse<ListDataModel<VideoModel>>> {
                override fun onResponse(
                    response: BaseResponse<ListDataModel<VideoModel>>?,
                ) {
                    isLoadingMore = false
                    mainScope.launch { handleResponse(page, response) }
                }

                override fun onFailure(throwable: Throwable?) {
                    isLoadingMore = false
                    mainScope.launch { handleFailure(page, throwable) }
                }
            },
        )
    }

    /**
     * Failure path: page one with an empty adapter shows the network error and
     * a toast with the throwable message while the host activity is alive.
     */
    private fun handleFailure(page: Int, throwable: Throwable?) {
        if (page == 1) {
            val adapter = videoAdapter ?: throw UninitializedPropertyAccessException(
                "lateinit property adapter has not been initialized",
            )
            if (adapter.items.size < 1) {
                showNetworkError()
            }
        }
        setLoading(false)
        val activity = context as? MainActivity
        if (activity != null && !activity.isFinishing) {
            InAppToast.show(activity, throwable?.message.toString(), 0)
        }
    }

    /**
     * Success path.
     *
     * <p>Page one replaces the adapter, flags the list as loaded and writes the
     * raw page to the screen cache; later pages append. A page shorter than
     * [pageSize] marks the list complete, and an empty first page shows the empty
     * panel.</p>
     */
    private fun handleResponse(
        page: Int,
        response: BaseResponse<ListDataModel<VideoModel>>?,
    ) {
        setLoading(false)
        val list = response?.data?.list ?: return
        if (list.isEmpty()) {
            if (page == 1) {
                showEmpty()
            }
            return
        }
        showContent()
        if (page == 1) {
            val adapter = videoAdapter ?: throw UninitializedPropertyAccessException(
                "lateinit property adapter has not been initialized",
            )
            adapter.replaceItems(list)
            setHasMorePages(true)
            saveCache(list)
            scrollToTop()
        } else {
            val adapter = videoAdapter ?: throw UninitializedPropertyAccessException(
                "lateinit property adapter has not been initialized",
            )
            adapter.appendItems(list)
        }
        if (list.size < pageSize) {
            setHasMorePages(false)
        }
    }
}
