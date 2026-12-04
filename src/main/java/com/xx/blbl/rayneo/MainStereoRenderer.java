package com.xx.blbl.rayneo;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.PixelCopy;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import java.util.ArrayList;

/**
 * Main-window dual-eye visual path, rebuilt in source from the working
 * 640x480-per-eye screen/video mirror of the pinned APK's
 * {@code com.xx.blbl.x3.RayneoMirrorHelper}.
 *
 * <p>One original content tree: the app root installed under the public
 * {@code android.R.id.content} frame is pinned to the left eye and the right
 * eye shows a bitmap copy of that same tree, so the decoder, focus and touch
 * paths stay singular. Ordinary frames are captured with a software
 * {@code content.draw(Canvas)} pass; while a video {@link TextureView} is
 * visible the window region is captured with {@link PixelCopy} instead, and
 * on any PixelCopy failure the frame falls back to the software pass with the
 * TextureView contents drawn from {@link TextureView#getBitmap}.
 *
 * <p>Input, network and app preference defaults are intentionally NOT part of
 * this class: the temple gesture and key handling live in {@code WindowInput}
 * and the mode switch in {@code RayNeoSettings} (only the read-only
 * {@code television()} gate is consulted so the cursor stays hidden in focus
 * navigation mode). No obfuscated resource id of the pinned APK is used.
 *
 * <p>Contract (all calls on the main thread):
 * <ul>
 *   <li>{@link #attach(Activity)} returns the renderer for this window's
 *       content frame, or {@code null} while the content root is not
 *       installed yet; the caller stores it per Activity.</li>
 *   <li>{@link #updateContent()} is called from global layouts. It is
 *       idempotent and re-targets the mirror when the app legitimately
 *       replaces its root (e.g. {@code setContentView} again), without ever
 *       creating a second wrapper or overlay set.</li>
 *   <li>{@link #cursor(float, float, boolean)} positions the mouse-mode
 *       cursor in left-eye coordinates and shows/hides it; the cursor
 *       auto-hides after 3s of no interaction and stays hidden in TV mode.</li>
 *   <li>{@link #setPaused(boolean)} stops and resumes the per-frame copy
 *       loop for lifecycle pauses; exactly one loop exists at a time.</li>
 *   <li>{@link #destroy()} removes the overlays, restores the app root's
 *       original layout, background and clip state, stops the loop and
 *       releases the bitmaps. A {@link PixelCopy} request still in flight
 *       keeps ownership of its bitmap until its callback fires, so the
 *       bitmap is only recycled from that callback.</li>
 * </ul>
 */
public final class MainStereoRenderer {
    // Tag namespace is separate from the pinned APK's 0x7f resource package;
    // 0x7e00bb01 is RayNeoRuntime's decor state, 0x7e00bb02 the bind-epoch tag.
    private static final int RENDERER_TAG = 0x7e00bb03;

    private static final int FALLBACK_EYE_WIDTH = 640;
    private static final int FALLBACK_EYE_HEIGHT = 480;
    private static final int CURSOR_SIZE = 24;
    private static final long CURSOR_HIDE_DELAY_MS = 3000L;
    private static final int EYE_GRAVITY = Gravity.TOP | Gravity.START;

    private final Activity activity;
    private FrameLayout content;

    /** The single original content tree; may be null between replacements. */
    private View sourceRoot;
    // Layout state captured before the eye bounds are enforced, restored on
    // release (teardown or legitimate replacement).
    private ViewGroup.LayoutParams originalParams;
    private int originalWidth, originalHeight, originalGravity, originalLeftMargin, originalTopMargin;
    private float originalX, originalY, originalTranslationX, originalTranslationY, originalPivotX, originalPivotY;
    private Drawable originalBackground;
    private boolean originalClipChildren = true, originalClipToPadding = true;

    private final MirrorBitmapView mirrorView;
    private final CursorView leftCursorView;
    private final CursorView rightCursorView;
    private final FrameLayout.LayoutParams mirrorParams;
    private final FrameLayout.LayoutParams leftCursorParams;
    private final FrameLayout.LayoutParams rightCursorParams;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Bitmap bitmap;
    private Bitmap textureBitmap;
    private boolean videoSurfaceVisible;
    private boolean pixelCopyModeActive;
    private boolean pixelCopyInFlight;
    private boolean pendingBitmapRecycle;
    private int generation;
    private boolean running;
    private boolean paused;
    private boolean destroyed;

