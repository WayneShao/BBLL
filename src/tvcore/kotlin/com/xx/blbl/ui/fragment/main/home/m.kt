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
import com.xx.blbl.ui.fragment.b as BaseListFragment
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
class m : BaseListFragment<VideoModel>() {

    /** Video adapter, created lazily by [j0]. */
    @JvmField
    var O0: VideoAdapter? = null

    /** Lazily resolved network service. */
    @JvmField
    val P0: Lazy<NetworkManager> =
        lazy { KoinJavaComponent.get(NetworkManager::class.java) }

    /** Session/playback state, resolved from Koin when the page is built. */
    @JvmField
    val Q0: SessionState = KoinJavaComponent.get(SessionState::class.java)

    /** Number of items requested per page. */
    @JvmField
    val R0: Int = 24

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

    override fun T(): String = "recommendCacheList"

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

    override fun i0(view: View) {
        super.i0(view)
        p0(Q0.isSignedIn)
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
        if ((str == "signIn" || str == "updateUserInfo" || str == "clickTab0" ||
                str == "clickTopTab0" || str == "keyMenuPress") && !isHidden) {
            p0(Q0.isSignedIn)
            m0()
        } else {
            if (str != "backPressed" || isHidden) {
                return
            }
            o0()
        }
    }

    /** Requests one page of recommendations on the IO scope. */
    private suspend fun fetch(page: Int) {
        P0.value.getRecommendVideos(
            page,
            R0,
            object : NetResultCallback<BaseResponse<RecommendListDataModel<VideoModel>>> {
                override fun onResponse(
                    response: BaseResponse<RecommendListDataModel<VideoModel>>?,
                ) {
                    N0 = false
                    D0.launch { handleResponse(page, response) }
                }

                override fun onFailure(throwable: Throwable?) {
                    D0.launch { handleFailure(page) }
                    N0 = false
                }
            },
        )
    }

    /** Failure path: page one with an empty adapter shows the network error. */
    private fun handleFailure(page: Int) {
        if (page == 1) {
            val adapter = O0 ?: throw UninitializedPropertyAccessException(
                "lateinit property adapter has not been initialized",
            )
            if (adapter.items.size < 1) {
                c0()
            }
        }
        e0(false)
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
        e0(false)
        val item = response?.data?.item ?: return
        val filtered = ArrayList<VideoModel>()
        for (video in item) {
            if (!TextUtils.isEmpty(video.title) && !TextUtils.isEmpty(video.bvid)) {
                filtered.add(video)
            }
        }
        if (filtered.isNotEmpty()) {
            W()
            if (page == 1) {
                val adapter = O0 ?: throw UninitializedPropertyAccessException(
                    "lateinit property adapter has not been initialized",
                )
                adapter.replaceItems(filtered)
                p0(true)
                Z(item)
                o0()
            } else {
                val adapter = O0 ?: throw UninitializedPropertyAccessException(
                    "lateinit property adapter has not been initialized",
                )
                adapter.appendItems(filtered)
            }
            if (item.size < R0) {
                p0(false)
            }
        } else if (page == 1) {
            b0()
        }
    }
}
