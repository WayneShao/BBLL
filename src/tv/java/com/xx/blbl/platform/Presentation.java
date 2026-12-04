package com.xx.blbl.platform;

import android.app.Activity;
import android.app.Dialog;
import android.view.KeyEvent;
import android.view.View;
import android.widget.PopupWindow;

/** TV and touchscreen devices retain the normal Android window and input behaviour. */
public final class Presentation {
    private Presentation() { }

    public static int contentWidth(Activity activity, int windowWidth) { return windowWidth; }
    public static void attach(Activity activity) { }
    public static void pause(Activity activity, boolean paused) { }
    public static void destroy(Activity activity) { }
    public static void settings(View root) { }
    public static void bound(View view) { }
    public static boolean isRayNeo(android.content.Context context) { return false; }
    public static boolean deferPagerArrow(View pager, KeyEvent event) { return false; }
    public static void show(Dialog dialog) { dialog.show(); }
    public static PopupWindow popup(View content, int width, int height, boolean focusable) {
        return new PopupWindow(content, width, height, focusable);
    }
}
