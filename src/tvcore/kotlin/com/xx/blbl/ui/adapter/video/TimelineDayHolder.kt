package com.xx.blbl.ui.adapter.video

import android.view.View
import android.widget.RadioGroup
import androidx.appcompat.widget.AppCompatImageView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.xx.blbl.R
import com.xx.blbl.model.series.timeline.TimeLineADayModel
import com.xx.blbl.ui.adapter.video.LaneGridAdapter as TimelineGridAdapter

/**
 * Holder for the weekly anime timeline: eight day radios over a six-column
 * poster grid with an empty-state image.
 *
 * <p>Direct port of the shipped {@code p160z5.k}. Day {@code 0} is the merged
 * row the fragment builds (today plus the three days before it); every other
 * radio picks the day whose {@code day_of_week} matches, searching backwards
 * when the selected day is before today and forwards otherwise. The grid uses
 * the mode {@code 4} card adapter, which is shared with the day rows.</p>
 */
class TimelineDayHolder(view: View) : RecyclerView.ViewHolder(view) {

    private val recyclerView: RecyclerView = view.findViewById(R.id.recyclerView)

    private val imageEmpty: AppCompatImageView = view.findViewById(R.id.image_empty)

    /** Poster grid for the selected day. */
    val grid: TimelineGridAdapter = TimelineGridAdapter(4)

    /** Day list written by the lane adapter before the first radio click. */
    var days: List<TimeLineADayModel>? = null

    init {
        recyclerView.layoutManager = GridLayoutManager(view.context, 6)
        recyclerView.adapter = grid
        val radioGroup = view.findViewById<RadioGroup>(R.id.radio_group)
        radioGroup.setOnCheckedChangeListener { _, checkedId ->
            when (checkedId) {
                R.id.button_radio_0 -> a(0)
                R.id.button_radio_1 -> a(1)
                R.id.button_radio_2 -> a(2)
                R.id.button_radio_3 -> a(3)
                R.id.button_radio_4 -> a(4)
                R.id.button_radio_5 -> a(5)
                R.id.button_radio_6 -> a(6)
                R.id.button_radio_7 -> a(7)
            }
        }
    }

    /** Shipped {@code p160z5.k.a(int)}: show the posters of one weekday. */
    fun a(day: Int) {
        val list = days ?: return
        val size = list.size
        var today = 7
        for (index in 0 until size) {
            if (list[index].is_today() == 1) {
                today = index
            }
        }
        if (day == 0) {
            show(list[0])
        }
        if (list[today].day_of_week > day) {
            while (today > 0) {
                if (list[today].day_of_week == day) {
                    show(list[today])
                    return
                }
                today--
            }
            return
        }
        val count = list.size
        while (today < count) {
            if (list[today].day_of_week == day) {
                show(list[today])
                return
            }
            today++
        }
    }

    /** Shows [day]'s posters, or the empty-state image when it has none. */
    private fun show(day: TimeLineADayModel) {
        val episodes = day.episodes
        if (episodes == null || episodes.isEmpty()) {
            imageEmpty.visibility = View.VISIBLE
            recyclerView.visibility = View.GONE
            return
        }
        imageEmpty.visibility = View.GONE
        recyclerView.visibility = View.VISIBLE
        grid.replaceItems(episodes)
    }
}
