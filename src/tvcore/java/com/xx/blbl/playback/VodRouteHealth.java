package com.xx.blbl.playback;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure-JVM per-network record of CDN route pairs that failed to deliver.
 *
 * <p>A route pair is the (video host, audio host) combination actually opened
 * by the media stack. After a mirror/quality switch delivers sustained playback
 * on a different pair, the old pair is penalized for {@link #PENALTY_TTL_MS} so
 * later candidate ordering can put a known-good pair first while keeping every
 * original (signed) URL.</p>
 *
 * <p>All state is scoped by the current network key; an empty key disables the
 * mechanism entirely.</p>
 */
public final class VodRouteHealth {

    public static final long PENALTY_TTL_MS = 60_000L;
    public static final int MAX_ENTRIES = 32;
    public static final long CONFIRM_PLAYBACK_MS = 4_000L;

    /** Injectable clock for deterministic tests. */
    public interface Clock {
        long nowMs();
    }

    private static final class Key {
        final String networkKey;
        final String videoHost;
        final String audioHost;

        Key(String networkKey, String videoHost, String audioHost) {
            this.networkKey = networkKey;
            this.videoHost = videoHost;
            this.audioHost = audioHost;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof Key)) {
                return false;
            }
            Key key = (Key) other;
            return this.networkKey.equals(key.networkKey)
                    && this.videoHost.equals(key.videoHost)
                    && this.audioHost.equals(key.audioHost);
        }

        @Override
        public int hashCode() {
            int result = this.networkKey.hashCode();
            result = 31 * result + this.videoHost.hashCode();
            result = 31 * result + this.audioHost.hashCode();
            return result;
        }
    }

    private final Clock clock;
    /** Insertion order is the eviction order; 60s TTL keeps it small anyway. */
    private final LinkedHashMap<Key, Long> failed = new LinkedHashMap<>();

    public VodRouteHealth() {
        this((Clock) null);
    }

    public VodRouteHealth(Clock clock) {
        this.clock = clock != null ? clock : () -> System.currentTimeMillis();
    }

    /** Best-effort host extraction; never throws on malformed input. */
    public static String hostOf(String url) {
        if (url == null || url.isEmpty()) {
            return "";
        }
        int schemeEnd = url.indexOf("://");
        int start = schemeEnd >= 0 ? schemeEnd + 3 : 0;
        if (start >= url.length()) {
            return "";
        }
        int end = url.length();
        for (int i = start; i < url.length(); i++) {
            char c = url.charAt(i);
            if (c == '/' || c == '?' || c == '#') {
                end = i;
                break;
            }
        }
        String authority = url.substring(start, end);
        int at = authority.lastIndexOf('@');
        if (at >= 0) {
            authority = authority.substring(at + 1);
        }
        int colon = authority.lastIndexOf(':');
        if (colon > 0) {
            authority = authority.substring(0, colon);
        }
        return authority.toLowerCase(java.util.Locale.ROOT);
    }

    /** True once any pair was penalized for this network (and not expired). */
    public synchronized boolean hasObservations(String networkKey) {
        if (networkKey == null || networkKey.isEmpty()) {
            return false;
        }
        pruneExpired();
        for (Key key : this.failed.keySet()) {
            if (key.networkKey.equals(networkKey)) {
                return true;
            }
        }
        return false;
    }

    public synchronized boolean isPenalized(String networkKey, String videoUrl, String audioUrl) {
        if (networkKey == null || networkKey.isEmpty()) {
            return false;
        }
        pruneExpired();
        return this.failed.containsKey(
                new Key(networkKey, hostOf(videoUrl), hostOf(audioUrl)));
    }

    /**
     * Records that a different route pair delivered sustained playback after
     * {@code from} failed: clears any penalty on {@code to}, then penalizes
     * {@code from} for {@link #PENALTY_TTL_MS}.
     */
    public synchronized void recordRecovered(String networkKey,
            String fromVideoUrl, String fromAudioUrl,
            String toVideoUrl, String toAudioUrl) {
        if (networkKey == null || networkKey.isEmpty()) {
            return;
        }
        Key from = new Key(networkKey, hostOf(fromVideoUrl), hostOf(fromAudioUrl));
        Key to = new Key(networkKey, hostOf(toVideoUrl), hostOf(toAudioUrl));
        if (from.equals(to)) {
            return;
        }
        this.failed.remove(to);
        this.failed.remove(from);
        evictIfNeeded();
        this.failed.put(from, this.clock.nowMs() + PENALTY_TTL_MS);
    }

    /**
     * Returns a copy of {@code candidates} with the first non-penalized
     * (candidate host, peer host) pair rotated to the front. Order of all other
     * entries and every original URL is preserved.
     */
    public synchronized List<String> orderCandidates(String networkKey,
            List<String> candidates, String peerUrl) {
        if (candidates == null || candidates.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> ordered = new ArrayList<>(candidates);
        if (networkKey == null || networkKey.isEmpty() || ordered.size() <= 1) {
            return ordered;
        }
        pruneExpired();
        if (this.failed.isEmpty()) {
            return ordered;
        }
        String peerHost = hostOf(peerUrl);
        for (int i = 0; i < ordered.size(); i++) {
            String host = hostOf(ordered.get(i));
            if (!this.failed.containsKey(new Key(networkKey, host, peerHost))) {
                if (i > 0) {
                    ordered.add(0, ordered.remove(i));
                }
                return ordered;
            }
        }
        return ordered;
    }

    /** Drops every observation. */
    public synchronized void clear() {
        this.failed.clear();
    }

    /** Visible for tests. */
    public synchronized int size() {
        pruneExpired();
        return this.failed.size();
    }

    private void pruneExpired() {
        long now = this.clock.nowMs();
        Iterator<Map.Entry<Key, Long>> iterator = this.failed.entrySet().iterator();
        while (iterator.hasNext()) {
            if (now >= iterator.next().getValue()) {
                iterator.remove();
            }
        }
    }

    private void evictIfNeeded() {
        while (this.failed.size() >= MAX_ENTRIES) {
            Iterator<Key> iterator = this.failed.keySet().iterator();
            if (!iterator.hasNext()) {
                break;
            }
            iterator.next();
            iterator.remove();
        }
    }
}
