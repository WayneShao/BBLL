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
import com.xx.blbl.ui.BaseFragment
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.java.KoinJavaComponent

/**
 * QR sign-in page.
 *
 * <p>Requests the passport QR code on view creation, renders the returned URL
 * into the image view through [SignInQrCallback], and polls
 * `checkSignInResult` every [pollDelayMs] milliseconds. The poll is the shipped chain
 * `j0 -> delay(1500) -> checkSignInResult`: it runs on the fragment's IO scope
 * [S] and posts the actual network check to the main scope [mainScope]. The result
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
class QrSignInFragment : BaseFragment() {

    /** QR code image, bound in [i0]. */
    @JvmField
    var qrImageView: AppCompatImageView? = null

    /** Result label under the code, bound in [i0]. */
    @JvmField
    var statusTextView: AppCompatTextView? = null

    /** Lazily resolved network service, same Koin lookup as the shipped lazy. */
    @JvmField
    val networkManager: Lazy<NetworkManager> =
        lazy { KoinJavaComponent.get(NetworkManager::class.java) }

    /** `qrcode_key` returned with the current code; empty before the first reply. */
    @JvmField
    var authKey: String = ""

    /** Poll interval, in milliseconds. */
    @JvmField
    val pollDelayMs: Long = 1500

    override fun contentLayoutRes(): Int = R.layout.fragment_sign_in

    override fun showTopBar(): Boolean = true

    override fun bindContentView(view: View) {
        setTitle(getString(R.string.sign_in))
        qrImageView = view.findViewById<AppCompatImageView>(R.id.imageView)
        // The shipped page looked the spinner up and never stored or touched
        // it (the QR image is drawn over it); keep the lookup so the binding
        // order stays exactly the same.
        view.findViewById<ProgressBar>(R.id.progressBar)
        statusTextView = view.findViewById<AppCompatTextView>(R.id.text_result)
        view.findViewById<AppCompatButton>(R.id.button_check_result).setOnClickListener {
            if (!TextUtils.isEmpty(authKey)) {
                networkManager.value.checkSignInResult(authKey, SignInPollCallback(this, true))
            }
        }
        networkManager.value.getQRLoginInfo(SignInQrCallback(this))
        view.findViewById<AppCompatTextView>(R.id.button_other_way_login).setOnClickListener {
            val activity = context as? MainActivity
            if (activity != null) {
                activity.onBackPressed()
                activity.pushFragment(WebSignInFragment(), "otherWayLogin")
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        mainScope.cancel()
        getIoScope().cancel()
    }

    /** Polling variant of the manual check: writes the text only through [F]. */
    private fun checkSignInResult() {
        if (!TextUtils.isEmpty(authKey)) {
            networkManager.value.checkSignInResult(authKey, SignInPollCallback(this, false))
        }
    }

    companion object {
        /**
         * Re-arms the QR poll: wait one interval on the IO scope, then check on
         * the main scope. Called by [SignInQrCallback] and by [F] while the
         * user has not confirmed the code yet.
         */
        @JvmStatic
        fun schedulePoll(page: QrSignInFragment) {
            page.getIoScope().launch {
                delay(page.pollDelayMs)
                page.mainScope.launch { page.checkSignInResult() }
            }
        }
    }
}
