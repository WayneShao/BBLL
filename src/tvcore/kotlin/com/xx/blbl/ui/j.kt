package com.xx.blbl.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ProgressBar
import androidx.appcompat.widget.AppCompatImageView
import androidx.appcompat.widget.AppCompatTextView
import androidx.appcompat.widget.LinearLayoutCompat
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.fragment.app.Fragment
import com.xx.blbl.session.SessionState
import com.google.firebase.analytics.FirebaseAnalytics
import com.xx.blbl.AppController
import com.xx.blbl.R
import com.xx.blbl.ui.fragment.k as SettingsFragment
import java.io.Serializable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.koin.java.KoinJavaComponent

/**
 * Base fragment for every content screen.
 *
 * <p>Owns the shared chrome ({@code fragment_base}: title bar, error panel and
 * the content container), the screen_view analytics event, and the small
 * per-screen disk cache used by the list fragments. Subclasses supply the
 * content layout in [U], bind it in [i0] and optionally override [X] to receive
 * a cached payload once [h0] reads it back.</p>
 *
 * <p>Threading mirrors the shipped code: the cache lives on a per-instance
 * {@code Dispatchers.IO} scope created on first use ([S]), results are handed
 * back on the main scope ([D0]). The session/cache holder is resolved lazily
 * from the Koin instance started by {@link AppController}.</p>
 */
abstract class j : Fragment() {

    /** Host activity, set in [onCreate] and cleared in [onDestroyView]. */
    @JvmField
    var r0: MainActivity? = null

    /** Root view of {@code fragment_base}. */
    @JvmField
    var s0: View? = null

    /** Content container the subclass layout is inflated into. */
    @JvmField
    var t0: FrameLayout? = null

    /** Error panel. */
    @JvmField
    var u0: ConstraintLayout? = null

    @JvmField
    var v0: AppCompatTextView? = null

    @JvmField
    var w0: AppCompatImageView? = null

    @JvmField
    var x0: AppCompatTextView? = null

    @JvmField
    var y0: ProgressBar? = null

    @JvmField
    var z0: LinearLayoutCompat? = null

    @JvmField
    var A0: AppCompatImageView? = null

    @JvmField
    var B0: AppCompatTextView? = null

    /** True once the cache has been read, so [h0] only restores once. */
    @JvmField
    var F0: Boolean = false

    /** Session/playback state and its disk cache handle, resolved from Koin. */
    @JvmField
    val C0: Lazy<SessionState> = lazy { KoinJavaComponent.get(SessionState::class.java) }

    /** Main-thread scope for cache results and other UI hops. */
    @JvmField
    val D0: CoroutineScope = CoroutineScope(Job() + Dispatchers.Main)

    /** IO scope for cache reads and writes, created on first use. */
    @JvmField
    val E0: Lazy<CoroutineScope> = lazy(d.b)

    override fun onResume() {
        super.onResume()
        // Read the names off the fragment itself. Inside Bundle.apply the
        // implicit receiver is the Bundle, so resolving javaClass there would
        // report android.os.Bundle for every screen.
        val screenName = javaClass.simpleName
        val screenClass = javaClass.name
        val analytics = FirebaseAnalytics.getInstance(AppController.accessor.get())
        analytics.logEvent(
            "screen_view",
            Bundle().apply {
                putString("screen_name", screenName)
                putString("screen_class", screenClass)
            },
        )
    }

    /** IO scope used by the cache helpers. */
    fun S(): CoroutineScope = E0.value

    /** Disk-cache key for this screen. */
    open fun T(): String = javaClass.simpleName + "Cache"

    /** Layout resource of the subclass content, inflated into [t0]. */
    abstract fun U(): Int

    /** Session/playback state and cache handle. */
    fun V(): SessionState = C0.value

    /** Shows the content container and hides the error panel. */
    fun W() {
        if (isAdded) {
            u0?.visibility = View.GONE
            t0?.visibility = View.VISIBLE
        }
    }

    /** Receives the payload read back by [h0]. */
    open fun X(obj: Any) {
    }

    /** Retry hook for the error panel. */
    open fun Y() {
    }

    /** Writes [serializable] to this screen's cache entry off the main thread. */
    fun Z(serializable: Serializable) {
        V()
        S().launch { V().diskCache.put(T(), serializable) }
    }

    /** Sets the title bar text. */
    fun a0(text: String) {
        if (isAdded) {
            B0?.text = text
        }
    }

    /** Shows the "empty" error panel. */
    fun b0() {
        if (isAdded) {
            f0(R.mipmap.empty, getString(R.string.empty))
        }
    }

    /** Shows the "network error" panel. */
    fun c0() {
        if (isAdded) {
            f0(R.mipmap.net_error, getString(R.string.net_error))
        }
    }

    /** Shows the network error panel with [str] as the message. */
    fun d0(str: String?) {
        if (isAdded) {
            f0(R.mipmap.net_error, str ?: "")
        }
    }

    /** Shows or hides the loading spinner. */
    fun e0(show: Boolean) {
        if (isAdded) {
            y0?.visibility = if (show) View.VISIBLE else View.GONE
        }
    }

    /** Shows the error panel with [iconRes] and [text], hiding the content. */
    fun f0(iconRes: Int, text: String) {
        if (isAdded) {
            u0?.visibility = View.VISIBLE
            w0?.setImageResource(iconRes)
            v0?.text = text
            x0?.requestFocus()
            t0?.visibility = View.GONE
        }
    }

    /** True for screens that show the title bar. */
    open fun g0(): Boolean = this is SettingsFragment

    /**
     * Restores this screen's cached payload once.
     *
     * <p>The entry is read on [S] and, when present, delivered to [X] on the
     * main scope. [F0] latches even on a miss so a screen never re-reads.</p>
     */
    fun h0() {
        V()
        if (F0) {
            return
        }
        S().launch {
            val data = V().diskCache.getObject(T())
            F0 = true
            if (data != null) {
                D0.launch { X(data) }
            }
        }
    }

    /** Binds the inflated subclass content. */
    abstract fun i0(view: View)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        (context as? MainActivity)?.let { r0 = it }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val existing = s0
        if (existing == null) {
            val view = inflater.inflate(R.layout.fragment_base, container, false)
            s0 = view
            t0 = view.findViewById(R.id.contentContainer)
            v0 = view.findViewById(R.id.text_error)
            w0 = view.findViewById(R.id.image_error)
            x0 = view.findViewById(R.id.button_retry)
            z0 = view.findViewById(R.id.top_bar)
            A0 = view.findViewById(R.id.button_back)
            B0 = view.findViewById(R.id.text_main_title)
            z0?.visibility = if (g0()) View.VISIBLE else View.GONE
            y0 = view.findViewById(R.id.loading_progress_bar)
            x0?.setOnClickListener { Y() }
            A0?.setOnClickListener { r0?.onBackPressed() }
            u0 = view.findViewById(R.id.view_error)
            i0(inflater.inflate(U(), t0, true))
            return view
        }
        return existing
    }

    override fun onDestroyView() {
        super.onDestroyView()
        r0 = null
        u0 = null
        v0 = null
        w0 = null
        x0 = null
        y0 = null
        s0 = null
        z0 = null
        A0 = null
        B0 = null
        t0?.removeAllViews()
        t0 = null
    }
}
