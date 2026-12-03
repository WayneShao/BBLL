package com.xx.blbl.ui.fragment.detail

import com.xx.blbl.model.video.detail.VideoDetailModel
import com.xx.blbl.network.NetResultCallback
import com.xx.blbl.network.response.BaseResponse
import kotlinx.coroutines.launch

/**
 * Fires the video-detail request.
 *
 * Port of the shipped `o` coroutine plus the callback it installed. A failure
 * hands the throwable to [m], a response hands the payload to [n], both on the
 * main scope.
 */
object o {

    @JvmStatic
    fun a(fragment: p) {
        fragment.getIoScope().launch {
            fragment.G0.value.getVideoDetail(
                fragment.K0,
                fragment.J0,
                object : NetResultCallback<BaseResponse<VideoDetailModel>> {
                    override fun onFailure(throwable: Throwable?) {
                        m.a(fragment, throwable)
                    }

                    override fun onResponse(response: BaseResponse<VideoDetailModel>?) {
                        n.a(fragment, response)
                    }
                },
            )
        }
    }
}