    private float cursorX = FALLBACK_EYE_WIDTH / 2f;
    private float cursorY = FALLBACK_EYE_HEIGHT / 2f;
    private boolean cursorTemporarilyHidden;

    private final int[] rootLocation = new int[2];
    private final int[] textureLocation = new int[2];
    private final Rect textureSourceRect = new Rect();
    private final Rect textureDestRect = new Rect();

    private final Runnable hideCursor = new Runnable() {
        @Override public void run() {
            cursorTemporarilyHidden = true;
            updateCursorViews(false);
        }
    };

    private final Runnable installKick = new Runnable() {
        @Override public void run() {
            if (destroyed) return;
            enforceRootBounds();
            ensureBitmap(eyeWidth(), eyeHeight());
            // The original shows the cursor at install without starting the
            // inactivity timer; the timer starts on the first interaction.
            updateCursorViews(true);
            start();
        }
    };

    private final Choreographer.FrameCallback frameCallback = new Choreographer.FrameCallback() {
        @Override public void doFrame(long frameTimeNanos) {
            if (!running) return;
            if (activity.isFinishing()) { stop(); return; }
            if (activity.isDestroyed()) { stop(); return; }
            try {
                enforceRootBounds();
                updateVideoCursorState();
                copyLeftEye();
            } catch (Throwable ignored) { }
            if (running) Choreographer.getInstance().postFrameCallback(frameCallback);
        }
    };

    private final View.OnLayoutChangeListener layoutListener = new View.OnLayoutChangeListener() {
        @Override public void onLayoutChange(View view, int left, int top, int right, int bottom,
                int oldLeft, int oldTop, int oldRight, int oldBottom) {
            enforceRootBounds();
        }
    };

