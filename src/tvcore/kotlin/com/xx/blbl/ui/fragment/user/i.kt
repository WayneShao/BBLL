package com.xx.blbl.ui.fragment.user

import android.text.TextUtils
import android.view.View
import android.widget.ProgressBar
import androidx.appcompat.widget.AppCompatButton
import androidx.appcompat.widget.AppCompatImageView
import androidx.appcompat.widget.AppCompatTextView
import com.xx.blbl.R
import com.xx.blbl.network.NetworkManager
import com.xx.blbl.ui.MainActivity
import com.xx.blbl.ui.j
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.java.KoinJavaComponent

/**
 * QR sign-in page.
 *
 * <p>Requests the passport QR code on view creation, renders the returned URL
 * into the image view through [SignInQrCallback], and polls
 * `checkSignInResult` every [K0] milliseconds. The poll is the shipped chain
 * `j0 -> delay(1500) -> checkSignInResult`: it runs on the fragment's IO scope
 * [S] and posts the actual network check to the main scope [D0]. The result
 * callback [F] closes the page on success, asks for a fresh QR on `86038`, and
 * otherwise re-arms [j0] until the user confirms.</p>
 *
 * <p>The page also exposes the manual "check result" button (same [F] with
 * `waiting = true`, so it writes the response message) and the "other way"
 * button, which backs out of this page and opens the WebView login fragment
 * [d]. Leaving the page cancels both scopes, so a pending `delay` can never
 * fire after the view is gone.</p>
 *
 * <p>This replaces the JADX artifacts `i.java`, `f.java`, `g.java` and
 * `h.java`: those were the same page plus its three compiler-generated
 * `SuspendLambda` bodies (one for the delay, one for the dispatcher hop, one
 * for the check), not real types.</p>
 */
class i : j() {

    /** QR code image, bound in [i0]. */
    @JvmField
    var H0: AppCompatImageView? = null

    /** Result label under the code, bound in [i0]. */
    @JvmField
    var I0: AppCompatTextView? = null

    /** Lazily resolved network service, same Koin lookup as the shipped lazy. */
    @JvmField
    val G0: Lazy<NetworkManager> =
        lazy { KoinJavaComponent.get(NetworkManager::class.java) }

    /** `qrcode_key` returned with the current code; empty before the first reply. */
    @JvmField
    var J0: String = ""

    /** Poll interval, in milliseconds. */
    @JvmField
    val K0: Long = 1500

    override fun U(): Int = R.layout.fragment_sign_in

    override fun g0(): Boolean = true

    override fun i0(view: View) {
        a0(getString(R.string.sign_in))
        H0 = view.findViewById<AppCompatImageView>(R.id.imageView)
        // The shipped page looked the spinner up and never stored or touched
        // it (the QR image is drawn over it); keep the lookup so the binding
        // order stays exactly the same.
        view.findViewById<ProgressBar>(R.id.progressBar)
        I0 = view.findViewById<AppCompatTextView>(R.id.text_result)
        view.findViewById<AppCompatButton>(R.id.button_check_result).setOnClickListener {
            if (!TextUtils.isEmpty(J0)) {
                G0.value.checkSignInResult(J0, SignInPollCallback(this, true))
            }
        }
        G0.value.getQRLoginInfo(SignInQrCallback(this))
        view.findViewById<AppCompatTextView>(R.id.button_other_way_login).setOnClickListener {
            val activity = context as? MainActivity
            if (activity != null) {
                activity.onBackPressed()
                activity.pushFragment(d(), "otherWayLogin")
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        D0.cancel()
        S().cancel()
    }

    /** Polling variant of the manual check: writes the text only through [F]. */
    private fun checkSignInResult() {
        if (!TextUtils.isEmpty(J0)) {
            G0.value.checkSignInResult(J0, SignInPollCallback(this, false))
        }
    }

    companion object {
        /**
         * Re-arms the QR poll: wait one interval on the IO scope, then check on
         * the main scope. Called by [SignInQrCallback] and by [F] while the
         * user has not confirmed the code yet.
         */
        @JvmStatic
        fun j0(page: i) {
            page.S().launch {
                delay(page.K0)
                page.D0.launch { page.checkSignInResult() }
            }
        }
    }
}
