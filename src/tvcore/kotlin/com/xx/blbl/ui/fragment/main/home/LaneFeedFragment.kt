package com.xx.blbl.ui.fragment.main.home

import android.os.Bundle
import androidx.recyclerview.widget.LinearLayoutManager
import com.xx.blbl.model.lane.LaneInfoModel
import com.xx.blbl.model.series.timeline.SeriesTimeLineModel
import com.xx.blbl.model.series.timeline.TimeLineADayModel
import com.xx.blbl.network.NetResultCallback
import com.xx.blbl.network.NetworkManager
import com.xx.blbl.network.response.BaseResponse
import com.xx.blbl.network.response.GetLaneWrapper
import com.xx.blbl.network.response.GetTimeLineWrapper
import com.xx.blbl.ui.BaseListAdapter
import com.xx.blbl.ui.fragment.BaseListFragment
import com.xx.blbl.ui.adapter.video.CategoryLaneAdapter as LaneAdapter
import kotlinx.coroutines.launch
import org.greenrobot.eventbus.EventBus
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode
import org.koin.java.KoinJavaComponent

/**
 * Home tab that lists one category feed (anime or domestic anime).
 *
 * <p>The fragment is created twice by the pager: position 2 passes
 * {@code type=1} (anime) and position 3 passes {@code type=2} (domestic
 * anime). Both instances run the same lane request with the type as the lane
 * id, and page one of the anime lane additionally loads the weekly series
 * timeline, which is inserted as the second row of the list.</p>
 *
 * <p>Paging mirrors the shipped fragment: page one replaces the adapter and
 * writes the filtered page to the screen cache, later pages append, and a short
 * raw page marks the list complete. The cursor is the response
 * {@code next_cursor}, not the page number.</p>
 */
class LaneFeedFragment : BaseListFragment<LaneInfoModel>() {

    /** Lane adapter, created by [j0]. */
    @JvmField
    var laneAdapter: LaneAdapter? = null

    /** Lazily resolved network service. */
    @JvmField
    val networkManager: Lazy<NetworkManager> =
        lazy { KoinJavaComponent.get(NetworkManager::class.java) }

    /** Number of lane modules requested per page. */
    @JvmField
    val pageSize: Int = 20

    /** Paging cursor returned by the previous response. */
    @JvmField
    var nextCursor: Long = 0L

    /** Lane id: 1 anime, 2 domestic anime (from the fragment arguments). */
    @JvmField
    var feedType: Int = 1

    override fun onStart() {
        super.onStart()
        EventBus.getDefault().register(this)
    }

    override fun onStop() {
        super.onStop()
        EventBus.getDefault().unregister(this)
    }

    override fun cacheKey(): String = "laneCacheList$feedType"

    override fun onCacheRestored(obj: Any) {
        if (obj is List<*>) {
            try {
                adapter().replaceItems(obj)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    override fun createAdapter(): BaseListAdapter {
        val adapter = LaneAdapter()
        laneAdapter = adapter
        return adapter
    }

    override fun createLayoutManager(): LinearLayoutManager = LinearLayoutManager(requireContext())

    override fun loadPage(page: Int) {
        if (page == 1) {
            nextCursor = 0L
        }
        isLoadingMore = true
        if (page == 1) {
            restoreCacheOnce()
        }
        getIoScope().launch { fetch(page) }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onMessageEvent(str: String) {
        if ((str == "clickTab0" ||
                (str == "clickTopTab2" && feedType == 1) ||
                (str == "clickTopTab3" && feedType == 2)) &&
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let { feedType = it.getInt("type") }
    }

    /** Requests one lane page on the IO scope. */
    private suspend fun fetch(page: Int) {
        networkManager.value.getLane(
            feedType,
            if (page == 1) 0 else 1,
            nextCursor,
            object : NetResultCallback<BaseResponse<GetLaneWrapper>> {
                override fun onResponse(response: BaseResponse<GetLaneWrapper>?) {
                    isLoadingMore = false
                    mainScope.launch { handleResponse(page, response) }
                    val data = response?.data
                    if (data != null) {
                        nextCursor = data.next_cursor
                    }
                    if (feedType == 1) {
                        fetchTimeline()
                    }
                }

                override fun onFailure(throwable: Throwable?) {
                    isLoadingMore = false
                    mainScope.launch { handleFailure(page) }
                }
            },
        )
    }

    /**
     * Success path.
     *
     * <p>Lanes without items are dropped before reaching the adapter, but the
     * raw module count still drives the end-of-list check. An empty page is
     * ignored; the shipped screen has no empty panel for this feed.</p>
     */
    private fun handleResponse(page: Int, response: BaseResponse<GetLaneWrapper>?) {
        setLoading(false)
        val modules = response?.data?.modules ?: return
        if (modules.isEmpty()) {
            return
        }
        val filtered = ArrayList<LaneInfoModel>()
        for (module in modules) {
            if (!module.items.isNullOrEmpty()) {
                filtered.add(module)
            }
        }
        showContent()
        if (page == 1) {
            setHasMorePages(true)
            adapter().replaceItems(filtered)
            saveCache(filtered)
        } else {
            adapter().appendItems(filtered)
        }
        if (modules.size < pageSize) {
            setHasMorePages(false)
        }
    }

    /** Failure path: page one shows the network error panel. */
    private fun handleFailure(page: Int) {
        if (page == 1) {
            showNetworkError()
        }
        setLoading(false)
    }

    /**
     * Anime-only weekly timeline.
     *
     * <p>The response is rejected when it has fewer than ten days. Each
     * episode inherits its day's weekday, the day flagged as today becomes the
     * anchor, and the anchor plus the three days before it are merged into the
     * synthetic first day. The resulting lane is inserted at index 1, right
     * under the first real lane.</p>
     */
    private fun fetchTimeline() {
        networkManager.value.getSeriesTimeLine(
            object : NetResultCallback<GetTimeLineWrapper> {
                override fun onResponse(response: GetTimeLineWrapper?) {
                    mainScope.launch { insertTimeline(response) }
                }

                override fun onFailure(throwable: Throwable?) {
                }
            },
        )
    }

    private fun insertTimeline(response: GetTimeLineWrapper?) {
        val result = response?.result ?: return
        if (result.isEmpty() || result.size < 10) {
            return
        }
        var today = 6
        result.forEachIndexed { index, day ->
            day.episodes?.forEach { it.dayOfWeek = day.day_of_week }
            if (day.is_today() == 1) {
                today = index
            }
        }
        val merged = ArrayList<SeriesTimeLineModel>()
        val first = TimeLineADayModel()
        for (index in today downTo maxOf(today - 3, 0)) {
            result[index].episodes?.let { merged.addAll(it) }
        }
        first.episodes = merged
        val days = ArrayList<TimeLineADayModel>()
        days.add(first)
        days.addAll(result)
        val lane = LaneInfoModel()
        lane.timelineDay = days
        insertLaneHeader(lane)
    }

    /** Inserts [lane] at index 1 when the adapter already holds a lane. */
    private fun insertLaneHeader(lane: LaneInfoModel) {
        val adapter = adapter()
        if (1 <= adapter.items.size) {
            if (1 < adapter.items.size) {
                adapter.items.add(1, lane)
            } else {
                adapter.items.add(lane)
            }
            adapter.notifyItemInserted(1)
        }
    }

    private fun adapter(): LaneAdapter =
        laneAdapter ?: throw UninitializedPropertyAccessException(
            "lateinit property adapter has not been initialized",
        )
}
