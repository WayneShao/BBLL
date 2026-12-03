package com.xx.blbl.ui.fragment.detail

import kotlinx.coroutines.launch

/**
 * Failure hop of the video-detail request.
 *
 * Port of the shipped `m` coroutine: hide the spinner and show the throwable
 * message.
 */
object VideoDetailFailureHandler {

    @JvmStatic
    fun handle(fragment: VideoDetailFragment, throwable: Throwable?) {
        fragment.mainScope.launch {
            fragment.setLoading(false)
            fragment.showError(throwable?.message)
        }
    }
}
