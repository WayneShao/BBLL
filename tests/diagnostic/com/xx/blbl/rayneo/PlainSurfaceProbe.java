package com.xx.blbl.rayneo;

import android.app.Activity;
import android.os.Handler;
import android.util.Log;
import android.view.SurfaceControl;
import android.view.View;
import java.lang.reflect.Method;

/** Capability probe in the ordinary APK UID, reached through am start without instrumentation. */
public final class PlainSurfaceProbe {
    private static final String TAG = "BBLLSurfaceProbe";
    public static void run(final Activity activity) {
        if (!activity.getIntent().getBooleanExtra("bbll.rayneo.surface_probe", false)) return;
        activity.getIntent().removeExtra("bbll.rayneo.surface_probe");
        new Handler().postDelayed(new Runnable() { public void run() {
            SurfaceControl source = null, mirror = null;
            try {
                Log.i(TAG, "uid=" + android.os.Process.myUid() + " pid=" + android.os.Process.myPid()
                        + " targetSdk=" + activity.getApplicationInfo().targetSdkVersion
                        + " accessSurfaceFlinger=" + activity.checkSelfPermission("android.permission.ACCESS_SURFACE_FLINGER"));
                Method mirrorMethod = null;
                try {
                    mirrorMethod = SurfaceControl.class.getDeclaredMethod("mirrorSurface", SurfaceControl.class);
                    Log.i(TAG, "mirrorSurface lookup succeeded");
                } catch (Throwable failure) { Log.e(TAG, "mirrorSurface lookup failed", failure); }
                try {
                    Object attached = activity.getWindow().getDecorView().getRootSurfaceControl();
                    if (attached == null) throw new IllegalStateException("Window not attached");
                    Log.i(TAG, "AttachedSurfaceControl=" + attached.getClass().getName());
                    Method getter = attached.getClass().getMethod("getSurfaceControl");
                    source = (SurfaceControl) getter.invoke(attached);
                    Log.i(TAG, "window SurfaceControl valid=" + (source != null && source.isValid()));
                } catch (Throwable failure) { Log.e(TAG, "own window SurfaceControl lookup failed", failure); }
                if (source != null && source.isValid() && mirrorMethod != null) {
                    mirror = (SurfaceControl) mirrorMethod.invoke(null, source);
                    Log.i(TAG, "unparented mirror valid=" + (mirror != null && mirror.isValid())
                            + "; no hierarchy attachment or visual coverage claimed");
                }
            } catch (Throwable failure) { Log.e(TAG, "mirror invocation failed", failure); }
            finally {
                // Source belongs to ViewRootImpl and must never be released here.
                if (mirror != null) {
                    new SurfaceControl.Transaction().reparent(mirror, null).apply();
                    mirror.release();
                }
                Log.i(TAG, "probe-complete");
            }
        }}, 800);
    }
}
