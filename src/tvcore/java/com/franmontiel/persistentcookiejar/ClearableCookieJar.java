package com.franmontiel.persistentcookiejar;

import okhttp3.CookieJar;

/**
 * Shipped marker interface: the dex kept only the {@link CookieJar} supertype
 * (the {@code clear()} / {@code clearSession()} members were devirtualised).
 */
public interface ClearableCookieJar extends CookieJar {
}
