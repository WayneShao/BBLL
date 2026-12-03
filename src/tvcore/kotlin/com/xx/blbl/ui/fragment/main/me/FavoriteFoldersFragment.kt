package com.xx.blbl.ui.fragment.main.me

import android.text.TextUtils
import android.view.View
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.xx.blbl.AppController
import com.xx.blbl.R
import com.xx.blbl.model.favorite.FavoriteFolderModel
import com.xx.blbl.network.NetResultCallback
import com.xx.blbl.network.NetworkManager
import com.xx.blbl.network.response.BaseResponse
import com.xx.blbl.network.response.FavoriteFoldersWrapper
import com.xx.blbl.ui.BaseFragment
import com.xx.blbl.session.SessionState
import com.xx.blbl.ui.adapter.video.LaneGridAdapter as FolderAdapter
import java.io.Serializable
import kotlinx.coroutines.launch
import org.greenrobot.eventbus.EventBus
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode
import org.koin.java.KoinJavaComponent

/**
 * The "collection" tab: the account's favorite folders as a four-column grid.
 *
 * <p>The shipped screen is not a paging list. It asks for the folder list once,
 * overlays each folder with the cover the detail page saved under
 * {@code fav<id>}, replaces the adapter contents and caches the raw list. The
 * screen reloads on sign-in/user/tab events while it is the visible page.</p>
 */
class FavoriteFoldersFragment : BaseFragment() {

    /** Folder grid. */
    @JvmField
    var recyclerView: RecyclerView? = null

    /** Folder adapter, created by [i0]. */
    @JvmField
    var folderAdapter: FolderAdapter? = null

    /** Lazily resolved network service. */
    @JvmField
    val networkManager: Lazy<NetworkManager> =
        lazy { KoinJavaComponent.get(NetworkManager::class.java) }

    /** Session state, resolved lazily from Koin. */
    @JvmField
    val session: Lazy<SessionState> =
        lazy { KoinJavaComponent.get(SessionState::class.java) }

    override fun onStart() {
        super.onStart()
        EventBus.getDefault().register(this)
    }

    override fun onStop() {
        super.onStop()
        EventBus.getDefault().unregister(this)
    }

    override fun cacheKey(): String = "collectionCacheList"

    override fun contentLayoutRes(): Int = R.layout.fragment_base_list

    override fun onCacheRestored(obj: Any) {
        if (obj is List<*>) {
            try {
                val adapter = folderAdapter
                if (adapter != null) {
                    adapter.items.clear()
                    @Suppress("UNCHECKED_CAST")
                    adapter.items.addAll(obj as List<FavoriteFolderModel>)
                    adapter.notifyDataSetChanged()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    override fun onRetryLoad() {
        loadFolders()
    }

    override fun bindContentView(view: View) {
        val recyclerView = view.findViewById<RecyclerView>(R.id.recyclerView)
        this.recyclerView = recyclerView
        recyclerView?.layoutManager = GridLayoutManager(view.context, 4)
        val adapter = FolderAdapter(1)
        folderAdapter = adapter
        recyclerView?.adapter = adapter
        loadFolders()
    }

    /** Loads the folder list, or shows the sign-in panel when signed out. */
    fun loadFolders() {
        if (session.value.isSignedIn) {
            setLoading(true)
            restoreCacheOnce()
            getIoScope().launch { fetch() }
        } else {
            showErrorPanel(R.mipmap.empty, getString(R.string.need_sign_in))
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onMessageEvent(str: String) {
        if ((str == "signIn" || str == "updateUserInfo" || str == "clickTab4" ||
                str == "clickTopTab0" || str == "keyMenuPress") &&
            !isHidden
        ) {
            loadFolders()
        }
    }

    /** Requests the folder list on the IO scope. */
    private suspend fun fetch() {
        networkManager.value.getFavoriteFolders(
            session.value.userMid,
            object : NetResultCallback<BaseResponse<FavoriteFoldersWrapper>> {
                override fun onResponse(
                    response: BaseResponse<FavoriteFoldersWrapper>?,
                ) {
                    mainScope.launch { handleResponse(response) }
                }

                override fun onFailure(throwable: Throwable?) {
                    mainScope.launch { handleFailure() }
                }
            },
        )
    }

    /**
     * Success path: overlays the saved covers, replaces the grid contents and
     * caches the raw folder list.
     */
    private fun handleResponse(response: BaseResponse<FavoriteFoldersWrapper>?) {
        setLoading(false)
        val list = response?.data?.list ?: return
        for (folder in list) {
            val key = "fav" + folder.id
            val stored = AppController.accessor.get()
                .getSharedPreferences("BLBL", 0)
                .getString(key, "")
                ?: ""
            if (!TextUtils.isEmpty(stored)) {
                folder.imageUrl = stored
            }
        }
        val adapter = folderAdapter
        if (adapter != null) {
            adapter.items.clear()
            adapter.items.addAll(list)
            adapter.notifyDataSetChanged()
        }
        @Suppress("UNCHECKED_CAST")
        saveCache(list as Serializable)
    }

    /** Failure path: stops the spinner and shows the network error panel. */
    private fun handleFailure() {
        setLoading(false)
        showNetworkError()
    }
}
