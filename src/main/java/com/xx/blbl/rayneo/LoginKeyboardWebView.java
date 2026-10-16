package com.xx.blbl.rayneo;

import android.content.Context;
import io.github.wayneshao.rayneo.ime.EmbeddedWebView;

/** Opt in only the login WebView, never the subtitle renderer. */
public final class LoginKeyboardWebView extends EmbeddedWebView {
    public LoginKeyboardWebView(Context context) { super(context, KeyboardBridge.host()); }
}
