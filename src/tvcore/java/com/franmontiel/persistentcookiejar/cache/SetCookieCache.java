package com.franmontiel.persistentcookiejar.cache;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import okhttp3.Cookie;

/**
 * In-memory cookie set ported from the shipped
 * {@code com.franmontiel.persistentcookiejar.cache.SetCookieCache}.
 *
 * <p>Replacing a cookie keeps the newly added instance at the end of the
 * iteration order, because the shipped code removes the old wrapper and then
 * adds the new one to the same {@link HashSet}.</p>
 */
public class SetCookieCache implements CookieCache {

    private final HashSet<IdentifiableCookie> cookies = new HashSet<>();

    /**
     * Shipped {@code SetCookieCache.b(List)}: wrap every cookie in an identity
     * wrapper, then replace equal entries one by one.
     */
    public final void addAll(List<Cookie> cookies) {
        ArrayList<IdentifiableCookie> wrapped = new ArrayList<>(cookies.size());
        for (Cookie cookie : cookies) {
            wrapped.add(new IdentifiableCookie(cookie));
        }
        for (IdentifiableCookie cookie : wrapped) {
            this.cookies.remove(cookie);
            this.cookies.add(cookie);
        }
    }

    @Override
    public final Iterator<Cookie> iterator() {
        SetCookieCacheIterator iterator = new SetCookieCacheIterator();
        iterator.delegate = this.cookies.iterator();
        return iterator;
    }

    /** Shipped {@code SetCookieCache$SetCookieCacheIterator} (non-static inner). */
    public class SetCookieCacheIterator implements Iterator<Cookie> {

        Iterator<IdentifiableCookie> delegate;

        @Override
        public final boolean hasNext() {
            return this.delegate.hasNext();
        }

        @Override
        public final Cookie next() {
            return this.delegate.next().cookie;
        }

        @Override
        public final void remove() {
            this.delegate.remove();
        }
    }
}
