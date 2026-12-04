package com.xx.blbl.ui.view;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AlphaAnimation;
import android.widget.FrameLayout;
import android.widget.TextView;

/* JADX INFO: loaded from: classes2.dex */
public class InAppToast {
    private static View currentToast;
    private static final Handler handler = new Handler(Looper.getMainLooper());

    private static Activity findActivity(Context context) {
        Context cur = context;
        int depth = 0;
        while (cur instanceof ContextWrapper && depth < 16) {
            if (cur instanceof Activity) {
                return (Activity) cur;
            }
            Context next = ((ContextWrapper) cur).getBaseContext();
            if (next == cur) {
                break;
            }
            cur = next;
            depth++;
        }
        return cur instanceof Activity ? (Activity) cur : null;
    }

    public static void show(final Context context, final CharSequence charSequence, final int i4) {
        final Activity activity = findActivity(context);
        ViewGroup viewGroup;
        if (activity == null || activity.isFinishing() || activity.isDestroyed()
                || (viewGroup = activity.findViewById(android.R.id.content)) == null || viewGroup.getChildCount() == 0) {
            return;
        }
        View childAt = viewGroup.getChildAt(0);
        if (childAt instanceof ViewGroup) {
            final ViewGroup viewGroup2 = (ViewGroup) childAt;
            handler.post(new Runnable() { // from class: com.xx.blbl.ui.view.InAppToast.1
                @Override // java.lang.Runnable
                public void run() {
                    if (activity.isFinishing() || activity.isDestroyed()) {
                        return;
                    }
                    if (InAppToast.currentToast != null && InAppToast.currentToast.getParent() != null) {
                        ((ViewGroup) InAppToast.currentToast.getParent()).removeView(InAppToast.currentToast);
                    }
                    final FrameLayout frameLayout = new FrameLayout(activity);
                    ViewGroup.LayoutParams layoutParams = new ViewGroup.LayoutParams(-1, -1);
                    android.util.DisplayMetrics dm = activity.getResources().getDisplayMetrics();
                    int hostWidth = viewGroup2.getWidth() > 0 ? viewGroup2.getWidth() : dm.widthPixels;
                    boolean compact = hostWidth > 0 && hostWidth < 900;
                    float density = dm.density > 0f ? dm.density : 1f;
                    TextView textView = new TextView(activity);
                    textView.setText(charSequence);
                    textView.setTextColor(-1);
                    textView.setTextSize(2, compact ? 11.5f : 13.0f);
                    int padH = Math.round((compact ? 14f : 18f) * density);
                    int padV = Math.round((compact ? 6f : 7f) * density);
                    textView.setPadding(padH, padV, padH, padV);
                    if (hostWidth > 0) {
                        textView.setMaxWidth(Math.round(hostWidth * (compact ? 0.90f : 0.85f)));
                    }
                    textView.setGravity(android.view.Gravity.CENTER);
                    GradientDrawable gradientDrawable = new GradientDrawable();
                    gradientDrawable.setColor(-1157627904);
                    gradientDrawable.setCornerRadius(14.0f * density);
                    textView.setBackground(gradientDrawable);
                    FrameLayout.LayoutParams layoutParams2 = new FrameLayout.LayoutParams(-2, -2);
                    layoutParams2.gravity = 49;
                    layoutParams2.topMargin = Math.round((compact ? 24f : 36f) * density);
                    frameLayout.addView(textView, layoutParams2);
                    frameLayout.setElevation(100.0f);
                    viewGroup2.addView(frameLayout, layoutParams);
                    InAppToast.currentToast = frameLayout;
                    AlphaAnimation alphaAnimation = new AlphaAnimation(0.0f, 1.0f);
                    alphaAnimation.setDuration(200L);
                    frameLayout.startAnimation(alphaAnimation);
                    InAppToast.handler.postDelayed(new Runnable() { // from class: com.xx.blbl.ui.view.InAppToast.1.1
                        @Override // java.lang.Runnable
                        public void run() {
                            AlphaAnimation alphaAnimation2 = new AlphaAnimation(1.0f, 0.0f);
                            alphaAnimation2.setDuration(300L);
                            frameLayout.startAnimation(alphaAnimation2);
                            Handler handler2 = InAppToast.handler;
                            final FrameLayout frameLayout2 = frameLayout;
                            handler2.postDelayed(new Runnable() { // from class: com.xx.blbl.ui.view.InAppToast.1.1.1
                                @Override // java.lang.Runnable
                                public void run() {
                                    if (frameLayout2.getParent() != null) {
                                        ((ViewGroup) frameLayout2.getParent()).removeView(frameLayout2);
                                    }
                                    if (InAppToast.currentToast == frameLayout2) {
                                        InAppToast.currentToast = null;
                                    }
                                }
                            }, 300L);
                        }
                    }, i4 == 1 ? 3500 : 2000);
                }
            });
        }
    }
}
