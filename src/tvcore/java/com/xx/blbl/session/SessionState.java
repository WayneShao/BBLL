package com.xx.blbl.session;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Process;
import com.xx.blbl.storage.DiskCache;
import java.io.File;
import java.util.HashMap;

/**
 * Process-wide session and playback state, plus the BBLL disk cache handle.
 *
 * <p>Direct port of the shipped {@code p020c5.d}. The shipped constructor
 * pulled the application from {@code AppController}; the canonical build
 * injects the Koin {@code androidContext} (the application) instead, so this
 * class has no {@code AppController} dependency. Pass an application context:
 * the instance keeps the reference and reads the cache directory and
 * preferences through it.</p>
 *
 * <p>Field names are part of the canonical UI contract: {@code com.xx.blbl.ui}
 * reads and writes {@code a..p} directly, and {@code com.xx.blbl.ui.m} calls
 * {@link #a()} after sign-out.</p>
 *
 * <p>Settings live in {@code SharedPreferences("BLBL", MODE_PRIVATE)}. Only the
 * constructor and {@link #a()} touch that file; the UI writes the same keys
 * itself, so this class must not cache or re-apply them elsewhere.</p>
 */
public final class SessionState {

    /** Signed in. Set by {@code com.xx.blbl.ui.m} after the profile request. */
    public boolean isSignedIn;

    /** VIP account. Set alongside {@link #a}. */
    public boolean isVip;

    /** Avatar URL. */
    public String avatarUrl;

    /** Display name. */
    public String nickname;

    /** User mid. */
    public long userMid;

    /** Level number. */
    public int userLevel;

    /** VIP label, e.g. "年度大会员". */
    public String vipLabel;

    /** Coin balance. */
    public float coinBalance;

    /** Default favourite folder id. */
    public long defaultFavoriteId;

    /** Current video width. */
    public int videoWidth = 1920;

    /** Current video height. */
    public int videoHeight = 1080;

    /** Continue-playing mode. */
    public int continuationPlayType;

    /** Shared legacy disk cache. */
    public final DiskCache diskCache;

    /** Image quality level; 1 is the shipped default. */
    public int imageQualityLevel;

    /** Show the video detail panel. */
    public boolean showVideoDetail;

    /** Simple key handling for the player. */
    public boolean simpleKeyPress;

    private final Context context;

    public SessionState(Context context) {
        this.context = context;
        this.avatarUrl = "";
        this.nickname = "";
        this.vipLabel = "";

        File cacheDir = new File(context.getCacheDir(), "BBLLCache");
        String key = cacheDir.getAbsolutePath() + "_" + Process.myPid();
        // Fully qualified because the field above is also named "c".
        HashMap<String, com.xx.blbl.storage.DiskCache> instances = com.xx.blbl.storage.DiskCache.instances;
        DiskCache cache = instances.get(key);
        if (cache == null) {
            cache = new DiskCache(cacheDir);
            instances.put(key, cache);
        }
        this.diskCache = cache;

        this.imageQualityLevel = 1;
        this.avatarUrl = readString(context, "avatar");
        this.nickname = readString(context, "nickname");
        SharedPreferences prefs = prefs(context);
        this.userMid = prefs.getLong("user_mid", 0L);
        this.userLevel = prefs.getInt("user_level", 0);
        this.vipLabel = readString(context, "user_vip");
        this.coinBalance = prefs.getFloat("coinMoney", 0.0f);
        this.defaultFavoriteId = prefs.getLong("defaultFavoriteId", 0L);
        this.continuationPlayType = prefs.getInt("continuationPlayType", 0);
        this.imageQualityLevel = prefs.getInt("imageQualityLevel", 1);
        this.showVideoDetail = prefs.getBoolean("showVideoDetail", false);
        this.simpleKeyPress = prefs.getBoolean("simpleKeyPress", false);
    }

    /**
     * Clears the in-memory session and the matching preferences.
     *
     * <p>Mirrors the shipped method, including the final
     * {@code putStringSet("cookies", null)} whose editor is never applied. The
     * caller ({@code com.xx.blbl.ui.m}) sends the "signOut" event itself.</p>
     */
    public final void clearSession() {
        this.avatarUrl = "";
        this.nickname = "";
        this.userMid = 0L;
        this.userLevel = 0;
        this.vipLabel = "";
        this.coinBalance = 0.0f;

        SharedPreferences prefs = prefs(this.context);
        prefs.edit().putLong("user_mid", 0L).apply();
        prefs.edit().putString("nickname", "").apply();
        prefs.edit().putString("avatar", "").apply();
        prefs.edit().putInt("user_level", 0).apply();
        prefs.edit().putString("user_vip", "").apply();
        prefs.edit().putStringSet("cookies", null);

        this.isSignedIn = false;
        this.isVip = false;
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("BLBL", Context.MODE_PRIVATE);
    }

    private static String readString(Context context, String key) {
        String value = prefs(context).getString(key, "");
        return value != null ? value : "";
    }
}
