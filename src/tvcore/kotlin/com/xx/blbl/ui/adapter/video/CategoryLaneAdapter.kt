package com.xx.blbl.ui.adapter.video

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.xx.blbl.R
import com.xx.blbl.model.lane.LaneInfoModel
import com.xx.blbl.model.series.SeriesTypeEnum
import com.xx.blbl.platform.Presentation
import com.xx.blbl.ui.adapter.video.LaneRowHolder
import com.xx.blbl.ui.adapter.video.TimelineDayHolder
import com.xx.blbl.ui.BaseListAdapter
import java.util.regex.Pattern

/**
 * Adapter behind the category lane list.
 *
 * <p>Direct port of the shipped {@code p031e5.e}. The list holds
 * {@link LaneInfoModel} rows; a row whose {@code timelineDay} is set is the
 * weekly anime timeline and uses the timeline holder, every other row is a
 * horizontal lane rail with a six-column grid.</p>
 *
 * <p>The grid is refilled on every bind when the lane carries items: the
 * shipped code compared {@code style} with {@code "follow"} but discarded the
 * result (verified in the shipped bytecode), so the refill is unconditional.
 * The "more" button is driven by the last header's {@code index_type}, which
 * also becomes the series type of the "all series" page.</p>
 */
class CategoryLaneAdapter : BaseListAdapter() {

    override fun onCreateItemViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        if (viewType == 1) {
            return TimelineDayHolder(
                inflater.inflate(R.layout.cell_lane_series_time_line, parent, false),
            )
        }
        return LaneRowHolder(
            inflater.inflate(R.layout.cell_lane_scrollable, parent, false),
        )
    }

    override fun getItemViewType(position: Int): Int {
        val lane = getItem(position) as? LaneInfoModel
        if (lane?.timelineDay != null) {
            return 1
        }
        return super.getItemViewType(position)
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        Presentation.bound(holder.itemView)
        val item = getItem(position) ?: return
        if (holder is LaneRowHolder) {
            val lane = item as LaneInfoModel
            holder.title.text = lane.title
            val items = lane.items
            if (items != null) {
                holder.grid.items.clear()
                holder.grid.items.addAll(items)
                holder.grid.notifyDataSetChanged()
            }
            bindMore(holder, lane)
            return
        }
        if (holder is TimelineDayHolder) {
            val lane = item as LaneInfoModel
            val days = lane.timelineDay
            if (days != null) {
                holder.days = days
                days[0].episodes?.let { holder.grid.replaceItems(it) }
            }
        }
    }

    /** Shipped header branch of {@code onBindViewHolder}: the "more" affordance. */
    private fun bindMore(holder: LaneRowHolder, lane: LaneInfoModel) {
        val headers = lane.headers
        val more = holder.more
        if (headers == null || headers.isEmpty()) {
            more.visibility = View.GONE
            return
        }
        try {
            val header = headers[headers.size - 1]
            if (!header.url.contains("index_type")) {
                more.visibility = View.GONE
                return
            }
            more.visibility = View.VISIBLE
            val indexType = Pattern.compile("(?<=index_type=).*?(?=&|$)")
                .matcher(header.url)
            while (indexType.find()) {
                holder.type = indexType.group().toInt()
            }
            if (holder.type == SeriesTypeEnum.Anime.type) {
                val area = Pattern.compile("(?<=area=).*?(?=&|$)")
                    .matcher(header.url)
                while (area.find()) {
                    if (area.group() == "1,6,7") {
                        holder.type = SeriesTypeEnum.ChinaAnime.type
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            more.visibility = View.GONE
        }
    }
}