    /**
     * Returns the renderer wrapping this activity's public content root, or
     * {@code null} while the content root is not installed yet (the caller
     * should retry on later layout passes). Calling attach again for the
     * same content frame returns the existing instance.
     */
    public static MainStereoRenderer attach(Activity activity) {
        if (activity == null) return null;
        try {
            if (activity.isFinishing() || activity.isDestroyed()) return null;
            View view = activity.findViewById(android.R.id.content);
            if (!(view instanceof FrameLayout)) return null;
            FrameLayout frame = (FrameLayout) view;
            Object existing = frame.getTag(RENDERER_TAG);
            if (existing instanceof MainStereoRenderer) {
                MainStereoRenderer renderer = (MainStereoRenderer) existing;
                if (!renderer.destroyed) { renderer.updateContent(); return renderer; }
                frame.setTag(RENDERER_TAG, null);
            }
            MainStereoRenderer renderer = new MainStereoRenderer(activity, frame);
            View root = renderer.findAppChild();
            if (root == null) return null;
            renderer.attachTo(root);
            frame.setTag(RENDERER_TAG, renderer);
            return renderer;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private MainStereoRenderer(Activity activity, FrameLayout content) {
        this.activity = activity;
        this.content = content;
        mirrorView = new MirrorBitmapView(activity);
        leftCursorView = new CursorView(activity);
        rightCursorView = new CursorView(activity);
        mirrorParams = new FrameLayout.LayoutParams(FALLBACK_EYE_WIDTH, FALLBACK_EYE_HEIGHT, EYE_GRAVITY);
        mirrorParams.leftMargin = FALLBACK_EYE_WIDTH;
        leftCursorParams = new FrameLayout.LayoutParams(CURSOR_SIZE, CURSOR_SIZE, EYE_GRAVITY);
        rightCursorParams = new FrameLayout.LayoutParams(CURSOR_SIZE, CURSOR_SIZE, EYE_GRAVITY);
    }

    /**
     * Idempotent re-sync for global layouts: re-targets the source root when
     * the app legitimately replaced it and re-attaches the overlay set if a
     * {@code setContentView} pass removed it, without ever building a second
     * wrapper. Safe to call on every layout pass.
     */
    public void updateContent() {
        if (destroyed) return;
        try {
            View view = activity.findViewById(android.R.id.content);
            if (!(view instanceof FrameLayout)) return;
            FrameLayout frame = (FrameLayout) view;
            if (frame != content) {
                // The content frame itself changed; give the old frame its
                // state back and start over on the new one.
                generation++;
                releaseSourceRoot();
                removeOverlayViews();
                restoreWindowState();
                content.removeOnLayoutChangeListener(layoutListener);
                if (content.getTag(RENDERER_TAG) == this) content.setTag(RENDERER_TAG, null);
                content = frame;
                applyWindowState();
                content.addOnLayoutChangeListener(layoutListener);
                frame.setTag(RENDERER_TAG, this);
            }
            View root = findAppChild();
            if (root != sourceRoot) {
                generation++;
                releaseSourceRoot();
                if (root != null) adoptSourceRoot(root);
            }
            ensureOverlays();
            enforceRootBounds();
        } catch (Throwable ignored) { }
    }

    /** Left-eye cursor position in content coordinates; hidden in TV mode. */
    public void cursor(float x, float y, boolean visible) {
        if (destroyed) return;
        if (visible) {
            cursorTemporarilyHidden = false;
            moveCursorTo(x, y);
            handler.removeCallbacks(hideCursor);
            handler.postDelayed(hideCursor, CURSOR_HIDE_DELAY_MS);
        } else {
            cursorTemporarilyHidden = true;
            updateCursorViews(false);
        }
    }

    /** Stops or resumes the per-frame copy loop; only one loop exists. */
    public void setPaused(boolean value) {
        if (destroyed || paused == value) return;
        paused = value;
        if (value) {
            generation++;
            stop();
        } else {
            start();
        }
    }

    /** Restores the window to its pre-attach state and releases resources. */
    public void destroy() {
        if (destroyed) return;
        destroyed = true;
        running = false;
        paused = false;
        generation++;
        // Remove only our own callbacks: an in-flight PixelCopy completion is
        // also delivered through this Handler and must still run so that its
        // target bitmap is recycled by the callback that owns it.
        try { handler.removeCallbacks(hideCursor); } catch (Throwable ignored) { }
        try { handler.removeCallbacks(installKick); } catch (Throwable ignored) { }
        try { Choreographer.getInstance().removeFrameCallback(frameCallback); } catch (Throwable ignored) { }
        releaseSourceRoot();
        removeOverlayViews();
        restoreWindowState();
        try { content.removeOnLayoutChangeListener(layoutListener); } catch (Throwable ignored) { }
        try {
            if (content.getTag(RENDERER_TAG) == this) content.setTag(RENDERER_TAG, null);
        } catch (Throwable ignored) { }
        mirrorView.setMirror(null);
        if (textureBitmap != null && !textureBitmap.isRecycled()) textureBitmap.recycle();
        textureBitmap = null;
        if (pixelCopyInFlight) {
            // The request still owns the bitmap; its callback recycles it.
            pendingBitmapRecycle = true;
            bitmap = null;
        } else {
            if (bitmap != null && !bitmap.isRecycled()) bitmap.recycle();
            bitmap = null;
        }
    }

    // ---------------------------------------------------------------- install

    private void attachTo(View root) {
        sourceRoot = root;
        applyWindowState();
        adoptSourceRoot(root);
        content.addView(mirrorView, mirrorParams);
        content.addView(leftCursorView, leftCursorParams);
        content.addView(rightCursorView, rightCursorParams);
        mirrorView.bringToFront();
        leftCursorView.bringToFront();
        rightCursorView.bringToFront();
        content.addOnLayoutChangeListener(layoutListener);
        content.post(installKick);
    }

    private void adoptSourceRoot(View root) {
        sourceRoot = root;
        ViewGroup.LayoutParams params = root.getLayoutParams();
        originalParams = params;
        if (params instanceof FrameLayout.LayoutParams) {
            FrameLayout.LayoutParams frameParams = (FrameLayout.LayoutParams) params;
            originalWidth = frameParams.width;
            originalHeight = frameParams.height;
            originalGravity = frameParams.gravity;
            originalLeftMargin = frameParams.leftMargin;
            originalTopMargin = frameParams.topMargin;
        }
        originalX = root.getX();
        originalY = root.getY();
        originalTranslationX = root.getTranslationX();
        originalTranslationY = root.getTranslationY();
        originalPivotX = root.getPivotX();
        originalPivotY = root.getPivotY();
        root.setPivotX(0.0f);
        root.setPivotY(0.0f);
        root.addOnLayoutChangeListener(layoutListener);
        enforceRootBounds();
    }

    private void releaseSourceRoot() {
        View root = sourceRoot;
        sourceRoot = null;
        if (root == null) return;
        try {
            root.removeOnLayoutChangeListener(layoutListener);
            ViewGroup.LayoutParams current = root.getLayoutParams();
            if (originalParams instanceof FrameLayout.LayoutParams
                    && current instanceof FrameLayout.LayoutParams) {
                // Restore the pre-attach values in the params object the
                // per-frame enforcement kept mutating.
                FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) current;
                params.width = originalWidth;
                params.height = originalHeight;
                params.gravity = originalGravity;
                params.leftMargin = originalLeftMargin;
                params.topMargin = originalTopMargin;
                root.setLayoutParams(params);
            } else if (originalParams != null) {
                // The app used non-frame params; the enforced frame params
                // were a temporary replacement, so put the original back.
                root.setLayoutParams(originalParams);
            }
            root.setX(originalX);
            root.setY(originalY);
            root.setTranslationX(originalTranslationX);
            root.setTranslationY(originalTranslationY);
            root.setPivotX(originalPivotX);
            root.setPivotY(originalPivotY);
        } catch (Throwable ignored) { }
    }

    private void applyWindowState() {
        originalBackground = content.getBackground();
        originalClipChildren = content.getClipChildren();
        originalClipToPadding = content.getClipToPadding();
        content.setBackgroundColor(Color.BLACK);
        content.setClipChildren(false);
        content.setClipToPadding(false);
    }

    private void restoreWindowState() {
        try {
            content.setBackground(originalBackground);
            content.setClipChildren(originalClipChildren);
            content.setClipToPadding(originalClipToPadding);
        } catch (Throwable ignored) { }
    }

    /** Adds the overlay set back if the app removed it (setContentView). */
    private void ensureOverlays() {
        ensureChild(mirrorView, mirrorParams);
        ensureChild(leftCursorView, leftCursorParams);
        ensureChild(rightCursorView, rightCursorParams);
        // Reorder only when the overlays are not the last three children, so
        // repeated updateContent calls cannot schedule endless layouts.
        int count = content.getChildCount();
        if (count < 3 || content.getChildAt(count - 1) != rightCursorView
                || content.getChildAt(count - 2) != leftCursorView
                || content.getChildAt(count - 3) != mirrorView) {
            mirrorView.bringToFront();
            leftCursorView.bringToFront();
            rightCursorView.bringToFront();
        }
    }

    private void ensureChild(View child, FrameLayout.LayoutParams params) {
        if (child.getParent() == content) return;
        if (child.getParent() instanceof ViewGroup) {
            ((ViewGroup) child.getParent()).removeView(child);
        }
        content.addView(child, params);
    }

    private void removeOverlayViews() {
        removeChild(mirrorView);
        removeChild(leftCursorView);
        removeChild(rightCursorView);
    }

    private static void removeChild(View child) {
        if (child.getParent() instanceof ViewGroup) {
            ((ViewGroup) child.getParent()).removeView(child);
        }
    }

    private View findAppChild() {
        for (int i = 0; i < content.getChildCount(); i++) {
            View child = content.getChildAt(i);
            if (child != mirrorView && child != leftCursorView && child != rightCursorView) return child;
        }
        return null;
    }

    // ------------------------------------------------------------ frame loop

    private void start() {
        if (destroyed || running || paused) return;
        running = true;
        Choreographer.getInstance().removeFrameCallback(frameCallback);
        Choreographer.getInstance().postFrameCallback(frameCallback);
    }

    private void stop() {
        running = false;
        handler.removeCallbacks(hideCursor);
        Choreographer.getInstance().removeFrameCallback(frameCallback);
    }

    // ---------------------------------------------------------- copy pipeline

    private int eyeWidth() {
        int width = content.getWidth();
        return width > 0 ? width / 2 : FALLBACK_EYE_WIDTH;
    }

    private int eyeHeight() {
        int height = content.getHeight();
        return height > 0 ? height : FALLBACK_EYE_HEIGHT;
    }

    private boolean ensureBitmap(int width, int height) {
        if (width <= 0) width = FALLBACK_EYE_WIDTH;
        if (height <= 0) height = FALLBACK_EYE_HEIGHT;
        if (bitmap != null && !bitmap.isRecycled()
                && bitmap.getWidth() == width && bitmap.getHeight() == height) return true;
        if (pixelCopyInFlight) return false; // the request still owns the old bitmap
        if (bitmap != null && !bitmap.isRecycled()) bitmap.recycle();
        bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        mirrorView.setMirror(bitmap);
        return bitmap != null;
    }

    private boolean ensureTextureBitmap(int width, int height) {
        if (width <= 0) width = 1;
        if (height <= 0) height = 1;
        if (textureBitmap != null && !textureBitmap.isRecycled()
                && textureBitmap.getWidth() == width && textureBitmap.getHeight() == height) return true;
        if (textureBitmap != null && !textureBitmap.isRecycled()) textureBitmap.recycle();
        textureBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        return textureBitmap != null;
    }

    private void copyLeftEye() {
        // While a request is in flight its callback owns the bitmap; do not
        // write a software frame into the same pixels concurrently.
        if (pixelCopyInFlight) return;
        if (!ensureBitmap(eyeWidth(), eyeHeight())) return;
        if (bitmap == null || bitmap.isRecycled()) return;
        if (videoSurfaceVisible) {
            requestPixelCopy();
            return;
        }
        if (pixelCopyModeActive) {
            pixelCopyModeActive = false;
            updateCursorViews(true);
        }
        drawFromSourceRoot();
    }

    private void requestPixelCopy() {
        if (pixelCopyInFlight) return;
        if (!pixelCopyModeActive) {
            pixelCopyModeActive = true;
            updateCursorViews(true);
        }
        if (Build.VERSION.SDK_INT < 26) {
            // PixelCopy needs API 26; keep the software mirror instead.
            pixelCopyModeActive = false;
            updateCursorViews(true);
            drawFromSourceRoot();
            return;
        }
        Window window = activity.getWindow();
        if (window == null) {
            pixelCopyModeActive = false;
            updateCursorViews(true);
            drawFromSourceRoot();
            return;
        }
        final Bitmap target = bitmap;
        final int requestGeneration = generation;
        try {
            pixelCopyInFlight = true;
            PixelCopy.request(window, new Rect(0, 0, eyeWidth(), eyeHeight()), target,
                    new PixelCopy.OnPixelCopyFinishedListener() {
                        @Override public void onPixelCopyFinished(int result) {
                            onPixelCopyDone(requestGeneration, target, result);
                        }
                    }, handler);
        } catch (Throwable error) {
            pixelCopyInFlight = false;
            pixelCopyModeActive = false;
            updateCursorViews(true);
            drawFromSourceRoot();
        }
    }

    private void onPixelCopyDone(int requestGeneration, Bitmap target, int result) {
        pixelCopyInFlight = false;
        if (requestGeneration != generation) {
            // Stale request: the renderer was paused, re-rooted, or destroyed
            // after this PixelCopy started. Only recycle/null the bitmap when
            // destroy() handed ownership to this callback.
            if (pendingBitmapRecycle && target != null && !target.isRecycled()) target.recycle();
            if (destroyed && target == bitmap) bitmap = null;
            return;
        }
        if (result != PixelCopy.SUCCESS) {
            if (pixelCopyModeActive) {
                pixelCopyModeActive = false;
                updateCursorViews(true);
            }
            drawFromSourceRoot();
            return;
        }
        if (target != null && !target.isRecycled() && target == bitmap) {
            drawBitmapToSurface();
        }
    }

    private void drawFromSourceRoot() {
        if (pixelCopyInFlight || bitmap == null || bitmap.isRecycled()) return;
        try {
            Canvas canvas = new Canvas(bitmap);
            canvas.drawColor(Color.BLACK);
            ArrayList<HiddenViewState> hidden = new ArrayList<HiddenViewState>();
            int left = leftCursorView.getVisibility();
            int right = rightCursorView.getVisibility();
            int mirror = mirrorView.getVisibility();
            try {
                leftCursorView.setVisibility(View.INVISIBLE);
                rightCursorView.setVisibility(View.INVISIBLE);
                mirrorView.setVisibility(View.INVISIBLE);
                drawTextureViews(canvas, content);
                hideMirrorOccluders(content, hidden);
                content.draw(canvas);
            } finally {
                restoreHiddenViews(hidden);
                mirrorView.setVisibility(mirror);
                leftCursorView.setVisibility(left);
                rightCursorView.setVisibility(right);
            }
            drawBitmapToSurface();
        } catch (Throwable ignored) {
            clearMirror();
        }
    }

    private void clearMirror() {
        if (bitmap == null || bitmap.isRecycled()) return;
        try {
            Canvas canvas = new Canvas(bitmap);
            canvas.drawColor(Color.BLACK);
            drawBitmapToSurface();
        } catch (Throwable ignored) { }
    }

    private void drawTextureViews(Canvas canvas, View view) {
        if (view == null || view.getVisibility() != View.VISIBLE
                || view == mirrorView || view == leftCursorView || view == rightCursorView) return;
        if (view instanceof TextureView) {
            drawTextureView(canvas, (TextureView) view);
        }
        if (!(view instanceof ViewGroup)) return;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) {
            drawTextureViews(canvas, group.getChildAt(i));
        }
    }

