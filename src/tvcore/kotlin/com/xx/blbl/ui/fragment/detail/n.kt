package com.xx.blbl.ui.fragment.detail

import com.xx.blbl.model.video.detail.VideoDetailModel
import com.xx.blbl.network.response.BaseResponse
import kotlinx.coroutines.launch

/**
 * Publishes a video-detail response.
 *
 * Port of the shipped `n` coroutine. Copies the owner onto the page model,
 * stores the payload and the page model on the adapter, rebinds everything,
 * then hides the spinner.
 */
object n {

    @JvmStatic
    fun a(fragment: p, response: BaseResponse<VideoDetailModel>?) {
        fragment.mainScope.launch {
            val data = response?.data
            if (data != null) {
                val owner = data.view?.owner
                val video = fragment.N0
                if (owner != null && video != null) {
                    video.owner = owner
                }
                val adapter = fragment.H0
                if (adapter != null) {
                    adapter.setVideo(fragment.N0)
                    adapter.setDetail(data)
                    adapter.notifyDataSetChanged()
                }
            }
            fragment.setLoading(false)
        }
    }
}
