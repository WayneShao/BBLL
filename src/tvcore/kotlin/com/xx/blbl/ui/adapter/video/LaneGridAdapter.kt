package com.xx.blbl.ui.adapter.video

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.xx.blbl.R
import com.xx.blbl.model.favorite.FavoriteFolderModel
import com.xx.blbl.model.lane.LaneItemModel
import com.xx.blbl.model.series.timeline.SeriesTimeLineModel
import com.xx.blbl.platform.Presentation
import com.xx.blbl.ui.MainActivity
import com.xx.blbl.ui.adapter.video.CardNavigator
import com.xx.blbl.ui.adapter.video.FolderCardHolder
import com.xx.blbl.ui.adapter.video.ItemClick
import com.xx.blbl.ui.adapter.video.MovieCardHolder
import com.xx.blbl.ui.fragment.main.me.FavoriteFolderDetailFragment as FavoriteDetailFragment

/**
 * Grid adapter shared by the lane rails, the weekly timeline and the favorite
 * folders.
 *
 * <p>Direct port of the shipped {@code p031e5.f}, keeping the three modes the
 * rest of the app uses:</p>
 * <ul>
 *   <li>{@code 0} lane rail ({@code cell_movie}, {@link LaneItemModel})</li>
 *   <li>{@code 1} favorite folders ({@code cell_folder}, {@link FavoriteFolderModel})</li>
 *   <li>{@code 4} weekly timeline ({@code cell_movie}, {@link SeriesTimeLineModel})</li>
 * </ul>
 *
 * <p>{@link #b} is public because the screens that own this adapter fill it
 * directly (the collection page and the lane fragment both do). The list is
 * replaced with the shipped clear/range-remove/refill/range-change sequence.</p>
 */
class LaneGridAdapter(private val mode: Int) : RecyclerView.Adapter<RecyclerView.ViewHolder>(), ItemClick {

    /** Backing list; the owning screens fill it directly. */
    @JvmField
    val items: ArrayList<Any> = ArrayList()

    /** Shipped {@code p031e5.f.a(List)}: replace the whole list. */
    fun replaceItems(list: List<*>) {
        val size = items.size
        items.clear()
        notifyItemRangeRemoved(0, size)
        @Suppress("UNCHECKED_CAST")
        items.addAll(list as List<Any>)
        notifyItemRangeChanged(0, list.size)
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        if (mode == 1) {
            return FolderCardHolder(
                inflater.inflate(R.layout.cell_folder, parent, false),
                this,
            )
        }
        return MovieCardHolder(
            inflater.inflate(R.layout.cell_movie, parent, false),
            this,
            null,
        )
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        Presentation.bound(holder.itemView)
        val item = items[position]
        when (mode) {
            1 -> (holder as FolderCardHolder).bind(item as FavoriteFolderModel)
            4 -> (holder as MovieCardHolder).bindTimeline(item as SeriesTimeLineModel)
            else -> (holder as MovieCardHolder).bindLane(item as LaneItemModel)
        }
    }

    override fun onClick(view: View, position: Int) {
        if (position < 0 || position >= items.size) {
            return
        }
        val item = items[position]
        when (mode) {
            1 -> openFolder(view, item as FavoriteFolderModel)
            4 -> {
                val model = item as SeriesTimeLineModel
                CardNavigator.openSeries(
                    view.context,
                    model.season_id,
                    model.episode_id,
                    model.title,
                )
            }
            else -> {
                val model = item as LaneItemModel
                CardNavigator.openSeries(view.context, model.season_id, null, model.title)
            }
        }
    }

    /** Shipped folder branch: open the folder detail page. */
    private fun openFolder(view: View, folder: FavoriteFolderModel) {
        val context = view.context
        if (context !is MainActivity) {
            return
        }
        val fragment = FavoriteDetailFragment()
        val bundle = Bundle()
        bundle.putLong("id", folder.id)
        bundle.putString("title", folder.title)
        fragment.arguments = bundle
        context.pushFragment(fragment, "favoriteDetail")
    }
}
