package com.xx.blbl.ui.fragment.detail

import com.xx.blbl.network.NetResultCallback
import com.xx.blbl.network.response.BaseResponse
import com.xx.blbl.network.response.GetVideoByChannelWrapper
import kotlinx.coroutines.launch

/**
 * Fires the channel-list request for the current page.
 *
 * Port of the shipped `f` coroutine plus the callback it installed. The
 * request runs on the fragment's IO scope; the result and failure hops are
 * launched on the main scope by [e] and [d].
 */
object f {

    @JvmStatic
    fun a(fragment: g, page: Int) {
        fragment.getIoScope().launch {
            fragment.P0.value.getVideosByNewChannel(
                fragment.S0,
                fragment.R0,
                fragment.Q0,
                object : NetResultCallback<BaseResponse<GetVideoByChannelWrapper>> {
                    override fun onFailure(throwable: Throwable?) {
                        fragment.isLoadingMore = false
                        d.a(fragment, page)
                    }

                    override fun onResponse(response: BaseResponse<GetVideoByChannelWrapper>?) {
                        fragment.isLoadingMore = false
                        e.a(fragment, response, page)
                        val data = response?.data
                        val offset = data?.offset
                        if (offset != null) {
                            fragment.R0 = offset
                        }
                        if (data != null) {
                            fragment.setHasMorePages(data.has_more)
                        }
                    }
                },
            )
        }
    }
}
