package com.xx.blbl.ui.fragment.main.me

import android.os.Bundle
import android.text.TextUtils
import android.view.View
import com.xx.blbl.AppController
import com.xx.blbl.R
import com.xx.blbl.model.video.HistoryVideoModel
import com.xx.blbl.network.NetResultCallback
import com.xx.blbl.network.NetworkManager
import com.xx.blbl.network.response.BaseResponse
import com.xx.blbl.network.response.FavoriteFolderDetailWrapper
import com.xx.blbl.ui.MainActivity
import com.xx.blbl.ui.BaseListAdapter
import com.xx.blbl.ui.fragment.BaseListFragment
import com.xx.blbl.session.SessionState
import com.xx.blbl.ui.adapter.favorite.FavoriteFolderDetailAdapter as FolderDetailAdapter
import org.greenrobot.eventbus.EventBus
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode
import org.koin.java.KoinJavaComponent

/**
 * One favorite folder's media list.
 *
 * <p>The fragment receives the folder id and title as arguments. Page one
 * replaces the adapter, moves focus onto the list and stores the first
 * non-empty cover under {@code fav<id>} so the folder grid can show it; later
 * pages append. A short raw page marks the list complete and a missing or empty
 * page shows the empty panel.</p>
 */
class FavoriteFolderDetailFragment : BaseListFragment<HistoryVideoModel>() {

    /** Folder detail adapter, created by [j0]. */
    @JvmField
    var folderAdapter: FolderDetailAdapter? = null

    /** Lazily resolved network service. */
    @JvmField
    val networkManager: Lazy<NetworkManager> =
        lazy { KoinJavaComponent.get(NetworkManager::class.java) }

    /** Session state, resolved lazily from Koin. */
    @JvmField
    val session: Lazy<SessionState> =
        lazy { KoinJavaComponent.get(SessionState::class.java) }

    /** Number of media requested per page. */
    @JvmField
    val pageSize: Int = 20

    /** Folder id from the arguments. */
    @JvmField
    var mediaId: Long = 0L

    /** Folder title from the arguments. */
    @JvmField
    var folderTitle: String = ""

    override fun onStart() {
        super.onStart()
        EventBus.getDefault().register(this)
    }

    override fun onStop() {
        super.onStop()
        EventBus.getDefault().unregister(this)
    }

    override fun onRetryLoad() {
        if (session.value.isSignedIn) {
            reloadFirstPage()
            return
        }
        val activity: MainActivity? = hostActivity
        activity?.openSignIn()
    }

    override fun showTopBar(): Boolean = true

    override fun bindContentView(view: View) {
        super.bindContentView(view)
        setTitle(folderTitle)
    }

    override fun createAdapter(): BaseListAdapter {
        val adapter = FolderDetailAdapter()
        folderAdapter = adapter
        return adapter
    }

    override fun loadPage(page: Int) {
        if (!session.value.isSignedIn) {
            showErrorPanel(R.mipmap.empty, getString(R.string.need_sign_in))
        } else {
            isLoadingMore = true
            networkManager.value.getFavoriteFolderDetail(
                mediaId,
                page,
                pageSize,
                object : NetResultCallback<BaseResponse<FavoriteFolderDetailWrapper>> {
                    override fun onResponse(
                        response: BaseResponse<FavoriteFolderDetailWrapper>?,
                    ) {
                        handleResponse(page, response)
                    }

                    override fun onFailure(throwable: Throwable?) {
                        handleFailure(page)
                    }
                },
            )
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onMessageEvent(str: String) {
        if ((str == "signIn" || str == "updateUserInfo" || str == "clickTab4") &&
            !isHidden
        ) {
            reloadFirstPage()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bundle = arguments ?: return
        mediaId = bundle.getLong("id")
        folderTitle = bundle.getString("title").toString()
    }

    /**
     * Success path.
     *
     * <p>Page one stores the first cover it finds, because the folder grid has
     * no cover of its own and reads this preference back by folder id.</p>
     */
    private fun handleResponse(
        page: Int,
        response: BaseResponse<FavoriteFolderDetailWrapper>?,
    ) {
        setLoading(false)
        isLoadingMore = false
        val medias = response?.data?.medias
        if (medias == null || medias.isEmpty()) {
            showEmpty()
            return
        }
        showContent()
        if (page == 1) {
            setHasMorePages(true)
            adapter().replaceItems(medias)
            recyclerView?.requestFocus()
            var cover = ""
            for (media in medias) {
                if (!TextUtils.isEmpty(media.cover)) {
                    cover = media.cover
                    break
                }
            }
            AppController.accessor.get()
                .getSharedPreferences("BLBL", 0)
                .edit()
                .putString("fav$mediaId", cover)
                .apply()
        } else {
            adapter().appendItems(medias)
        }
        if (medias.size < pageSize) {
            setHasMorePages(false)
        }
    }

    /** Failure path: page one shows the network error panel. */
    private fun handleFailure(page: Int) {
        if (page == 1) {
            showNetworkError()
        }
        setLoading(false)
        isLoadingMore = false
    }

    private fun adapter(): FolderDetailAdapter =
        folderAdapter ?: throw UninitializedPropertyAccessException(
            "lateinit property adapter has not been initialized",
        )
}
