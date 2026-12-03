package com.xx.blbl.ui.fragment.detail

import com.xx.blbl.network.response.BaseResponse
import com.xx.blbl.network.response.GetVideoByChannelWrapper
import kotlinx.coroutines.launch

/**
 * Publishes a channel-list page.
 *
 * Port of the shipped `e` coroutine. Page one replaces the grid and scrolls
 * back to the top, later pages append; an empty page leaves the list
 * untouched. The spinner is always hidden.
 */
object e {

    @JvmStatic
    fun a(fragment: g, response: BaseResponse<GetVideoByChannelWrapper>?, page: Int) {
        fragment.mainScope.launch {
            val list = response?.data?.list
            if (list != null) {
                if (list.isNotEmpty()) {
                    fragment.showContent()
                    if (page == 1) {
                        fragment.O0.replaceItems(list)
                        fragment.scrollToTop()
                    } else {
                        fragment.O0.appendItems(list)
                    }
                }
            }
            fragment.setLoading(false)
        }
    }
}
