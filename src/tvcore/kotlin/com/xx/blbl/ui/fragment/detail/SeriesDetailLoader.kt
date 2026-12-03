package com.xx.blbl.ui.fragment.detail

import com.xx.blbl.model.series.EpisodesDetailModel
import com.xx.blbl.network.NetResultCallback
import com.xx.blbl.network.response.Base2Response
import kotlinx.coroutines.launch

/**
 * Fires the series-detail request.
 *
 * Port of the shipped `j` coroutine plus the callback it installed. A failure
 * hands the throwable to [h], a response hands the payload to [i], both on the
 * main scope.
 */
object SeriesDetailLoader {

    @JvmStatic
    fun load(fragment: SeriesDetailFragment) {
        fragment.getIoScope().launch {
            fragment.networkManager.value.getVideoEpisodes(
                fragment.seasonId,
                fragment.episodeId,
                object : NetResultCallback<Base2Response<EpisodesDetailModel>> {
                    override fun onFailure(throwable: Throwable?) {
                        SeriesDetailFailureHandler.handle(fragment, throwable)
                    }

                    override fun onResponse(response: Base2Response<EpisodesDetailModel>?) {
                        SeriesDetailResponseHandler.handle(fragment, response)
                    }
                },
            )
        }
    }
}
