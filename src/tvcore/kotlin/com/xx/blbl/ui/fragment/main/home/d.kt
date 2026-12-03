package com.xx.blbl.ui.fragment.main.home

import com.xx.blbl.model.video.VideoModel
import com.xx.blbl.network.NetResultCallback
import com.xx.blbl.network.NetworkManager
import com.xx.blbl.network.response.BaseResponse
import com.xx.blbl.network.response.ListDataModel
import com.xx.blbl.ui.MainActivity
import com.xx.blbl.ui.BaseListAdapter
import com.xx.blbl.ui.fragment.b as BaseListFragment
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
class d : BaseListFragment<VideoModel>() {

    /** Video adapter, created lazily by [j0]. */
    @JvmField
    var O0: VideoAdapter? = null

    /** Lazily resolved network service. */
    @JvmField
    val P0: Lazy<NetworkManager> =
        lazy { KoinJavaComponent.get(NetworkManager::class.java) }

    /** Number of items requested per page. */
    @JvmField
    val Q0: Int = 24

    override fun onStart() {
        super.onStart()
        EventBus.getDefault().register(this)
    }

    override fun onStop() {
        super.onStop()
        EventBus.getDefault().unregister(this)
    }

    override fun T(): String = "hotCacheList"

    override fun X(obj: Any) {
        if (obj is List<*>) {
            try {
                val adapter = O0 ?: throw UninitializedPropertyAccessException(
                    "lateinit property adapter has not been initialized",
                )
                adapter.replaceItems(obj)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    override fun j0(): BaseListAdapter {
        val adapter = VideoAdapter(0)
        O0 = adapter
        return adapter
    }

    override fun n0(page: Int) {
        if (page == 1) {
            h0()
        }
        N0 = true
        S().launch { fetch(page) }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onMessageEvent(str: String) {
        if ((str == "clickTab0" || str == "clickTopTab1" || str == "keyMenuPress") &&
            !isHidden
        ) {
            m0()
        } else {
            if (str != "backPressed" || isHidden) {
                return
            }
            o0()
        }
    }

    /** Requests one page of hot videos on the IO scope. */
    private suspend fun fetch(page: Int) {
        P0.value.getHotVideos(
            page,
            Q0,
            object : NetResultCallback<BaseResponse<ListDataModel<VideoModel>>> {
                override fun onResponse(
                    response: BaseResponse<ListDataModel<VideoModel>>?,
                ) {
                    N0 = false
                    D0.launch { handleResponse(page, response) }
                }

                override fun onFailure(throwable: Throwable?) {
                    N0 = false
                    D0.launch { handleFailure(page, throwable) }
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
            val adapter = O0 ?: throw UninitializedPropertyAccessException(
                "lateinit property adapter has not been initialized",
            )
            if (adapter.items.size < 1) {
                c0()
            }
        }
        e0(false)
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
     * [Q0] marks the list complete, and an empty first page shows the empty
     * panel.</p>
     */
    private fun handleResponse(
        page: Int,
        response: BaseResponse<ListDataModel<VideoModel>>?,
    ) {
        e0(false)
        val list = response?.data?.list ?: return
        if (list.isEmpty()) {
            if (page == 1) {
                b0()
            }
            return
        }
        W()
        if (page == 1) {
            val adapter = O0 ?: throw UninitializedPropertyAccessException(
                "lateinit property adapter has not been initialized",
            )
            adapter.replaceItems(list)
            p0(true)
            Z(list)
            o0()
        } else {
            val adapter = O0 ?: throw UninitializedPropertyAccessException(
                "lateinit property adapter has not been initialized",
            )
            adapter.appendItems(list)
        }
        if (list.size < Q0) {
            p0(false)
        }
    }
}
