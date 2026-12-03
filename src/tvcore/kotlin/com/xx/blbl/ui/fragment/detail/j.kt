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
object j {

    @JvmStatic
    fun a(fragment: k) {
        fragment.getIoScope().launch {
            fragment.G0.value.getVideoEpisodes(
                fragment.J0,
                fragment.K0,
                object : NetResultCallback<Base2Response<EpisodesDetailModel>> {
                    override fun onFailure(throwable: Throwable?) {
                        h.a(fragment, throwable)
                    }

                    override fun onResponse(response: Base2Response<EpisodesDetailModel>?) {
                        i.a(fragment, response)
                    }
                },
            )
        }
    }
}
