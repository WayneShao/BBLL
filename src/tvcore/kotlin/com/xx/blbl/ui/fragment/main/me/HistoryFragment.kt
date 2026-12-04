package com.xx.blbl.ui.fragment.main.me

import com.xx.blbl.R
import com.xx.blbl.model.video.HistoryVideoModel
import com.xx.blbl.network.NetResultCallback
import com.xx.blbl.network.NetworkManager
import com.xx.blbl.network.response.BaseResponse
import com.xx.blbl.network.response.HistoryListResponse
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
 * The "history" tab.
 *
 * <p>Paging is cursor based: the cursor is the {@code view_at} of the last raw
 * item, reset to zero on page one. Items that carry a {@code covers} array are
 * dropped before reaching the adapter, but the raw page still drives the cache
 * write and the end-of-list check. The screen reloads on sign-in/user/tab
 * events and applies the player's {@code playUgc} progress event to the row.</p>
 */
class HistoryFragment : BaseListFragment<HistoryVideoModel>() {

    /** History adapter, created by [j0]. */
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

    /** Number of history items requested per page. */
    @JvmField
    val pageSize: Int = 20

    /** Paging cursor: the {@code view_at} of the last raw item. */
    @JvmField
    var lastViewAt: Long = 0L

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

    override fun cacheKey(): String = "historyCacheList"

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
        val adapter = VideoAdapter(1)
        adapter.setOnItemLongClick { view, pos ->
            val item = adapter.getItem(pos) as? HistoryVideoModel ?: return@setOnItemLongClick false
            showHistoryActions(view.context, item)
            true
        }
        videoAdapter = adapter
        return adapter
    }

    private fun showHistoryActions(context: android.content.Context, item: HistoryVideoModel) {
        val kidKey = com.xx.blbl.playback.HistoryDeleteKey.format(item)
        val options = ArrayList<String>()
        val actions = ArrayList<Runnable>()
        if (kidKey != null) {
            options.add(context.getString(R.string.card_action_delete_history))
            actions.add(Runnable { deleteHistoryRow(context, item, kidKey) })
        }
        val oid = item.history?.oid ?: 0L
        val bvid = item.history?.bvid
        if (oid > 0L || !bvid.isNullOrBlank()) {
            options.add(context.getString(R.string.card_action_add_watch_later))
            actions.add(Runnable { VideoAdapter.addToWatchLater(context, oid, bvid) })
        }
        options.add(context.getString(R.string.card_action_clear_history))
        actions.add(Runnable { confirmClearHistory(context) })

        val dialog = androidx.appcompat.app.AlertDialog.Builder(context)
            .setTitle(R.string.card_action_title)
            .setItems(options.toTypedArray()) { d, which ->
                d.dismiss()
                if (which in actions.indices) {
                    actions[which].run()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .create()
        com.xx.blbl.platform.Presentation.show(dialog)
    }

    private fun deleteHistoryRow(context: android.content.Context, item: HistoryVideoModel, kidKey: String) {
        if (!session.value.isSignedIn) {
            com.xx.blbl.ui.view.InAppToast.show(context, context.getString(R.string.action_need_sign_in), 0)
            return
        }
        networkManager.value.deleteHistoryItem(
            kidKey,
            object : NetResultCallback<com.xx.blbl.network.response.BaseBaseResponse> {
                override fun onResponse(response: com.xx.blbl.network.response.BaseBaseResponse?) {
                    mainScope.launch {
                        if (response != null && response.code == 0) {
                            val remaining = ArrayList<HistoryVideoModel>()
                            for (obj in adapter().items) {
                                val row = obj as? HistoryVideoModel ?: continue
                                val rowKey = com.xx.blbl.playback.HistoryDeleteKey.format(row)
                                if (rowKey != kidKey) remaining.add(row)
                            }
                            adapter().replaceItems(remaining)
                            saveCache(remaining)
                            if (remaining.isEmpty()) showEmpty()
                            com.xx.blbl.ui.view.InAppToast.show(context, context.getString(R.string.history_deleted), 0)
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

    private fun confirmClearHistory(context: android.content.Context) {
        val confirm = androidx.appcompat.app.AlertDialog.Builder(context)
            .setTitle(R.string.confirm_clear_history_title)
            .setMessage(R.string.confirm_clear_history_msg)
            .setPositiveButton(R.string.confirm_clear_action) { d, _ ->
                d.dismiss()
                networkManager.value.clearHistory(
                    object : NetResultCallback<com.xx.blbl.network.response.BaseBaseResponse> {
                        override fun onResponse(response: com.xx.blbl.network.response.BaseBaseResponse?) {
                            mainScope.launch {
                                if (response != null && response.code == 0) {
                                    lastViewAt = 0L
                                    setHasMorePages(false)
                                    val empty = ArrayList<HistoryVideoModel>()
                                    adapter().replaceItems(empty)
                                    saveCache(empty)
                                    showEmpty()
                                    com.xx.blbl.ui.view.InAppToast.show(context, context.getString(R.string.history_cleared), 0)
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
            if (page == 1) {
                lastViewAt = 0L
                restoreCacheOnce()
            }
            isLoadingMore = true
            getIoScope().launch { fetch(page) }
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onMessageEvent(str: String) {
        if ((str == "signIn" || str == "updateUserInfo" || str == "clickTab4" ||
                str == "clickTopTab0" || str == "keyMenuPress") &&
            !isHidden
        ) {
            reloadFirstPage()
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
        networkManager.value.getHistory(
            lastViewAt,
            pageSize,
            object : NetResultCallback<BaseResponse<HistoryListResponse>> {
                override fun onResponse(response: BaseResponse<HistoryListResponse>?) {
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

    /**
     * Success path.
     *
     * <p>Only items without a {@code covers} array are listed. The raw page
     * still decides when the list is complete, and the cursor advances to the
     * last raw item's {@code view_at}.</p>
     */
    private fun handleResponse(page: Int, response: BaseResponse<HistoryListResponse>?) {
        setLoading(false)
        val list = response?.data?.list ?: return
        val filtered = ArrayList<HistoryVideoModel>()
        for (item in list) {
            if (item.covers == null) {
                filtered.add(item)
            }
        }
        if (filtered.isEmpty()) {
            if (page == 1) {
                lastViewAt = 0L
                setHasMorePages(false)
                adapter().replaceItems(filtered)
                saveCache(filtered)
                showEmpty()
            } else {
                setHasMorePages(false)
            }
            return
        }
        showContent()
        if (page == 1) {
            setHasMorePages(true)
            adapter().replaceItems(filtered)
            saveCache(filtered)
            scrollToTop()
        } else {
            adapter().appendItems(filtered)
        }
        if (list.size < pageSize) {
            setHasMorePages(false)
        }
        lastViewAt = list.last().view_at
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
