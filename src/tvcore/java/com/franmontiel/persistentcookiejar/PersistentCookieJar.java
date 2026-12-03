package com.franmontiel.persistentcookiejar;

import android.content.SharedPreferences;
import com.franmontiel.persistentcookiejar.cache.SetCookieCache;
import com.franmontiel.persistentcookiejar.persistence.SerializableCookie;
import com.franmontiel.persistentcookiejar.persistence.SharedPrefsCookiePersistor;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import okhttp3.Cookie;
import okhttp3.HttpUrl;

/**
 * Port of the shipped {@code com.franmontiel.persistentcookiejar.PersistentCookieJar}.
 *
 * <p>Behaviour that differs from the upstream library and must be preserved:</p>
 * <ul>
 *   <li>{@link #loadForRequest(HttpUrl)} returns only the {@code SESSDATA}
 *       cookie, even when several cookies match the URL.</li>
 *   <li>Expired cookies are dropped from the in-memory cache but their persisted
 *       entries are not removed: the shipped dex contains that removal block as
 *       unreachable code after the method's single {@code return}.</li>
 *   <li>Only {@link Cookie#persistent()} cookies are written back to
 *       SharedPreferences, keyed by {@link #token(Cookie)}.</li>
 * </ul>
 *
 * <p>The shipped fields were {@code b} / {@code c}; they are renamed here and
 * assigned by {@link com.xx.blbl.network.NetworkManager} exactly as before.</p>
 */
public class PersistentCookieJar implements ClearableCookieJar {

    public SetCookieCache cookieCache;

    public SharedPrefsCookiePersistor cookiePersistor;

    @Override
    public final synchronized List<Cookie> loadForRequest(HttpUrl url) {
        ArrayList<Cookie> matching = new ArrayList<>();
        Iterator<Cookie> iterator = this.cookieCache.iterator();
        while (iterator.hasNext()) {
            Cookie cookie = iterator.next();
            if (cookie.expiresAt() < System.currentTimeMillis()) {
                iterator.remove();
            } else if (cookie.matches(url)) {
                matching.add(cookie);
            }
        }
        ArrayList<Cookie> sessionData = new ArrayList<>();
        while (!matching.isEmpty()) {
            Cookie cookie = matching.get(0);
            if (cookie.name().equals("SESSDATA")) {
                sessionData.add(cookie);
            }
            matching.remove(0);
        }
        return sessionData;
    }

    @Override
    public final synchronized void saveFromResponse(HttpUrl url, List<Cookie> cookies) {
        this.cookieCache.addAll(cookies);
        ArrayList<Cookie> persistent = new ArrayList<>();
        for (Cookie cookie : cookies) {
            if (cookie.persistent()) {
                persistent.add(cookie);
            }
        }
        SharedPreferences.Editor editor = this.cookiePersistor.sharedPreferences.edit();
        for (Cookie cookie : persistent) {
            editor.putString(token(cookie), new SerializableCookie().encode(cookie));
        }
        editor.commit();
    }

    /** Shipped {@code r2.g.c(Cookie)}: preference key for a cookie. */
    public static String token(Cookie cookie) {
        return (cookie.secure() ? "https" : "http")
                + "://"
                + cookie.domain()
                + cookie.path()
                + '|'
                + cookie.name();
    }
}
