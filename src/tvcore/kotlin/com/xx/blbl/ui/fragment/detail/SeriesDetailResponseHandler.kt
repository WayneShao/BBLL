package com.xx.blbl.ui.fragment.detail

import com.xx.blbl.network.response.Base2Response
import com.xx.blbl.model.series.EpisodesDetailModel
import kotlinx.coroutines.launch

/**
 * Publishes a series-detail response.
 *
 * Port of the shipped `i` coroutine. Stores the payload on the adapter,
 * rebinds the head row and, when episodes are present, the episode row.
 */
object SeriesDetailResponseHandler {

    @JvmStatic
    fun handle(fragment: SeriesDetailFragment, response: Base2Response<EpisodesDetailModel>?) {
        fragment.mainScope.launch {
            fragment.setLoading(false)
            val result = response?.result
            val adapter = fragment.detailAdapter
            if (result != null && adapter != null) {
                adapter.setModel(result)
                adapter.notifyItemChanged(0)
                val episodes = result.episodes
                if (episodes != null && episodes.isNotEmpty()) {
                    adapter.notifyItemChanged(1)
                }
            }
        }
    }
}
