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
object VideoDetailLoader {

    @JvmStatic
    fun load(fragment: VideoDetailFragment) {
        fragment.getIoScope().launch {
            fragment.networkManager.value.getVideoDetail(
                fragment.aid,
                fragment.bvid,
                object : NetResultCallback<BaseResponse<VideoDetailModel>> {
                    override fun onFailure(throwable: Throwable?) {
                        VideoDetailFailureHandler.handle(fragment, throwable)
                    }

                    override fun onResponse(response: BaseResponse<VideoDetailModel>?) {
                        VideoDetailResponseHandler.handle(fragment, response)
                    }
                },
            )
        }
    }
}
