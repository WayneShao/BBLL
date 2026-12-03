package com.xx.blbl.ui.fragment.detail

import kotlinx.coroutines.launch

/**
 * Failure hop of the series-detail request.
 *
 * Port of the shipped `h` coroutine: hide the spinner and show the throwable
 * message.
 */
object h {

    @JvmStatic
    fun a(fragment: k, throwable: Throwable?) {
        fragment.D0.launch {
            fragment.e0(false)
            fragment.d0(throwable?.message)
        }
    }
}
