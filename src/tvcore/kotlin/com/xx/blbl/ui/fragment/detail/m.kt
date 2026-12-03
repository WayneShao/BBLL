package com.xx.blbl.ui.fragment.detail

import kotlinx.coroutines.launch

/**
 * Failure hop of the video-detail request.
 *
 * Port of the shipped `m` coroutine: hide the spinner and show the throwable
 * message.
 */
object m {

    @JvmStatic
    fun a(fragment: p, throwable: Throwable?) {
        fragment.D0.launch {
            fragment.e0(false)
            fragment.d0(throwable?.message)
        }
    }
}
