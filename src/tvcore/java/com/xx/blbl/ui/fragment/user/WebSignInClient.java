package com.xx.blbl.ui.fragment.user;

import android.content.Context;
import android.content.SharedPreferences;
import android.webkit.CookieManager;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import com.franmontiel.persistentcookiejar.PersistentCookieJar;
import com.franmontiel.persistentcookiejar.persistence.Hostnames;
import com.franmontiel.persistentcookiejar.persistence.SerializableCookie;
import com.xx.blbl.network.NetworkManager;
import com.xx.blbl.ui.MainActivity;
import java.util.ArrayList;
import java.util.List;
import okhttp3.Cookie;
import org.greenrobot.eventbus.EventBus;

/* JADX INFO: loaded from: classes.dex */
public final class WebSignInClient extends WebViewClient {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ WebSignInFragment fragment;

    public WebSignInClient(WebSignInFragment dVar) {
        this.fragment = dVar;
    }

    /**
     * Kotlin {@code CharSequence.split(delimiter)} with {@code limit = 0}: unlike
     * {@link String#split(String)}, trailing empty strings are kept: {@code "c="}
     * yields {@code ["c", ""]} and therefore still writes an empty cookie value.
     */
    private static List<String> split(String input, String delimiter) {
        List<String> result = new ArrayList<>();
        int start = 0;
        while (true) {
            int index = input.indexOf(delimiter, start);
            if (index < 0) {
                result.add(input.substring(start));
                return result;
            }
            result.add(input.substring(start, index));
            start = index + delimiter.length();
        }
    }

    /** Kotlin {@code CharSequence.trim()} semantics. */
    private static String trim(String str) {
        int end = str.length() - 1;
        int start = 0;
        boolean fromEnd = false;
        while (start <= end) {
            char ch = str.charAt(fromEnd ? end : start);
            boolean whitespace = Character.isWhitespace(ch) || Character.isSpaceChar(ch);
            if (fromEnd) {
                if (!whitespace) {
                    break;
                }
                end--;
            } else if (whitespace) {
                start++;
            } else {
                fromEnd = true;
            }
        }
        return str.substring(start, end + 1);
    }

    @Override // android.webkit.WebViewClient
    public final void onPageFinished(WebView webView, String str) {
        boolean signedIn;
        String cookieString = CookieManager.getInstance().getCookie(str);
        if (cookieString != null) {
            WebSignInFragment dVar = this.fragment;
            NetworkManager networkManager = dVar.networkManager.getValue();
            SharedPreferences.Editor editor = networkManager.getCookiePersistor().sharedPreferences.edit();
            List<String> cookies = split(cookieString, ";");
            if (cookies.isEmpty()) {
                signedIn = false;
            } else {
                boolean foundBiliJct = false;
                for (String cookiePart : cookies) {
                    List<String> pair = split(cookiePart, "=");
                    if (!pair.isEmpty() && pair.size() > 1) {
                        String name = pair.get(0).replace(" ", "");
                        if (name.equals("bili_jct")) {
                            foundBiliJct = true;
                        }
                        String value = pair.get(1);
                        // The shipped bytecode had Cookie.Builder.build() inlined at
                        // the call site, so its validation survives here verbatim and
                        // in the same order: domain, path, name, value.
                        String domain = Hostnames.canonicalizeHost("bilibili.com");
                        if (domain == null) {
                            throw new IllegalArgumentException("unexpected domain: bilibili.com");
                        }
                        // "/".startsWith("/") is the shipped constant-folded check;
                        // kept so the guard order matches the dex exactly.
                        if (!"/".startsWith("/")) {
                            throw new IllegalArgumentException("path must start with '/'");
                        }
                        if (!trim(name).equals(name)) {
                            throw new IllegalArgumentException("name is not trimmed");
                        }
                        if (!trim(value).equals(value)) {
                            throw new IllegalArgumentException("value is not trimmed");
                        }
                        // Shipped private ctor equivalent:
                        // Cookie(name, value, 253402300799999L, "bilibili.com", "/",
                        //        false, true, false, false)
                        // i.e. a session cookie (persistent = false) that is httpOnly
                        // and not host-only. The builder's defaults supply exactly
                        // that: no expiresAt() call, so persistent stays false.
                        Cookie cookie = new Cookie.Builder()
                                .name(name)
                                .value(value)
                                .domain(domain)
                                .path("/")
                                .httpOnly()
                                .build();
                        editor.putString(PersistentCookieJar.token(cookie),
                                new SerializableCookie().encode(cookie));
                    }
                }
                signedIn = foundBiliJct;
            }
            editor.commit();
            if (signedIn) {
                networkManager.loadCookie();
                EventBus.getDefault().post("signIn");
                if (dVar.getContext() instanceof MainActivity) {
                    Context context = dVar.getContext();
                    ((MainActivity) context).onBackPressed();
                }
            }
        }
        super.onPageFinished(webView, str);
    }
}
