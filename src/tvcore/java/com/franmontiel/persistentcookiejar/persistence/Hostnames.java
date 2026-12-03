package com.franmontiel.persistentcookiejar.persistence;

import java.net.IDN;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.Locale;

/**
 * Public-API port of the shipped {@code D2.e.o(String)} host canonicaliser (the
 * R8-renamed OkHttp 3.14 {@code HttpUrl.canonicalizeHost}).
 *
 * <p>Ships with the cookie codec because {@code SerializableCookie.readObject}
 * and the WebView login flow both rely on its exact semantics: bracketed IPv6 is
 * parsed into {@link InetAddress} form, host names are IDN-to-ASCII lower-cased,
 * and {@code null} is returned for empty, malformed or forbidden input. OkHttp
 * 4.12's {@code Cookie.Builder} accepts hosts this function rejects, so the
 * canonical form must be computed explicitly before building a {@code Cookie}.</p>
 */
public final class Hostnames {

    private Hostnames() {
    }

    /** Returns the canonical host, or {@code null} when it is not a valid host. */
    public static String canonicalizeHost(String host) {
        if (host.contains(":")) {
            InetAddress inetAddress;
            if (host.startsWith("[") && host.endsWith("]")) {
                inetAddress = decodeIpv6(host, 1, host.length() - 1);
            } else {
                inetAddress = decodeIpv6(host, 0, host.length());
            }
            if (inetAddress == null) {
                return null;
            }
            byte[] address = inetAddress.getAddress();
            if (address.length == 16) {
                return inet6AddressToAscii(address);
            }
            if (address.length == 4) {
                return inetAddress.getHostAddress();
            }
            throw new AssertionError("Invalid IPv6 address: '" + host + "'");
        }

        try {
            String result = IDN.toASCII(host).toLowerCase(Locale.US);
            if (result.isEmpty()) {
                return null;
            }
            for (int i = 0; i < result.length(); i++) {
                char c = result.charAt(i);
                if (c <= '\u001f' || c >= '\u007f' || " #%/:?@[\\]".indexOf(c) != -1) {
                    return null;
                }
            }
            return result;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** OkHttp 3.14 {@code decodeIpv6}. */
    private static InetAddress decodeIpv6(String input, int pos, int limit) {
        byte[] address = new byte[16];
        int b = 0;
        int compress = -1;
        int groupOffset = -1;

        for (int i = pos; i < limit; ) {
            if (b == address.length) {
                return null; // Too many groups.
            }

            // Read a delimiting ':' from the address, assuming it's a group separator.
            if (i + 2 <= limit && input.regionMatches(i, "::", 0, 2)) {
                // A '::' means zero-compression.
                if (compress != -1) {
                    return null; // Multiple '::'s.
                }
                b += 2;
                compress = b;
                if (i + 2 == limit) {
                    break; // Input ended with '::'.
                }
                i += 2;
            } else if (b != 0) {
                // Read a single ':' from the address, unless we're at the first byte.
                if (!input.regionMatches(i, ":", 0, 1)) {
                    if (input.regionMatches(i, ".", 0, 1)) {
                        // IPv4-embedded IPv6 addresses are the wild west.
                        if (!decodeIpv4Suffix(input, groupOffset, limit, address, b - 2)) {
                            return null;
                        }
                        b += 2;
                        break;
                    }
                    return null;
                }
                i++;
            }

            // Read a value and store it in the address. Do this in a weird loop + if
            // statement so we can detect the end of the input.
            int value = 0;
            groupOffset = i;
            for (; i < limit; i++) {
                int hexDigit = decodeHexDigit(input.charAt(i));
                if (hexDigit == -1) {
                    break;
                }
                value = (value << 4) + hexDigit;
            }
            int groupLength = i - groupOffset;
            if (groupLength == 0 || groupLength > 4) {
                return null; // Value is too long or too short.
            }

            address[b++] = (byte) ((value >>> 8) & 0xff);
            address[b++] = (byte) (value & 0xff);
        }

        // Were we expecting more data?
        if (b != address.length) {
            if (compress == -1) {
                return null; // No compression.
            }
            System.arraycopy(address, compress, address, address.length - (b - compress), b - compress);
            Arrays.fill(address, compress, compress + (address.length - b), (byte) 0);
        }

        try {
            return InetAddress.getByAddress(address);
        } catch (UnknownHostException e) {
            throw new AssertionError();
        }
    }

    /** OkHttp 3.14 {@code decodeIpv4Suffix}. */
    private static boolean decodeIpv4Suffix(
            String input, int pos, int limit, byte[] address, int addressOffset) {
        int b = addressOffset;

        for (int i = pos; i < limit; ) {
            if (b == address.length) {
                return false; // Too many groups.
            }

            // Read a delimiter.
            if (b != addressOffset) {
                if (input.charAt(i) != '.') {
                    return false; // Wrong delimiter.
                }
                i++;
            }

            // Read 1 or more digits for the group value.
            int value = 0;
            int groupOffset = i;
            for (; i < limit; i++) {
                char c = input.charAt(i);
                if (c < '0' || c > '9') {
                    break;
                }
                if (value == 0 && i != groupOffset) {
                    return false; // Do not allow leading zeros.
                }
                value = value * 10 + c - '0';
                if (value > 255) {
                    return false; // Value is too long.
                }
            }
            int groupLength = i - groupOffset;
            if (groupLength == 0) {
                return false; // Too short.
            }

            // Store the group byte.
            address[b++] = (byte) value;
        }

        // We must have caught all 4 groups.
        return b == addressOffset + 4;
    }

    /** OkHttp 3.14 {@code inet6AddressToAscii}. */
    private static String inet6AddressToAscii(byte[] address) {
        // Go through the address looking for the longest run of 0s. Each group is 2-bytes.
        int longestRunOffset = -1;
        int longestRunLength = 0;
        for (int i = 0; i < address.length; i += 2) {
            int currentRunOffset = i;
            while (i < 16 && address[i] == 0 && address[i + 1] == 0) {
                i += 2;
            }
            int currentRunLength = i - currentRunOffset;
            if (currentRunLength > longestRunLength && currentRunLength >= 4) {
                longestRunOffset = currentRunOffset;
                longestRunLength = currentRunLength;
            }
        }

        // Emit each 2-byte group in hex, separating groups with a colon.
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < address.length; ) {
            if (i == longestRunOffset) {
                result.append(':');
                i += longestRunLength;
                if (i == 16) {
                    result.append(':');
                }
            } else {
                if (i > 0) {
                    result.append(':');
                }
                int group = (address[i + 1] & 0xff) | ((address[i] & 0xff) << 8);
                result.append(Integer.toHexString(group));
                i += 2;
            }
        }
        return result.toString();
    }

    /** OkHttp 3.14 {@code decodeHexDigit}. */
    private static int decodeHexDigit(char c) {
        if (c >= '0' && c <= '9') {
            return c - '0';
        }
        if (c >= 'a' && c <= 'f') {
            return c - 'a' + 10;
        }
        if (c >= 'A' && c <= 'F') {
            return c - 'A' + 10;
        }
        return -1;
    }
}
