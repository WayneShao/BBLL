package com.franmontiel.persistentcookiejar.cache;

import okhttp3.Cookie;

/**
 * Shipped marker interface: the dex only kept {@code Iterable<Cookie>}.
 *
 * <p>The upstream library declares {@code addAll(List)} / {@code clear()}, but
 * R8 devirtualised them into {@link SetCookieCache} and the shipped interface
 * kept only the {@link Iterable} supertype, so this port reproduces that shape.</p>
 */
public interface CookieCache extends Iterable<Cookie> {
}
