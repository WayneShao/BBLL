package com.xx.blbl.ui.fragment.main.category

import android.os.Bundle
import android.view.View
import com.xx.blbl.model.CategoryModel
import com.xx.blbl.model.video.VideoModel
import com.xx.blbl.network.NetResultCallback
import com.xx.blbl.network.NetworkManager
import com.xx.blbl.network.response.BaseResponse
import com.xx.blbl.network.response.ListDataModel
import com.xx.blbl.ui.BaseListAdapter
import com.xx.blbl.ui.fragment.BaseListFragment
import com.xx.blbl.ui.adapter.video.VideoCardAdapter as VideoAdapter
import kotlinx.coroutines.launch
import org.greenrobot.eventbus.EventBus
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode
import org.koin.java.KoinJavaComponent

/**
 * One page of the category (ranking) pager.
 *
 * <p>The root category tab builds one instance per [CategoryModel] and passes
 * it as the {@code model} argument; the fragment asks the ranking endpoint for
 * that category id. The shipped page never pages: [i0] turns the load-more row
 * off after the base list view is bound, so [n0] only ever runs for page one,
 * and the request itself carries the category id rather than a page number.</p>
 *
 * <p>The response replaces the adapter and scrolls to the top; the error panel
 * is shown only for page one and only when the request failed. The screen cache
 * key is per category ([T]) and the cached list is handed back through [X], as
 * in the shipped page. Registration follows the shared list pages: EventBus in
 * [onStart]/[onStop], and the adapter is released in [onDestroyView].</p>
 */
class CategoryVideoListFragment : BaseListFragment<VideoModel>() {

    /** Video adapter, created by [j0] and cleared with the view. */
    @JvmField
    var videoAdapter: VideoAdapter? = null

    /** Lazily resolved network service. */
    @JvmField
    val networkManager: Lazy<NetworkManager> =
        lazy { KoinJavaComponent.get(NetworkManager::class.java) }

    /** Category argument, read in [onCreate]; null outside a pager page. */
    @JvmField
    var category: CategoryModel? = null

    override fun onStart() {
        super.onStart()
        EventBus.getDefault().register(this)
    }

    override fun onStop() {
        super.onStop()
        EventBus.getDefault().unregister(this)
    }

    /** Per-category disk-cache key. */
    override fun cacheKey(): String {
        val category = category ?: return super.cacheKey()
        return "categoryCacheList" + category.id
    }

    /** Replaces the adapter with the cached page read back by the base. */
    override fun onCacheRestored(obj: Any) {
        if (obj is List<*>) {
            try {
                videoAdapter?.replaceItems(obj)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    override fun bindContentView(view: View) {
        super.bindContentView(view)
        // The ranking endpoint has no page parameter; the shipped page hides
        // the load-more row instead of paging.
        setHasMorePages(false)
    }

    override fun createAdapter(): BaseListAdapter {
        val adapter = VideoAdapter(0)
        videoAdapter = adapter
        return adapter
    }

    override fun loadPage(page: Int) {
        val category = category ?: return
        isLoadingMore = true
        setLoading(true)
        getIoScope().launch { fetch(category, page) }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onMessageEvent(str: String) {
        if (str == "clickTab1" && !isHidden) {
            reloadFirstPage()
        } else if (str == "backPressed" && !isHidden) {
            scrollToTop()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            category = it.getSerializable("model") as CategoryModel
        }
    }

    override fun onDestroyView() {
        videoAdapter = null
        super.onDestroyView()
    }

    /** Requests the ranking list for [category] on the IO scope. */
    private suspend fun fetch(category: CategoryModel, page: Int) {
        networkManager.value.getRanking(
            category.id,
            object : NetResultCallback<BaseResponse<ListDataModel<VideoModel>>> {
                override fun onResponse(
                    response: BaseResponse<ListDataModel<VideoModel>>?,
                ) {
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

    /** Failure path: page one shows the network error panel. */
    private fun handleFailure(page: Int) {
        if (page == 1) {
            showNetworkError()
        }
        setLoading(false)
    }

    /**
     * Success path: a non-empty page replaces the adapter and scrolls to the
     * top. The spinner is cleared for every response, including an empty one.
     */
    private fun handleResponse(
        response: BaseResponse<ListDataModel<VideoModel>>?,
    ) {
        val list = response?.data?.list
        if (list != null && list.isNotEmpty()) {
            showContent()
            videoAdapter?.replaceItems(list)
            scrollToTop()
        }
        setLoading(false)
    }
}
