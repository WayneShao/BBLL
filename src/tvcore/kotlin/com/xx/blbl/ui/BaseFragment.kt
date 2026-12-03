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
import com.xx.blbl.ui.fragment.SettingsFragment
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
 * back on the main scope ([mainScope]). The session/cache holder is resolved lazily
 * from the Koin instance started by {@link AppController}.</p>
 */
abstract class BaseFragment : Fragment() {

    /** Host activity, set in [onCreate] and cleared in [onDestroyView]. */
    @JvmField
    var hostActivity: MainActivity? = null

    /** Root view of {@code fragment_base}. */
    @JvmField
    var rootView: View? = null

    /** Content container the subclass layout is inflated into. */
    @JvmField
    var contentContainer: FrameLayout? = null

    /** Error panel. */
    @JvmField
    var errorPanel: ConstraintLayout? = null

    @JvmField
    var errorTextView: AppCompatTextView? = null

    @JvmField
    var errorImageView: AppCompatImageView? = null

    @JvmField
    var retryButton: AppCompatTextView? = null

    @JvmField
    var loadingProgressBar: ProgressBar? = null

    @JvmField
    var topBar: LinearLayoutCompat? = null

    @JvmField
    var backButton: AppCompatImageView? = null

    @JvmField
    var titleTextView: AppCompatTextView? = null

    /** True once the cache has been read, so [h0] only restores once. */
    @JvmField
    var cacheLoaded: Boolean = false

    /** Session/playback state and its disk cache handle, resolved from Koin. */
    @JvmField
    val sessionLazy: Lazy<SessionState> = lazy { KoinJavaComponent.get(SessionState::class.java) }

    /** Main-thread scope for cache results and other UI hops. */
    @JvmField
    val mainScope: CoroutineScope = CoroutineScope(Job() + Dispatchers.Main)

    /** IO scope for cache reads and writes, created on first use. */
    @JvmField
    val ioScopeLazy: Lazy<CoroutineScope> = lazy(CoroutineScopes.fragmentIoScopeFactory)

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
    fun getIoScope(): CoroutineScope = ioScopeLazy.value

    /** Disk-cache key for this screen. */
    open fun cacheKey(): String = javaClass.simpleName + "Cache"

    /** Layout resource of the subclass content, inflated into [contentContainer]. */
    abstract fun contentLayoutRes(): Int

    /** Session/playback state and cache handle. */
    fun getSession(): SessionState = sessionLazy.value

    /** Shows the content container and hides the error panel. */
    fun showContent() {
        if (isAdded) {
            errorPanel?.visibility = View.GONE
            contentContainer?.visibility = View.VISIBLE
        }
    }

    /** Receives the payload read back by [h0]. */
    open fun onCacheRestored(obj: Any) {
    }

    /** Retry hook for the error panel. */
    open fun onRetryLoad() {
    }

    /** Writes [serializable] to this screen's cache entry off the main thread. */
    fun saveCache(serializable: Serializable) {
        getSession()
        getIoScope().launch { getSession().diskCache.put(cacheKey(), serializable) }
    }

    /** Sets the title bar text. */
    fun setTitle(text: String) {
        if (isAdded) {
            titleTextView?.text = text
        }
    }

    /** Shows the "empty" error panel. */
    fun showEmpty() {
        if (isAdded) {
            showErrorPanel(R.mipmap.empty, getString(R.string.empty))
        }
    }

    /** Shows the "network error" panel. */
    fun showNetworkError() {
        if (isAdded) {
            showErrorPanel(R.mipmap.net_error, getString(R.string.net_error))
        }
    }

    /** Shows the network error panel with [str] as the message. */
    fun showError(str: String?) {
        if (isAdded) {
            showErrorPanel(R.mipmap.net_error, str ?: "")
        }
    }

    /** Shows or hides the loading spinner. */
    fun setLoading(show: Boolean) {
        if (isAdded) {
            loadingProgressBar?.visibility = if (show) View.VISIBLE else View.GONE
        }
    }

    /** Shows the error panel with [iconRes] and [text], hiding the content. */
    fun showErrorPanel(iconRes: Int, text: String) {
        if (isAdded) {
            errorPanel?.visibility = View.VISIBLE
            errorImageView?.setImageResource(iconRes)
            errorTextView?.text = text
            retryButton?.requestFocus()
            contentContainer?.visibility = View.GONE
        }
    }

    /** True for screens that show the title bar. */
    open fun showTopBar(): Boolean = this is SettingsFragment

    /**
     * Restores this screen's cached payload once.
     *
     * <p>The entry is read on [S] and, when present, delivered to [X] on the
     * main scope. [cacheLoaded] latches even on a miss so a screen never re-reads.</p>
     */
    fun restoreCacheOnce() {
        getSession()
        if (cacheLoaded) {
            return
        }
        getIoScope().launch {
            val data = getSession().diskCache.getObject(cacheKey())
            cacheLoaded = true
            if (data != null) {
                mainScope.launch { onCacheRestored(data) }
            }
        }
    }

    /** Binds the inflated subclass content. */
    abstract fun bindContentView(view: View)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        (context as? MainActivity)?.let { hostActivity = it }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val existing = rootView
        if (existing == null) {
            val view = inflater.inflate(R.layout.fragment_base, container, false)
            rootView = view
            contentContainer = view.findViewById(R.id.contentContainer)
            errorTextView = view.findViewById(R.id.text_error)
            errorImageView = view.findViewById(R.id.image_error)
            retryButton = view.findViewById(R.id.button_retry)
            topBar = view.findViewById(R.id.top_bar)
            backButton = view.findViewById(R.id.button_back)
            titleTextView = view.findViewById(R.id.text_main_title)
            topBar?.visibility = if (showTopBar()) View.VISIBLE else View.GONE
            loadingProgressBar = view.findViewById(R.id.loading_progress_bar)
            retryButton?.setOnClickListener { onRetryLoad() }
            backButton?.setOnClickListener { hostActivity?.onBackPressed() }
            errorPanel = view.findViewById(R.id.view_error)
            bindContentView(inflater.inflate(contentLayoutRes(), contentContainer, true))
            return view
        }
        return existing
    }

    override fun onDestroyView() {
        super.onDestroyView()
        hostActivity = null
        errorPanel = null
        errorTextView = null
        errorImageView = null
        retryButton = null
        loadingProgressBar = null
        rootView = null
        topBar = null
        backButton = null
        titleTextView = null
        contentContainer?.removeAllViews()
        contentContainer = null
    }
}
