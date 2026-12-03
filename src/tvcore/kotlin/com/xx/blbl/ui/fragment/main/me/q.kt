package com.xx.blbl.ui.fragment.main.me

import com.xx.blbl.R
import com.xx.blbl.model.video.VideoModel
import com.xx.blbl.network.NetResultCallback
import com.xx.blbl.network.NetworkManager
import com.xx.blbl.network.response.BaseResponse
import com.xx.blbl.network.response.LaterWatchWrapper
import com.xx.blbl.ui.BaseListAdapter
import com.xx.blbl.ui.fragment.b as BaseListFragment
import com.xx.blbl.session.SessionState
import com.xx.blbl.ui.adapter.video.VideoCardAdapter as VideoAdapter
import java.io.Serializable
import kotlinx.coroutines.launch
import org.greenrobot.eventbus.EventBus
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode
import org.koin.java.KoinJavaComponent

/**
 * The "watch later" tab.
 *
 * <p>The shipped screen loads the whole watch-later list in one request: the
 * adapter is replaced and cached, the list scrolls back to the top, and an
 * empty or missing payload shows the empty panel. The screen reloads on
 * sign-in/user/tab events and scrolls to the top on the page-level
 * "backPressed" action while it is the visible page.</p>
 */
class q : BaseListFragment<VideoModel>() {

    /** Watch-later adapter, created by [j0]. */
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

    override fun T(): String = "watchLaterCacheList"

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
        val adapter = VideoAdapter(0)
        O0 = adapter
        return adapter
    }

    override fun n0(page: Int) {
        if (!Q0.value.isSignedIn) {
            f0(R.mipmap.empty, getString(R.string.need_sign_in))
        } else {
            N0 = true
            p0(false)
            h0()
            S().launch { fetch(page) }
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onMessageEvent(str: String) {
        if ((str == "signIn" || str == "updateUserInfo" || str == "clickTab4" ||
                str == "clickTopTab4") &&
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

    /** Requests the watch-later list on the IO scope. */
    private suspend fun fetch(page: Int) {
        P0.value.getLaterWatch(
            object : NetResultCallback<BaseResponse<LaterWatchWrapper>> {
                override fun onResponse(response: BaseResponse<LaterWatchWrapper>?) {
                    N0 = false
                    D0.launch { handleResponse(response) }
                }

                override fun onFailure(throwable: Throwable?) {
                    D0.launch { handleFailure(page) }
                    N0 = false
                }
            },
        )
    }

    /** Success path: replaces the adapter, caches the list and scrolls to the top. */
    private fun handleResponse(response: BaseResponse<LaterWatchWrapper>?) {
        e0(false)
        val list = response?.data?.list
        if (list == null || list.isEmpty()) {
            b0()
            return
        }
        W()
        adapter().replaceItems(list)
        @Suppress("UNCHECKED_CAST")
        Z(list as Serializable)
        o0()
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
