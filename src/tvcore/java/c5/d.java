package c5;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Process;
import com.xx.blbl.storage.c;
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
public final class d {

    /** Signed in. Set by {@code com.xx.blbl.ui.m} after the profile request. */
    public boolean a;

    /** VIP account. Set alongside {@link #a}. */
    public boolean b;

    /** Avatar URL. */
    public String c;

    /** Display name. */
    public String d;

    /** User mid. */
    public long e;

    /** Level number. */
    public int f;

    /** VIP label, e.g. "年度大会员". */
    public String g;

    /** Coin balance. */
    public float h;

    /** Default favourite folder id. */
    public long i;

    /** Current video width. */
    public int j = 1920;

    /** Current video height. */
    public int k = 1080;

    /** Continue-playing mode. */
    public int l;

    /** Shared legacy disk cache. */
    public final c m;

    /** Image quality level; 1 is the shipped default. */
    public int n;

    /** Show the video detail panel. */
    public boolean o;

    /** Simple key handling for the player. */
    public boolean p;

    private final Context context;

    public d(Context context) {
        this.context = context;
        this.c = "";
        this.d = "";
        this.g = "";

        File cacheDir = new File(context.getCacheDir(), "BBLLCache");
        String key = cacheDir.getAbsolutePath() + "_" + Process.myPid();
        // Fully qualified because the field above is also named "c".
        HashMap<String, com.xx.blbl.storage.c> instances = com.xx.blbl.storage.c.f731b;
        c cache = instances.get(key);
        if (cache == null) {
            cache = new c(cacheDir);
            instances.put(key, cache);
        }
        this.m = cache;

        this.n = 1;
        this.c = readString(context, "avatar");
        this.d = readString(context, "nickname");
        SharedPreferences prefs = prefs(context);
        this.e = prefs.getLong("user_mid", 0L);
        this.f = prefs.getInt("user_level", 0);
        this.g = readString(context, "user_vip");
        this.h = prefs.getFloat("coinMoney", 0.0f);
        this.i = prefs.getLong("defaultFavoriteId", 0L);
        this.l = prefs.getInt("continuationPlayType", 0);
        this.n = prefs.getInt("imageQualityLevel", 1);
        this.o = prefs.getBoolean("showVideoDetail", false);
        this.p = prefs.getBoolean("simpleKeyPress", false);
    }

    /**
     * Clears the in-memory session and the matching preferences.
     *
     * <p>Mirrors the shipped method, including the final
     * {@code putStringSet("cookies", null)} whose editor is never applied. The
     * caller ({@code com.xx.blbl.ui.m}) sends the "signOut" event itself.</p>
     */
    public final void a() {
        this.c = "";
        this.d = "";
        this.e = 0L;
        this.f = 0;
        this.g = "";
        this.h = 0.0f;

        SharedPreferences prefs = prefs(this.context);
        prefs.edit().putLong("user_mid", 0L).apply();
        prefs.edit().putString("nickname", "").apply();
        prefs.edit().putString("avatar", "").apply();
        prefs.edit().putInt("user_level", 0).apply();
        prefs.edit().putString("user_vip", "").apply();
        prefs.edit().putStringSet("cookies", null);

        this.a = false;
        this.b = false;
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("BLBL", Context.MODE_PRIVATE);
    }

    private static String readString(Context context, String key) {
        String value = prefs(context).getString(key, "");
        return value != null ? value : "";
    }
}
