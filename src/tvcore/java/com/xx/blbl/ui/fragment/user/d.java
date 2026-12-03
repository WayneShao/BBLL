package com.xx.blbl.ui.fragment.user;

import android.view.View;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.FrameLayout;
import com.xx.blbl.network.NetworkManager;
import com.xx.blbl.ui.j;
import kotlin.Lazy;
import org.koin.java.KoinJavaComponent;

/* JADX INFO: loaded from: classes.dex */
public final class d extends j {

    /** Shipped WebView user agent; the shipped dex set it inside the settings block. */
    private static final String USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) "
                    + "Chrome/91.0.4472.124 Safari/537.36";

    /* JADX INFO: renamed from: H0, reason: collision with root package name */
    public FrameLayout H0;

    /* JADX INFO: renamed from: I0, reason: collision with root package name */
    public WebView I0;

    /*
     * JADX INFO: renamed from: G0.
     *
     * The shipped field was a Kotlin lazy resolved through the app's Koin
     * lazy-injection adapter (`D5.f.d(fragment).c(..., NetworkManager.class)`),
     * so the public Koin API is the direct equivalent.
     */
    public final Lazy<NetworkManager> G0 = KoinJavaComponent.inject(NetworkManager.class, null, null);
    public final c J0 = new c(this);

    @Override // com.xx.blbl.ui.j
    public final int U() {
        return com.xx.blbl.R.layout.fragment_web;
    }

    @Override // com.xx.blbl.ui.j
    public final boolean g0() {
        return true;
    }

    @Override // com.xx.blbl.ui.j
    public final void i0(View view) {
        String title = getString(com.xx.blbl.R.string.sign_in_other_way);
        a0(title);
        this.H0 = (FrameLayout) view.findViewById(com.xx.blbl.R.id.web_container);
        this.I0 = new WebView(view.getContext());
        FrameLayout.LayoutParams layoutParams = new FrameLayout.LayoutParams(-1, -1);
        FrameLayout frameLayout = this.H0;
        if (frameLayout != null) {
            frameLayout.addView(this.I0, layoutParams);
        }
        WebView webView = this.I0;
        WebSettings settings = webView != null ? webView.getSettings() : null;
        WebView webView2 = this.I0;
        if (webView2 != null) {
            webView2.clearCache(true);
        }
        if (settings != null) {
            settings.setJavaScriptEnabled(true);
        }
        if (settings != null) {
            settings.setBuiltInZoomControls(false);
        }
        if (settings != null) {
            settings.setLoadsImagesAutomatically(true);
            // Shipped dex guarded this with `if (webView == null) { webView.getSettings()... }`,
            // which could only ever dereference null. The intended call is on the
            // settings object that was just validated.
            settings.setUserAgentString(USER_AGENT);
        }
        WebView webView3 = this.I0;
        if (webView3 != null) {
            webView3.setWebViewClient(this.J0);
        }
        WebView webView4 = this.I0;
        if (webView4 != null) {
            webView4.loadUrl("https://passport.bilibili.com/login");
        }
    }
}
