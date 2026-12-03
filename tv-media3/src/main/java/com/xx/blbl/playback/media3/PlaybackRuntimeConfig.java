package com.xx.blbl.playback.media3;

import android.content.Context;
import androidx.annotation.Nullable;
import com.xx.blbl.playback.diagnostics.AppFileLog;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.Properties;

/**
 * Runtime playback pipeline profile loaded from optional
 * {@code <externalFilesDir>/bbll_debug.properties} (key {@code playback_profile}).
 *
 * <p>Allows controlled A/B/C/D measurements on real hardware without separate
 * builds, while defaulting to the production-selected profile when no config
 * file is present.</p>
 */
public final class PlaybackRuntimeConfig {

    public enum Profile {
        /** Legacy BBLL: forced mirrorhw CDN, DefaultHttpDataSource, 2500/5000ms buffer, prepare-then-seek, TextureView. */
        A_BASELINE,
        /** BiliSail-style: smart official CDN ordering, DefaultHttpDataSource, 1000/2000ms buffer, direct startPos, TextureView. */
        B_BILISAIL,
        /** myBV-style: smart official CDN ordering + backup failover, OkHttp pool DataSource, 1000/2000ms buffer, direct startPos, TextureView. */
        C_MYBV,
        /** Render check on TV: identical to C_MYBV but uses SurfaceView instead of TextureView. */
        D_MYBV_SURFACE
    }

    private static volatile Profile activeProfile = Profile.C_MYBV;

    private PlaybackRuntimeConfig() {}

    public static void reload(@Nullable Context context) {
        if (context == null) return;
        File dir = AppFileLog.resolveDir(context);
        if (dir == null) return;
        File cfg = new File(dir, AppFileLog.CONFIG_FILE_NAME);
        if (!cfg.isFile()) {
            return;
        }
        Properties props = new Properties();
        try (FileInputStream in = new FileInputStream(cfg)) {
            props.load(in);
            String raw = props.getProperty("playback_profile");
            if (raw != null && !raw.trim().isEmpty()) {
                activeProfile = parseProfile(raw);
            }
        } catch (IOException ignored) {
            // Keep default.
        }
    }

    public static Profile parseProfile(@Nullable String raw) {
        if (raw == null) return Profile.C_MYBV;
        String s = raw.trim().toUpperCase(Locale.US);
        switch (s) {
            case "A":
            case "A_BASELINE":
            case "BASELINE":
                return Profile.A_BASELINE;
            case "B":
            case "B_BILISAIL":
            case "BILISAIL":
                return Profile.B_BILISAIL;
            case "D":
            case "D_MYBV_SURFACE":
            case "SURFACE":
                return Profile.D_MYBV_SURFACE;
            case "C":
            case "C_MYBV":
            case "MYBV":
            default:
                return Profile.C_MYBV;
        }
    }

    public static Profile getProfile() {
        return activeProfile;
    }

    public static void setProfile(Profile profile) {
        if (profile != null) {
            activeProfile = profile;
        }
    }

    public static boolean useLegacyMirrorHwCdn() {
        return activeProfile == Profile.A_BASELINE;
    }

    public static boolean useOkHttpDataSource() {
        return activeProfile == Profile.C_MYBV || activeProfile == Profile.D_MYBV_SURFACE;
    }

    public static boolean useFastLoadControl() {
        return activeProfile != Profile.A_BASELINE;
    }

    public static boolean useDirectStartPosition() {
        return activeProfile != Profile.A_BASELINE;
    }

    public static boolean useSurfaceViewOnTv() {
        return activeProfile == Profile.D_MYBV_SURFACE;
    }

    public static boolean useUrlFailover() {
        return activeProfile == Profile.C_MYBV || activeProfile == Profile.D_MYBV_SURFACE;
    }
}
