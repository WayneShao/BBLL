package com.franmontiel.persistentcookiejar.persistence;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import okhttp3.Cookie;

/**
 * Java-serialisation codec ported from the shipped
 * {@code com.franmontiel.persistentcookiejar.persistence.SerializableCookie}.
 *
 * <p>The persisted format is the {@link ObjectOutputStream} field order written by
 * {@link #writeObject(ObjectOutputStream)}; do not reorder it. The binary class
 * identity matters: old records on disk were produced by this exact class name
 * and {@link #serialVersionUID}, and are stored as a lower-case hex string of the
 * serialised bytes.</p>
 */
public class SerializableCookie implements Serializable {

    private static final long NON_VALID_EXPIRES_AT = -1L;
    private static final String TAG = "SerializableCookie";
    private static final long serialVersionUID = -8594045714036645534L;

    /** OkHttp's sentinel for "session cookie, no expiry". */
    private static final long MAX_DATE = 253402300799999L;

    private transient Cookie cookie;

    private static String byteArrayToHexString(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            int i = b & 255;
            if (i < 16) {
                sb.append('0');
            }
            sb.append(Integer.toHexString(i));
        }
        return sb.toString();
    }

    private static byte[] hexStringToByteArray(String str) {
        int length = str.length();
        byte[] bytes = new byte[length / 2];
        for (int i = 0; i < length; i += 2) {
            bytes[i / 2] = (byte) (Character.digit(str.charAt(i + 1), 16)
                    + (Character.digit(str.charAt(i), 16) << 4));
        }
        return bytes;
    }

    /** Kotlin {@code CharSequence.trim()} semantics (Character.isWhitespace || isSpaceChar). */
    private static String trim(String str) {
        int end = str.length() - 1;
        int start = 0;
        boolean fromEnd = false;
        while (start <= end) {
            char c = str.charAt(fromEnd ? end : start);
            boolean whitespace = Character.isWhitespace(c) || Character.isSpaceChar(c);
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

    @SuppressWarnings("unused")
    private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
        String name = (String) in.readObject();
        if (!trim(name).equals(name)) {
            throw new IllegalArgumentException("name is not trimmed");
        }
        String value = (String) in.readObject();
        if (!trim(value).equals(value)) {
            throw new IllegalArgumentException("value is not trimmed");
        }

        // Shipped layout: a stored expiry of -1 means "session cookie"; otherwise the
        // record is persistent and the value is clamped (<0 -> Long.MIN_VALUE,
        // > MAX_DATE -> MAX_DATE).
        long expiresAt = in.readLong();
        boolean persistent;
        if (expiresAt != NON_VALID_EXPIRES_AT) {
            if (expiresAt <= 0) {
                expiresAt = Long.MIN_VALUE;
            }
            if (expiresAt > MAX_DATE) {
                expiresAt = MAX_DATE;
            }
            persistent = true;
        } else {
            expiresAt = MAX_DATE;
            persistent = false;
        }

        String domain = (String) in.readObject();
        String canonicalDomain = Hostnames.canonicalizeHost(domain);
        if (canonicalDomain == null) {
            throw new IllegalArgumentException("unexpected domain: ".concat(domain));
        }

        String path = (String) in.readObject();
        if (path == null) {
            throw new NullPointerException("path");
        }
        if (!path.startsWith("/")) {
            throw new IllegalArgumentException("path must start with '/'");
        }

        boolean secure = in.readBoolean();
        boolean httpOnly = in.readBoolean();
        boolean hostOnly = in.readBoolean();
        if (hostOnly) {
            // Shipped code canonicalises the raw domain a second time here.
            String hostOnlyDomain = Hostnames.canonicalizeHost(domain);
            if (hostOnlyDomain == null) {
                throw new IllegalArgumentException("unexpected domain: ".concat(domain));
            }
            canonicalDomain = hostOnlyDomain;
        }

        // Public-API equivalent of the shipped private constructor
        // Cookie(name, value, expiresAt, domain, path, secure, httpOnly, persistent,
        // hostOnly). Cookie.Builder derives `persistent` from `expiresAt`, so the
        // session case must leave the default expiry in place.
        Cookie.Builder builder = new Cookie.Builder()
                .name(name)
                .value(value)
                .path(path);
        if (hostOnly) {
            builder.hostOnlyDomain(canonicalDomain);
        } else {
            builder.domain(canonicalDomain);
        }
        if (persistent) {
            builder.expiresAt(expiresAt);
        }
        if (secure) {
            builder.secure();
        }
        if (httpOnly) {
            builder.httpOnly();
        }
        this.cookie = builder.build();
    }

    @SuppressWarnings("unused")
    private void writeObject(ObjectOutputStream out) throws IOException {
        out.writeObject(this.cookie.name());
        out.writeObject(this.cookie.value());
        out.writeLong(this.cookie.persistent() ? this.cookie.expiresAt() : NON_VALID_EXPIRES_AT);
        out.writeObject(this.cookie.domain());
        out.writeObject(this.cookie.path());
        out.writeBoolean(this.cookie.secure());
        out.writeBoolean(this.cookie.httpOnly());
        out.writeBoolean(this.cookie.hostOnly());
    }

    /** Returns {@code null} when the stored bytes cannot be decoded. */
    public Cookie decode(String str) {
        ByteArrayInputStream bytes = new ByteArrayInputStream(hexStringToByteArray(str));
        Cookie decoded = null;
        ObjectInputStream in = null;
        try {
            in = new ObjectInputStream(bytes);
            decoded = ((SerializableCookie) in.readObject()).cookie;
        } catch (IOException ignored) {
            return decoded;
        } catch (ClassNotFoundException ignored) {
            return decoded;
        } catch (RuntimeException e) {
            throw e;
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (IOException ignored) {
                    // Shipped closeQuietly behaviour.
                }
            }
        }
        return decoded;
    }

    /**
     * Returns {@code null} when the cookie cannot be serialised.
     *
     * <p>The shipped code closes the {@link ObjectOutputStream} before reading the
     * accumulated bytes; keep that order, otherwise the trailing stream footer is
     * missing from the stored string.</p>
     */
    public String encode(Cookie cookie) {
        this.cookie = cookie;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ObjectOutputStream out = null;
        try {
            out = new ObjectOutputStream(bytes);
            out.writeObject(this);
        } catch (IOException ignored) {
            return null;
        } finally {
            if (out != null) {
                try {
                    out.close();
                } catch (IOException ignored) {
                    // Shipped closeQuietly behaviour.
                }
            }
        }
        return byteArrayToHexString(bytes.toByteArray());
    }
}
