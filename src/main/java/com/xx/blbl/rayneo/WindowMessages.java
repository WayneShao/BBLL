package com.xx.blbl.rayneo;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.lang.ref.WeakReference;

/** App messages share the active window's existing stereo content tree. */
public final class WindowMessages {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static WeakReference<View> current = new WeakReference<>(null);
    private static Runnable removal;
    private static Message currentMessage;
    private static final int OVERLAY_TAG = 0x7e00bb03;
    private static final class Message { volatile boolean cancelled; Toast fallback; }
    static boolean isOverlay(View view) { return Boolean.TRUE.equals(view.getTag(OVERLAY_TAG)); }
    private WindowMessages() { }

    public static void show(Context context, CharSequence text, int duration) {
        enqueue(context, text, duration, true);
    }
    private static Message enqueue(Context context, CharSequence text, int duration, boolean legacy) {
        Message ticket = new Message();
        WeakReference<Context> source = new WeakReference<>(context);
        Context application = context.getApplicationContext();
        String message = text == null ? "" : text.toString();
        MAIN.post(new Runnable() { public void run() {
            if (ticket.cancelled) return;
            Context resolved = source.get();
            if (resolved == null) resolved = application;
            if (resolved == null) return;
            if (!RayNeoRuntime.enabled(resolved)) {
                if (legacy) com.xx.blbl.ui.view.InAppToast.show(resolved, message, duration);
                else { ticket.fallback = Toast.makeText(resolved, message, duration); ticket.fallback.show(); }
                return;
            }
            ViewGroup root = RayNeoRuntime.messageRoot();
            if (root == null || !root.isAttachedToWindow()) {
                ticket.fallback = Toast.makeText(application == null ? resolved : application, message, duration);
                ticket.fallback.show();
                return;
            }
            cancel(null);
            currentMessage = ticket;
            TextView label = new TextView(root.getContext());
            FrameLayout layer = new FrameLayout(root.getContext()) {
                @Override protected void onMeasure(int width, int height) {
                    boolean compact = MeasureSpec.getMode(height) != MeasureSpec.UNSPECIFIED && MeasureSpec.getSize(height) < 80;
                    label.setMaxLines(compact ? 1 : 4);
                    label.setPadding(16, compact ? 2 : 8, 16, compact ? 2 : 8);
                    label.setMinHeight(label.getLineHeight() + label.getPaddingTop() + label.getPaddingBottom());
                    ((FrameLayout.LayoutParams) label.getLayoutParams()).bottomMargin = compact ? 0 : 24;
                    super.onMeasure(width, height);
                }
            };
            layer.setTag(OVERLAY_TAG, true);
            layer.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            label.setText(message); label.setTextColor(Color.WHITE); label.setTextSize(16);
            label.setGravity(Gravity.CENTER); label.setMaxLines(4);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            label.setPadding(16, 8, 16, 8);
            GradientDrawable background = new GradientDrawable();
            background.setColor(0xe6333333); background.setCornerRadius(12); label.setBackground(background);
            FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            params.setMargins(16, 0, 16, 24); layer.addView(label, params);
            current = new WeakReference<>(layer);
            root.addView(layer, new ViewGroup.LayoutParams(-1, -1));
            removal = new Runnable() { public void run() { if (current.get() == layer) cancel(null); } };
            MAIN.postDelayed(removal, duration == Toast.LENGTH_LONG ? 3500 : 2000);
        } });
        return ticket;
    }

    static void cancel(ViewGroup owner) {
        View layer = current.get();
        if (layer == null || (owner != null && layer.getParent() != owner)) return;
        if (removal != null) MAIN.removeCallbacks(removal);
        removal = null; current.clear(); currentMessage = null;
        if (layer.getParent() instanceof ViewGroup) ((ViewGroup) layer.getParent()).removeView(layer);
    }

    /** The SDK keeps its original makeText/show flow and resource/duration values. */
    public static Toast makeText(Context context, int resource, int duration) {
        if (!RayNeoRuntime.enabled(context)) return Toast.makeText(context, resource, duration);
        return new Toast(context) {
            private Message ticket;
            @Override public void show() { cancel(); ticket = enqueue(context, context.getText(resource), duration, false); }
            @Override public void cancel() {
                Message old = ticket; ticket = null;
                if (old == null) return;
                old.cancelled = true;
                MAIN.post(new Runnable() { public void run() {
                    if (old.fallback != null) old.fallback.cancel();
                    if (currentMessage == old) WindowMessages.cancel(null);
                } });
            }
        };
    }
}
