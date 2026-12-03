package com.xx.blbl.ui.fragment.detail

import kotlinx.coroutines.launch

/**
 * Failure hop of the series-detail request.
 *
 * Port of the shipped `h` coroutine: hide the spinner and show the throwable
 * message.
 */
object SeriesDetailFailureHandler {

    @JvmStatic
    fun handle(fragment: SeriesDetailFragment, throwable: Throwable?) {
        fragment.mainScope.launch {
            fragment.setLoading(false)
            fragment.showError(throwable?.message)
        }
    }
}
