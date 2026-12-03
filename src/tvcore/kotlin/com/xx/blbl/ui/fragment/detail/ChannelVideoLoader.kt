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
object ChannelVideoLoader {

    @JvmStatic
    fun load(fragment: ChannelVideoListFragment, page: Int) {
        fragment.getIoScope().launch {
            fragment.networkManager.value.getVideosByNewChannel(
                fragment.tagId,
                fragment.offset,
                fragment.pageSize,
                object : NetResultCallback<BaseResponse<GetVideoByChannelWrapper>> {
                    override fun onFailure(throwable: Throwable?) {
                        fragment.isLoadingMore = false
                        ChannelVideoFailureHandler.handle(fragment, page)
                    }

                    override fun onResponse(response: BaseResponse<GetVideoByChannelWrapper>?) {
                        fragment.isLoadingMore = false
                        ChannelVideoResponseHandler.handle(fragment, response, page)
                        val data = response?.data
                        val offset = data?.offset
                        if (offset != null) {
                            fragment.offset = offset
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