    private void drawTextureView(Canvas canvas, TextureView textureView) {
        if (textureView == null || !textureView.isAvailable()) return;
        int width = textureView.getWidth();
        int height = textureView.getHeight();
        if (width <= 0 || height <= 0) return;
        if (!ensureTextureBitmap(width, height)) return;
        if (textureBitmap == null || textureBitmap.isRecycled()) return;
        textureView.getBitmap(textureBitmap);
        content.getLocationOnScreen(rootLocation);
        textureView.getLocationOnScreen(textureLocation);
        int x = textureLocation[0] - rootLocation[0];
        int y = textureLocation[1] - rootLocation[1];
        textureSourceRect.set(0, 0, width, height);
        textureDestRect.set(x, y, x + width, y + height);
        canvas.drawBitmap(textureBitmap, textureSourceRect, textureDestRect, null);
    }

    private void hideMirrorOccluders(View view, ArrayList<HiddenViewState> hidden) {
        if (!videoSurfaceVisible || view == null || view.getVisibility() != View.VISIBLE) return;
        if (shouldHideForMirror(view)) {
            hidden.add(new HiddenViewState(view, view.getVisibility()));
            view.setVisibility(View.INVISIBLE);
            return;
        }
        if (!(view instanceof ViewGroup)) return;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) {
            hideMirrorOccluders(group.getChildAt(i), hidden);
        }
    }

    private boolean shouldHideForMirror(View view) {
        if (view instanceof TextureView) return true;
        int id = view.getId();
        if (id == View.NO_ID) return false;
        try {
            // The ExoPlayer shutter would black out the copied video in the
            // software fallback; resolve the entry name instead of a fixed id.
            return "exo_shutter".equals(activity.getResources().getResourceEntryName(id));
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void restoreHiddenViews(ArrayList<HiddenViewState> hidden) {
        for (int i = 0; i < hidden.size(); i++) {
            HiddenViewState state = hidden.get(i);
            state.view.setVisibility(state.visibility);
        }
    }

    private boolean hasVisibleTextureView(View view) {
        if (view == null || view.getVisibility() != View.VISIBLE
                || view == mirrorView || view == leftCursorView || view == rightCursorView) return false;
        if (view instanceof TextureView) {
            return view.getWidth() > 0 && view.getHeight() > 0;
        }
        if (!(view instanceof ViewGroup)) return false;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) {
            if (hasVisibleTextureView(group.getChildAt(i))) return true;
        }
        return false;
    }

    private void drawBitmapToSurface() {
        if (bitmap == null || bitmap.isRecycled()) return;
        try { mirrorView.postInvalidateOnAnimation(); } catch (Throwable ignored) { }
    }

    // ----------------------------------------------------------------- cursor

    private void moveCursorTo(float x, float y) {
        cursorX = clamp(x, 0.0f, eyeWidth());
        cursorY = clamp(y, 0.0f, eyeHeight());
        updateCursorViews(true);
    }

    private void updateCursorViews(boolean requested) {
        if (RayNeoSettings.television(activity)) requested = false;
        float half = CURSOR_SIZE / 2.0f;
        float eye = eyeWidth();
        float leftX = cursorX - half;
        float leftY = cursorY - half;
        float rightX = cursorX + eye - half;
        // enforceRootBounds runs every frame; only touch a view when its
        // position or visibility actually changes so the loop stays idle.
        if (leftCursorView.getX() != leftX) leftCursorView.setX(leftX);
        if (leftCursorView.getY() != leftY) leftCursorView.setY(leftY);
        if (rightCursorView.getX() != rightX) rightCursorView.setX(rightX);
        if (rightCursorView.getY() != leftY) rightCursorView.setY(leftY);
        boolean visible = requested && !cursorTemporarilyHidden;
        int leftVisibility = visible ? View.VISIBLE : View.GONE;
        if (leftCursorView.getVisibility() != leftVisibility) leftCursorView.setVisibility(leftVisibility);
        // While the window is PixelCopy'd the captured left-eye image already
        // contains the cursor, so the right-eye cursor view is not drawn.
        int rightVisibility = (!visible || pixelCopyModeActive) ? View.GONE : View.VISIBLE;
        if (rightCursorView.getVisibility() != rightVisibility) rightCursorView.setVisibility(rightVisibility);
    }

    private void updateVideoCursorState() {
        boolean visible = hasVisibleTextureView(content);
        if (visible == videoSurfaceVisible) return;
        videoSurfaceVisible = visible;
        handler.removeCallbacks(hideCursor);
        if (!visible) {
            if (cursorTemporarilyHidden) {
                cursorTemporarilyHidden = false;
                updateCursorViews(true);
            }
            return;
        }
        handler.postDelayed(hideCursor, CURSOR_HIDE_DELAY_MS);
    }

    // ----------------------------------------------------------- bounds upkeep

    private void enforceRootBounds() {
        int eyeWidth = eyeWidth();
        int eyeHeight = eyeHeight();
        if (sourceRoot != null) {
            ViewGroup.LayoutParams current = sourceRoot.getLayoutParams();
            FrameLayout.LayoutParams params;
            if (current instanceof FrameLayout.LayoutParams) {
                params = (FrameLayout.LayoutParams) current;
            } else {
                params = new FrameLayout.LayoutParams(eyeWidth, eyeHeight, EYE_GRAVITY);
                sourceRoot.setLayoutParams(params);
            }
            boolean changed = false;
            if (params.width != eyeWidth) { params.width = eyeWidth; changed = true; }
            if (params.height != eyeHeight) { params.height = eyeHeight; changed = true; }
            if (params.gravity != EYE_GRAVITY) { params.gravity = EYE_GRAVITY; changed = true; }
            if (params.leftMargin != 0) { params.leftMargin = 0; changed = true; }
            if (params.topMargin != 0) { params.topMargin = 0; changed = true; }
            if (changed) sourceRoot.setLayoutParams(params);
            if (sourceRoot.getX() != 0.0f) sourceRoot.setX(0.0f);
            if (sourceRoot.getY() != 0.0f) sourceRoot.setY(0.0f);
            if (sourceRoot.getTranslationX() != 0.0f) sourceRoot.setTranslationX(0.0f);
            if (sourceRoot.getTranslationY() != 0.0f) sourceRoot.setTranslationY(0.0f);
        }
        if (mirrorParams.width != eyeWidth || mirrorParams.height != eyeHeight) {
            mirrorParams.width = eyeWidth;
            mirrorParams.height = eyeHeight;
            mirrorParams.leftMargin = eyeWidth;
            mirrorView.setLayoutParams(mirrorParams);
        }
        updateCursorViews(true);
    }

    private static float clamp(float value, float low, float high) {
        if (value < low) return low;
        if (value > high) return high;
        return value;
    }

    // ------------------------------------------------------------- view types

    private static final class HiddenViewState {
        final View view;
        final int visibility;
        HiddenViewState(View view, int visibility) {
            this.view = view;
            this.visibility = visibility;
        }
    }

    /** Draws the right-eye copy of the left-eye bitmap. */
    private static final class MirrorBitmapView extends View {
        private Bitmap mirror;
        MirrorBitmapView(Context context) {
            super(context);
            setClickable(false);
            setFocusable(false);
            setWillNotDraw(false);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        void setMirror(Bitmap value) { mirror = value; }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (mirror == null || mirror.isRecycled()) return;
            canvas.drawBitmap(mirror, 0.0f, 0.0f, null);
        }
    }

    /** Translucent mouse-mode dot, drawn once per eye. */
    private static final class CursorView extends View {
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        CursorView(Context context) {
            super(context);
            fillPaint.setColor(0x80ffffff);
            fillPaint.setStyle(Paint.Style.FILL);
            setClickable(false);
            setFocusable(false);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            setVisibility(View.GONE);
        }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float width = getWidth() / 2.0f;
            float height = getHeight() / 2.0f;
            canvas.drawCircle(width, height, Math.min(width, height) - 2.0f, fillPaint);
        }
    }
}
