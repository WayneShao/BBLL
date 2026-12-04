package com.xx.blbl.ui.fragment.main.me

import com.xx.blbl.R
import com.xx.blbl.model.video.VideoModel
import com.xx.blbl.network.NetResultCallback
import com.xx.blbl.network.NetworkManager
import com.xx.blbl.network.response.BaseResponse
import com.xx.blbl.network.response.LaterWatchWrapper
import com.xx.blbl.ui.BaseListAdapter
import com.xx.blbl.ui.fragment.BaseListFragment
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
class WatchLaterFragment : BaseListFragment<VideoModel>() {

    /** Watch-later adapter, created by [j0]. */
    @JvmField
    var videoAdapter: VideoAdapter? = null

    /** Lazily resolved network service. */
    @JvmField
    val networkManager: Lazy<NetworkManager> =
        lazy { KoinJavaComponent.get(NetworkManager::class.java) }

    /** Session state, resolved lazily from Koin. */
    @JvmField
    val session: Lazy<SessionState> =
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

    override fun cacheKey(): String = "watchLaterCacheList"

    override fun onCacheRestored(obj: Any) {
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

    override fun createAdapter(): BaseListAdapter {
        val adapter = VideoAdapter(0)
        adapter.setOnItemLongClick { view, pos ->
            val item = adapter.getItem(pos) as? VideoModel ?: return@setOnItemLongClick false
            showWatchLaterActions(view.context, item)
            true
        }
        videoAdapter = adapter
        return adapter
    }

    private fun showWatchLaterActions(context: android.content.Context, item: VideoModel) {
        val labels = arrayOf(
            context.getString(R.string.card_action_remove_watch_later),
            context.getString(R.string.card_action_clear_watch_later),
        )
        val dialog = androidx.appcompat.app.AlertDialog.Builder(context)
            .setTitle(R.string.card_action_title)
            .setItems(labels) { d, which ->
                d.dismiss()
                if (which == 0) {
                    removeWatchLaterItem(context, item)
                } else if (which == 1) {
                    confirmClearWatchLater(context)
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .create()
        com.xx.blbl.platform.Presentation.show(dialog)
    }

    private fun removeWatchLaterItem(context: android.content.Context, item: VideoModel) {
        if (!session.value.isSignedIn) {
            com.xx.blbl.ui.view.InAppToast.show(context, context.getString(R.string.action_need_sign_in), 0)
            return
        }
        networkManager.value.deleteLaterWatch(
            item.aid,
            object : NetResultCallback<com.xx.blbl.network.response.BaseBaseResponse> {
                override fun onResponse(response: com.xx.blbl.network.response.BaseBaseResponse?) {
                    mainScope.launch {
                        if (response != null && response.code == 0) {
                            val current = ArrayList<VideoModel>()
                            for (obj in adapter().items) {
                                val vm = obj as? VideoModel ?: continue
                                if (vm.aid != item.aid) current.add(vm)
                            }
                            adapter().replaceItems(current)
                            @Suppress("UNCHECKED_CAST")
                            saveCache(current as Serializable)
                            if (current.isEmpty()) showEmpty()
                            com.xx.blbl.ui.view.InAppToast.show(context, context.getString(R.string.watch_later_removed), 0)
                        } else {
                            com.xx.blbl.ui.view.InAppToast.show(context, context.getString(R.string.action_failed_retry), 0)
                        }
                    }
                }

                override fun onFailure(throwable: Throwable?) {
                    mainScope.launch {
                        com.xx.blbl.ui.view.InAppToast.show(context, context.getString(R.string.action_failed_retry), 0)
                    }
                }
            },
        )
    }

    private fun confirmClearWatchLater(context: android.content.Context) {
        val confirm = androidx.appcompat.app.AlertDialog.Builder(context)
            .setTitle(R.string.confirm_clear_watch_later_title)
            .setMessage(R.string.confirm_clear_watch_later_msg)
            .setPositiveButton(R.string.confirm_clear_action) { d, _ ->
                d.dismiss()
                networkManager.value.clearLaterWatch(
                    object : NetResultCallback<com.xx.blbl.network.response.BaseBaseResponse> {
                        override fun onResponse(response: com.xx.blbl.network.response.BaseBaseResponse?) {
                            mainScope.launch {
                                if (response != null && response.code == 0) {
                                    val empty = ArrayList<VideoModel>()
                                    adapter().replaceItems(empty)
                                    saveCache(empty as Serializable)
                                    showEmpty()
                                    com.xx.blbl.ui.view.InAppToast.show(context, context.getString(R.string.watch_later_cleared), 0)
                                } else {
                                    com.xx.blbl.ui.view.InAppToast.show(context, context.getString(R.string.action_failed_retry), 0)
                                }
                            }
                        }

                        override fun onFailure(throwable: Throwable?) {
                            mainScope.launch {
                                com.xx.blbl.ui.view.InAppToast.show(context, context.getString(R.string.action_failed_retry), 0)
                            }
                        }
                    },
                )
            }
            .setNegativeButton(android.R.string.cancel, null)
            .create()
        com.xx.blbl.platform.Presentation.show(confirm)
    }

    override fun loadPage(page: Int) {
        if (!session.value.isSignedIn) {
            showErrorPanel(R.mipmap.empty, getString(R.string.need_sign_in))
        } else {
            isLoadingMore = true
            setHasMorePages(false)
            restoreCacheOnce()
            getIoScope().launch { fetch(page) }
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onMessageEvent(str: String) {
        if ((str == "signIn" || str == "updateUserInfo" || str == "clickTab4" ||
                str == "clickTopTab4") &&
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

    /** Requests the watch-later list on the IO scope. */
    private suspend fun fetch(page: Int) {
        networkManager.value.getLaterWatch(
            object : NetResultCallback<BaseResponse<LaterWatchWrapper>> {
                override fun onResponse(response: BaseResponse<LaterWatchWrapper>?) {
                    isLoadingMore = false
                    mainScope.launch { handleResponse(response) }
                }

                override fun onFailure(throwable: Throwable?) {
                    mainScope.launch { handleFailure(page) }
                    isLoadingMore = false
                }
            },
        )
    }

    /** Success path: replaces the adapter, caches the list and scrolls to the top. */
    private fun handleResponse(response: BaseResponse<LaterWatchWrapper>?) {
        setLoading(false)
        val list = response?.data?.list
        if (list == null || list.isEmpty()) {
            val empty = ArrayList<VideoModel>()
            adapter().replaceItems(empty)
            saveCache(empty as Serializable)
            showEmpty()
            return
        }
        showContent()
        adapter().replaceItems(list)
        @Suppress("UNCHECKED_CAST")
        saveCache(list as Serializable)
        scrollToTop()
    }

    /** Failure path: page one shows the network error panel. */
    private fun handleFailure(page: Int) {
        if (page == 1) {
            showNetworkError()
        }
        setLoading(false)
    }

    private fun adapter(): VideoAdapter =
        videoAdapter ?: throw UninitializedPropertyAccessException(
            "lateinit property adapter has not been initialized",
        )
}
