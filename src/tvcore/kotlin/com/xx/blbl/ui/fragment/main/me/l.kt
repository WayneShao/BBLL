package com.xx.blbl.ui.fragment.main.me

import com.xx.blbl.R
import com.xx.blbl.model.video.HistoryVideoModel
import com.xx.blbl.network.NetResultCallback
import com.xx.blbl.network.NetworkManager
import com.xx.blbl.network.response.BaseResponse
import com.xx.blbl.network.response.HistoryListResponse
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
 * The "history" tab.
 *
 * <p>Paging is cursor based: the cursor is the {@code view_at} of the last raw
 * item, reset to zero on page one. Items that carry a {@code covers} array are
 * dropped before reaching the adapter, but the raw page still drives the cache
 * write and the end-of-list check. The screen reloads on sign-in/user/tab
 * events and applies the player's {@code playUgc} progress event to the row.</p>
 */
class l : BaseListFragment<HistoryVideoModel>() {

    /** History adapter, created by [j0]. */
    @JvmField
    var O0: VideoAdapter? = null

    /** Lazily resolved network service. */
    @JvmField
    val P0: Lazy<NetworkManager> =
        lazy { KoinJavaComponent.get(NetworkManager::class.java) }

    /** Session state, resolved lazily from Koin. */
    @JvmField
    val Q0: Lazy<SessionState> =
        lazy { KoinJavaComponent.get(SessionState::class.java) }

    /** Number of history items requested per page. */
    @JvmField
    val R0: Int = 20

    /** Paging cursor: the {@code view_at} of the last raw item. */
    @JvmField
    var S0: Long = 0L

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

    override fun T(): String = "historyCacheList"

    override fun X(obj: Any) {
        if (obj is List<*>) {
            try {
                adapter().replaceItems(obj)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    override fun Y() {
        if (Q0.value.isSignedIn) {
            m0()
            return
        }
        val activity = r0
        activity?.openSignIn()
    }

    override fun j0(): BaseListAdapter {
        val adapter = VideoAdapter(1)
        O0 = adapter
        return adapter
    }

    override fun n0(page: Int) {
        if (!Q0.value.isSignedIn) {
            f0(R.mipmap.empty, getString(R.string.need_sign_in))
        } else {
            if (page == 1) {
                S0 = 0L
                h0()
            }
            N0 = true
            S().launch { fetch(page) }
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onMessageEvent(str: String) {
        if ((str == "signIn" || str == "updateUserInfo" || str == "clickTab4" ||
                str == "clickTopTab0" || str == "keyMenuPress") &&
            !isHidden
        ) {
            m0()
            return
        }
        if (!str.startsWith("playUgc")) {
            return
        }
        try {
            val parts = str.split("|")
            if (parts.size == 4) {
                adapter().updateHistoryProgress(
                    parts[1].toLong(),
                    parts[2].toLong(),
                    parts[3].toLong(),
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /** Requests one history page on the IO scope. */
    private suspend fun fetch(page: Int) {
        P0.value.getHistory(
            S0,
            R0,
            object : NetResultCallback<BaseResponse<HistoryListResponse>> {
                override fun onResponse(response: BaseResponse<HistoryListResponse>?) {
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

    /**
     * Success path.
     *
     * <p>Only items without a {@code covers} array are listed. The raw page
     * still decides when the list is complete, and the cursor advances to the
     * last raw item's {@code view_at}.</p>
     */
    private fun handleResponse(page: Int, response: BaseResponse<HistoryListResponse>?) {
        e0(false)
        val list = response?.data?.list ?: return
        val filtered = ArrayList<HistoryVideoModel>()
        for (item in list) {
            if (item.covers == null) {
                filtered.add(item)
            }
        }
        if (filtered.isEmpty()) {
            return
        }
        W()
        if (page == 1) {
            p0(true)
            adapter().replaceItems(filtered)
            Z(filtered)
            o0()
        } else {
            adapter().appendItems(filtered)
        }
        if (list.size < R0) {
            p0(false)
        }
        S0 = list.last().view_at
    }

    /** Failure path: page one shows the network error panel. */
    private fun handleFailure(page: Int) {
        if (page == 1) {
            c0()
        }
        e0(false)
    }

    private fun adapter(): VideoAdapter =
        O0 ?: throw UninitializedPropertyAccessException(
            "lateinit property adapter has not been initialized",
        )
}
