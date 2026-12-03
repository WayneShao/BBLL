package com.xx.blbl.ui.fragment.detail

import kotlinx.coroutines.launch

/**
 * Failure hop of the channel-list request.
 *
 * Port of the shipped `d` coroutine. The decompiled class was a compiler
 * generated `SuspendLambda`; this is the same body written as a real
 * coroutine on the fragment's main-thread scope.
 */
object ChannelVideoFailureHandler {

    @JvmStatic
    fun handle(fragment: ChannelVideoListFragment, page: Int) {
        fragment.mainScope.launch {
            if (page == 1) {
                fragment.showNetworkError()
            }
            fragment.setLoading(false)
        }
    }
}
