package com.xx.blbl.ui.fragment.main.me

import android.os.Bundle
import com.xx.blbl.R
import com.xx.blbl.model.series.SeriesModel
import com.xx.blbl.network.NetResultCallback
import com.xx.blbl.network.NetworkManager
import com.xx.blbl.network.response.BaseResponse
import com.xx.blbl.network.response.MyFollowingResponseWrapper
import com.xx.blbl.ui.BaseListAdapter
import com.xx.blbl.ui.fragment.b as BaseListFragment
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
class v : BaseListFragment<SeriesModel>() {

    /** Following adapter, created by [j0]. */
    @JvmField
    var O0: SeriesAdapter? = null

    /** Lazily resolved network service. */
    @JvmField
    val P0: Lazy<NetworkManager> =
        lazy { KoinJavaComponent.get(NetworkManager::class.java) }

    /** Session state, resolved lazily from Koin. */
    @JvmField
    val Q0: Lazy<SessionState> =
        lazy { KoinJavaComponent.get(SessionState::class.java) }

    /** Number of items requested per page. */
    @JvmField
    val R0: Int = 20

    /** Following type: 1 series, 2 animation (from the fragment arguments). */
    @JvmField
    var S0: Int = 1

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

    override fun T(): String =
        if (S0 == 2) "followingSeriesCacheList" else "followingAnimationCacheList"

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
        val adapter = SeriesAdapter(0)
        O0 = adapter
        return adapter
    }

    override fun k0(): Int = 6

    override fun n0(page: Int) {
        if (!Q0.value.isSignedIn) {
            f0(R.mipmap.empty, getString(R.string.need_sign_in))
        } else {
            N0 = true
            if (page == 1) {
                h0()
            }
            S().launch { fetch(page) }
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onMessageEvent(str: String) {
        if (str == "clickTab4" || str == "updateUserInfo" || str == "signIn") {
            m0()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let { S0 = it.getInt("type") }
    }

    /** Requests one following page on the IO scope. */
    private suspend fun fetch(page: Int) {
        P0.value.getMyFollowingSeries(
            S0,
            page,
            R0,
            Q0.value.userMid,
            object : NetResultCallback<BaseResponse<MyFollowingResponseWrapper>> {
                override fun onResponse(
                    response: BaseResponse<MyFollowingResponseWrapper>?,
                ) {
                    N0 = false
                    D0.launch { handleResponse(page, response) }
                }

                override fun onFailure(throwable: Throwable?) {
                    D0.launch { handleFailure(page) }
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
        response: BaseResponse<MyFollowingResponseWrapper>?,
    ) {
        e0(false)
        val list = response?.data?.list ?: return
        if (list.isEmpty()) {
            b0()
            p0(false)
            return
        }
        W()
        if (page == 1) {
            adapter().replaceItems(list)
            p0(true)
            @Suppress("UNCHECKED_CAST")
            Z(list as Serializable)
            o0()
        } else {
            adapter().appendItems(list)
        }
        if (list.size < R0) {
            p0(false)
        }
    }

    /** Failure path: page one shows the network error panel. */
    private fun handleFailure(page: Int) {
        if (page == 1) {
            c0()
        }
        e0(false)
        N0 = false
    }

    private fun adapter(): SeriesAdapter =
        O0 ?: throw UninitializedPropertyAccessException(
            "lateinit property adapter has not been initialized",
        )
}
