package com.franmontiel.persistentcookiejar.cache;

import okhttp3.Cookie;

/**
 * Cookie identity used by {@link SetCookieCache}: two cookies are "the same"
 * when name, domain, path, secure and hostOnly agree (value / expiry ignored).
 *
 * <p>Package private, exactly like the shipped {@code
 * com.franmontiel.persistentcookiejar.cache.IdentifiableCookie}.</p>
 */
final class IdentifiableCookie {

    final Cookie cookie;

    IdentifiableCookie(Cookie cookie) {
        this.cookie = cookie;
    }

    @Override
    public boolean equals(Object obj) {
        if (!(obj instanceof IdentifiableCookie)) {
            return false;
        }
        Cookie other = ((IdentifiableCookie) obj).cookie;
        Cookie self = this.cookie;
        return other.name().equals(self.name())
                && other.domain().equals(self.domain())
                && other.path().equals(self.path())
                && other.secure() == self.secure()
                && other.hostOnly() == self.hostOnly();
    }

    @Override
    public int hashCode() {
        Cookie c = this.cookie;
        // Shipped bytecode (androidx ... a.j(str, seed, 31) == (str.hashCode() + seed) * 31).
        int hash = (c.name().hashCode() + 527) * 31;
        hash = (c.domain().hashCode() + hash) * 31;
        hash = (c.path().hashCode() + hash) * 31;
        hash = (hash + (c.secure() ? 0 : 1)) * 31;
        return hash + (c.hostOnly() ? 0 : 1);
    }
}
