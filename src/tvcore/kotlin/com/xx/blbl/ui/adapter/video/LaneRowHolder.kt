package com.xx.blbl.ui.adapter.video

import android.os.Bundle
import android.view.View
import androidx.appcompat.widget.AppCompatTextView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.xx.blbl.R
import com.xx.blbl.ui.MainActivity
import com.xx.blbl.ui.fragment.detail.AllSeriesFragment
import com.xx.blbl.ui.adapter.video.LaneGridAdapter

/**
 * Holder for one lane row: a title, a six-column poster grid and a "more"
 * affordance that opens the matching "all series" page.
 *
 * <p>Direct port of the shipped {@code p138v5.f}. The grid always uses the
 * mode {@code 0} card adapter; the lane adapter refills it on every bind. The
 * series type starts at {@code -1} (no target) and is written by the lane
 * adapter when the last header carries {@code index_type}.</p>
 */
class LaneRowHolder(view: View) : RecyclerView.ViewHolder(view), View.OnClickListener {

    /** Root view, used as the click context. */
    val root: View = view

    val title: AppCompatTextView = view.findViewById(R.id.top_title)

    /** The "more" label; hidden when the lane has no usable header. */
    val more: View = view.findViewById(R.id.button_more)

    /** Poster grid behind the rail. */
    val grid: LaneGridAdapter = LaneGridAdapter(0)

    /** Series type of the "all series" target, {@code -1} when unknown. */
    var type: Int = -1

    init {
        val recyclerView = view.findViewById<RecyclerView>(R.id.recyclerView)
        recyclerView.layoutManager = GridLayoutManager(view.context, 6)
        recyclerView.adapter = grid
        title.setOnClickListener(this)
        more.setOnClickListener(this)
    }

    override fun onClick(v: View) {
        if (type == -1) {
            return
        }
        val context = root.context
        if (context is MainActivity) {
            val fragment = AllSeriesFragment()
            val bundle = Bundle()
            bundle.putInt("seasonType", type)
            fragment.arguments = bundle
            context.pushFragment(fragment, "allSeries")
        }
    }
}
