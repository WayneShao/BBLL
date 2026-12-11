package com.xx.blbl.network;

import android.os.SystemClock;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import okhttp3.HttpUrl;

/**
 * Per-endpoint-group cooldown tracker for Bilibili risk control (HTTP 412/429,
 * -352 / -412 / -509 / -799 and challenge vouchers).
 *
 * <p>Short-circuited requests during an active cooldown never extend the cooldown
 * window. Once expired, only a single probe request is allowed until it completes.</p>
 *
 * <p>Each group carries a monotonic {@code generation}. Every event that changes the
 * cooldown state (a fresh block or a successful probe) increments it, so a permit
 * captured before that event can never clear or release the newer state. This is
 * what keeps a slow parallel request that started before a 412 from erasing the
 * cooldown established by the request that actually hit risk control.</p>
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
    /** Home recommendation stream; refreshed independently of the player. */
    public static final String GROUP_RECOMMEND = "recommend";
    /** Ranking lists; its own bucket so a feed block cannot stop category pages. */
    public static final String GROUP_RANKING = "ranking";
    /** Live stream URL resolution; separate so a list 412 cannot block opening a room. */
    public static final String GROUP_LIVE_PLAYURL = "live_playurl";
    /** Live danmaku token endpoint; separate so a list 412 cannot block the chat. */
    public static final String GROUP_LIVE_CHAT = "live_chat";
    /** Remaining live list/follow/area endpoints. */
    public static final String GROUP_LIVE_LIST = "live_list";
    /** Legacy alias kept for callers compiled against the single live group. */
    @Deprecated
    public static final String GROUP_LIVE = GROUP_LIVE_LIST;

    private static final long BASE_COOLDOWN_SEC = 30L;
    private static final long MIN_RETRY_AFTER_SEC = 5L;
    private static final long MAX_COOLDOWN_SEC = 180L;

    /**
     * Result of {@link #checkAndAcquire(String)}: the permit a caller must hand
     * back to {@link #recordSuccess(AcquireResult)} or
     * {@link #recordTransportFailure(AcquireResult)}.
     */
    public static final class AcquireResult {
        public final String group;
        public final long generation;
        public final boolean probe;
        public final boolean blocked;
        public final long retryAfterMs;

        AcquireResult(String group, long generation, boolean probe, boolean blocked,
                long retryAfterMs) {
            this.group = group;
            this.generation = generation;
            this.probe = probe;
            this.blocked = blocked;
            this.retryAfterMs = retryAfterMs;
        }

        /** {@code true} when the request may proceed upstream. */
        public boolean allowed() {
            return !blocked;
        }
    }

    private static final class GroupState {
        long blockedUntilMs;
        int consecutiveBlocks;
        boolean probeInFlight;
        long generation;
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
                || path.contains("/x/player/videoshot")
                || path.contains("/x/web-interface/nav")
                || path.contains("/x/v2/dm/")) {
            return null;
        }
        if (host.equals("api.live.bilibili.com")) {
            // The live host is split into three independent buckets: resolving a
            // stream URL, fetching the danmaku token and browsing lists must be
            // able to recover on their own. A 412 on the list must not stop a
            // room from opening, and a 412 while opening must not stop chat.
            if (path.contains("/xlive/web-room/v2/index/getroomplayinfo")
                    || path.contains("/room/v1/room/playurl")) {
                return GROUP_LIVE_PLAYURL;
            }
            if (path.contains("/xlive/web-room/v1/index/getdanmuinfo")) {
                return GROUP_LIVE_CHAT;
            }
            return GROUP_LIVE_LIST;
        }
        if (!host.equals("api.bilibili.com")) {
            return null;
        }
        if (path.contains("/index/top/feed/rcmd")) return GROUP_RECOMMEND;
        if (path.contains("/web-interface/ranking/v2")) return GROUP_RANKING;
        if (path.contains("/search/")) return GROUP_SEARCH;
        if (path.contains("/web-dynamic/")) return GROUP_DYNAMIC;
        if (path.contains("/x/space/bangumi/follow/")) return GROUP_FOLLOW;
        if (path.contains("/x/space/")) return GROUP_SPACE;
        if (path.contains("/x/v2/reply/")) return GROUP_COMMENTS;
        // WBI playurl and player/wbi/v2 have built-in immediate fallbacks to their
        // non-WBI counterparts (/x/player/playurl and /x/player/v2). Intercepting
        // -352/v_voucher here would abort Retrofit's onResponse fallback and lock
        // the plain endpoint for 30s+.
        if (path.contains("/x/player/wbi/playurl") || path.contains("/x/player/wbi/v2")) {
            return null;
        }
        if (path.contains("/playurl")) return GROUP_PLAYURL;
        if (path.contains("/x/player/v2")
                || path.contains("/view/conclusion/get")) {
            return GROUP_PLAYER_META;
        }
        return null;
    }

    /**
     * Checks whether a request in {@code group} may proceed and returns the
     * permit that must be passed back on completion.
     *
     * <p>During an active cooldown the result is blocked and carries the
     * remaining delay. Once the cooldown expires exactly one caller receives a
     * {@code probe} permit; every concurrent caller stays blocked until that
     * probe succeeds or fails.</p>
     */
    public synchronized AcquireResult checkAndAcquire(String group) {
        if (group == null) {
            return new AcquireResult(null, 0L, false, false, 0L);
        }
        GroupState st = states.get(group);
        if (st == null) {
            return new AcquireResult(group, 0L, false, false, 0L);
        }
        long now = clock.elapsedMs();
        if (now < st.blockedUntilMs) {
            return new AcquireResult(group, st.generation, false, true,
                    Math.max(1L, st.blockedUntilMs - now));
        }
        if (st.probeInFlight) {
            return new AcquireResult(group, st.generation, false, true, 1000L);
        }
        if (st.blockedUntilMs > 0L) {
            st.probeInFlight = true;
            return new AcquireResult(group, st.generation, true, false, 0L);
        }
        return new AcquireResult(group, st.generation, false, false, 0L);
    }

    /**
     * Legacy seconds-based gate. Prefer {@link #checkAndAcquire(String)} so the
     * returned permit can be validated against the current generation.
     *
     * @return {@code 0} when allowed to proceed, otherwise remaining cooldown seconds
     */
    public synchronized long checkBeforeRequest(String group) {
        AcquireResult result = checkAndAcquire(group);
        return result.blocked ? ceilSeconds(result.retryAfterMs) : 0L;
    }

    /**
     * Records an upstream risk-control rejection, starts or extends the cooldown
     * and returns its duration in seconds.
     */
    public synchronized long recordRiskControl(String group, long retryAfterSec) {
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
        st.generation++;
        return durationSec;
    }

    /** Legacy alias for {@link #recordRiskControl(String, long)}. */
    public synchronized long recordBlocked(String group, long retryAfterSec) {
        return recordRiskControl(group, retryAfterSec);
    }

    /**
     * Clears the cooldown only for the probe permit that belongs to the
     * current generation. A normal response that finished after a newer block
     * (its generation is stale) is ignored, and a non-probe permit never
     * clears an active cooldown.
     */
    public synchronized void recordSuccess(AcquireResult permit) {
        if (permit == null || permit.group == null || permit.blocked) return;
        GroupState st = states.get(permit.group);
        if (st == null) return;
        if (permit.generation != st.generation || !permit.probe) return;
        st.blockedUntilMs = 0L;
        st.consecutiveBlocks = 0;
        st.probeInFlight = false;
        st.generation++;
    }

    /** Clears cooldown and streak on a healthy upstream response. */
    public synchronized void recordSuccess(String group) {
        if (group == null) return;
        GroupState st = states.get(group);
        if (st == null) return;
        st.blockedUntilMs = 0L;
        st.consecutiveBlocks = 0;
        st.probeInFlight = false;
        st.generation++;
    }

    /**
     * Releases the probe lock after a transport error without resetting the
     * prior cooldown streak. Only the current probe permit may do so.
     */
    public synchronized void recordTransportFailure(AcquireResult permit) {
        if (permit == null || permit.group == null || permit.blocked) return;
        GroupState st = states.get(permit.group);
        if (st == null) return;
        if (permit.generation != st.generation || !permit.probe) return;
        st.probeInFlight = false;
    }

    /** Legacy release of the probe lock on a transient network error. */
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

    private static long ceilSeconds(long millis) {
        return Math.max(1L, (millis + 999L) / 1000L);
    }
}
