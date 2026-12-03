package com.franmontiel.persistentcookiejar.persistence;

import android.content.SharedPreferences;
import com.xx.blbl.AppController;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import okhttp3.Cookie;

/**
 * SharedPreferences-backed persistor ported from the shipped {@code C5.k}.
 *
 * <p>Shipped source lived in the obfuscated {@code C5.k} class and only exposed
 * {@code loadAll()}; this port keeps the public preference field because the
 * WebView login flow writes cookies through it.</p>
 */
public final class SharedPrefsCookiePersistor implements CookiePersistor {

    /** Shipped {@code C5.k} preference file name. */
    public static final String COOKIE_PERSISTENCE = "CookiePersistence";

    /** Shipped field {@code C5.k.a}; {@code ui/fragment/user/c.java} edits it directly. */
    public final SharedPreferences sharedPreferences;

    public SharedPrefsCookiePersistor(AppController context) {
        this.sharedPreferences = context.getSharedPreferences(COOKIE_PERSISTENCE, 0);
    }

    /** Shipped {@code C5.k.a()}: decode every stored value, skipping failures. */
    public final List<Cookie> loadAll() {
        Map<String, ?> all = this.sharedPreferences.getAll();
        ArrayList<Cookie> cookies = new ArrayList<>(all.size());
        for (Map.Entry<String, ?> entry : all.entrySet()) {
            String encoded = (String) entry.getValue();
            Cookie cookie = new SerializableCookie().decode(encoded);
            if (cookie != null) {
                cookies.add(cookie);
            }
        }
        return cookies;
    }
}
