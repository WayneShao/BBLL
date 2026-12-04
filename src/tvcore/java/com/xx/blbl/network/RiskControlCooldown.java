package com.xx.blbl.network;

import android.os.SystemClock;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import okhttp3.HttpUrl;

/**
 * Per-endpoint-group cooldown tracker for Bilibili risk control (-352 / -412 / HTTP 412).
 *
 * <p>Short-circuited requests during an active cooldown never extend the cooldown
 * window. Once expired, only a single probe request is allowed until it completes.</p>
 */
public final class RiskControlCooldown {

    public interface Clock {
        long elapsedMs();
    }

    public static final String GROUP_SEARCH = "search";
    public static final String GROUP_DYNAMIC = "dynamic";
    public static final String GROUP_SPACE = "space";
    public static final String GROUP_FOLLOW = "follow";
    public static final String GROUP_COMMENTS = "comments";
    public static final String GROUP_PLAYER_META = "player_meta";
    public static final String GROUP_PLAYURL = "playurl";
    public static final String GROUP_LIVE = "live";

    private static final long BASE_COOLDOWN_SEC = 30L;
    private static final long MIN_RETRY_AFTER_SEC = 5L;
    private static final long MAX_COOLDOWN_SEC = 180L;

    private static final class GroupState {
        long blockedUntilMs;
        int consecutiveBlocks;
        boolean probeInFlight;
    }

    private final Clock clock;
    private final Map<String, GroupState> states = new HashMap<>();

    public RiskControlCooldown() {
        this(SystemClock::elapsedRealtime);
    }

    public RiskControlCooldown(Clock clock) {
        this.clock = clock;
    }

    /** Maps a request URL to a logical risk-control group, or {@code null} if exempt. */
    public static String classifyGroup(HttpUrl url) {
        if (url == null) return null;
        String host = url.host().toLowerCase(Locale.US);
        String path = url.encodedPath().toLowerCase(Locale.US);

        // Exempt login, passport, media CDNs, static assets, PBP, videoshot
        if (host.contains("passport.bilibili.com")
                || host.contains("bilivideo.com")
                || host.contains("bilivideo.cn")
                || host.contains("hdslb.com")
                || host.contains("bsbsb.top")
                || path.contains("/x/player/videoshot")
                || path.contains("/x/web-interface/nav")
                || path.contains("/x/v2/dm/")) {
            return null;
        }
        if (host.equals("api.live.bilibili.com")) {
            return GROUP_LIVE;
        }
        if (!host.equals("api.bilibili.com")) {
            return null;
        }
        if (path.contains("/search/")) return GROUP_SEARCH;
        if (path.contains("/web-dynamic/")) return GROUP_DYNAMIC;
        if (path.contains("/x/space/bangumi/follow/")) return GROUP_FOLLOW;
        if (path.contains("/x/space/")) return GROUP_SPACE;
        if (path.contains("/x/v2/reply/")) return GROUP_COMMENTS;
        if (path.contains("/playurl")) return GROUP_PLAYURL;
        if (path.contains("/x/player/v2")
                || path.contains("/x/player/wbi/v2")
                || path.contains("/view/conclusion/get")) {
            return GROUP_PLAYER_META;
        }
        return null;
    }

    /**
     * Checks whether a request in {@code group} may proceed.
     *
     * @return {@code 0} when allowed to proceed, otherwise remaining cooldown seconds
     */
    public synchronized long checkBeforeRequest(String group) {
        if (group == null) return 0L;
        GroupState st = states.get(group);
        if (st == null) return 0L;
        long now = clock.elapsedMs();
        if (now < st.blockedUntilMs) {
            return Math.max(1L, (st.blockedUntilMs - now + 999L) / 1000L);
        }
        if (st.probeInFlight) {
            return 1L;
        }
        if (st.blockedUntilMs > 0L) {
            st.probeInFlight = true;
        }
        return 0L;
    }

    /** Records an actual upstream risk-control rejection and returns cooldown seconds. */
    public synchronized long recordBlocked(String group, long retryAfterSec) {
        if (group == null) return BASE_COOLDOWN_SEC;
        GroupState st = states.get(group);
        if (st == null) {
            st = new GroupState();
            states.put(group, st);
        }
        st.probeInFlight = false;
        st.consecutiveBlocks++;
        long durationSec;
        if (retryAfterSec > 0L) {
            durationSec = Math.max(MIN_RETRY_AFTER_SEC, Math.min(MAX_COOLDOWN_SEC, retryAfterSec));
        } else {
            long exp = BASE_COOLDOWN_SEC << Math.min(3, st.consecutiveBlocks - 1);
            durationSec = Math.min(MAX_COOLDOWN_SEC, exp);
        }
        st.blockedUntilMs = clock.elapsedMs() + durationSec * 1000L;
        return durationSec;
    }

    /** Clears cooldown and streak on a healthy upstream response. */
    public synchronized void recordSuccess(String group) {
        if (group == null) return;
        states.remove(group);
    }

    /** Releases probe lock on transient network error without resetting prior cooldown streak. */
    public synchronized void recordTransportError(String group) {
        if (group == null) return;
        GroupState st = states.get(group);
        if (st != null) {
            st.probeInFlight = false;
        }
    }

    public synchronized void clearAll() {
        states.clear();
    }
}
