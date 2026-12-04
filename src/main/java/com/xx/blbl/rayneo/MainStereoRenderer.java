package com.xx.blbl.rayneo;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;

/**
 * Main-window dual-eye visual path for RayNeo X3 Pro (1280x480 side-by-side).
 *
 * <p>One original content tree: the app root installed under the public
 * {@code android.R.id.content} frame is pinned to the left eye (640x480) and
 * the right eye shows a synchronized bitmap copy of that same tree, so the
 * decoder, focus and touch paths stay singular.</p>
 *
 * <p>Same-frame binocular synchronization:
 * <ul>
 *   <li>Captures into a double-buffered software {@link Bitmap} inside
 *       {@link ViewTreeObserver.OnPreDrawListener#onPreDraw()} (after layout,
 *       immediately before {@code performDraw()} of the same frame) and calls
 *       {@link View#invalidate()} on the right-eye {@link MirrorBitmapView}
 *       only when pixels changed. Left and right eyes therefore present the
 *       same frame together from Frame 1 onward, with zero idle CPU and zero
 *       {@code setVisibility()} layout thrashing.</li>
 *   <li>When a video {@link TextureView} is visible, walks the view tree in
 *       exact Z-order, reading the current frame via
 *       {@link TextureView#getBitmap(Bitmap)} right in the video's Z slot and
 *       compositing danmaku, subtitles and controls on top in the same frame,
 *       avoiding asynchronous 2-3 frame PixelCopy lag and avoiding HWUI
 *       RenderNode GPU mirroring.</li>
 * </ul>
 */
public final class MainStereoRenderer {
    // Tag namespace is separate from the pinned APK's 0x7f resource package;
    // 0x7e00bb01 is RayNeoRuntime's decor state, 0x7e00bb02 the bind-epoch tag,
    // 0x7e00bb03 this renderer, 0x7e00bb04 an optional single-pass stereo frame supplier.
    private static final int RENDERER_TAG = 0x7e00bb03;
    public static final int STEREO_FRAME_SUPPLIER_TAG = 0x7e00bb04;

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
    private Bitmap displayedBitmap;
    private Bitmap scratchBitmap;
    private Bitmap textureBitmap;
    private boolean hasDisplayedFrame;
    private boolean videoSurfaceVisible;
    private boolean videoTickRunning;
    private boolean capturedThisVsync;
    private boolean inPreDraw;
    private int generation;
    private boolean paused;
    private boolean destroyed;

    private ViewTreeObserver preDrawObserver;

    private float cursorX = FALLBACK_EYE_WIDTH / 2f;
    private float cursorY = FALLBACK_EYE_HEIGHT / 2f;
    private boolean cursorTemporarilyHidden;

    private final Runnable hideCursor = new Runnable() {
        @Override public void run() {
            cursorTemporarilyHidden = true;
            updateCursorViews(false);
        }
    };

    private final ViewTreeObserver.OnPreDrawListener preDrawListener = new ViewTreeObserver.OnPreDrawListener() {
        @Override public boolean onPreDraw() {
            if (destroyed || paused || inPreDraw) return true;
            if (activity.isFinishing() || activity.isDestroyed()) return true;
            inPreDraw = true;
            try {
                enforceRootBounds();
                TextureView activeVideo = findVisibleTextureView(content);
                updateVideoCursorState(activeVideo != null);
                syncMirrorFrame(activeVideo, false);
                capturedThisVsync = true;
            } catch (Throwable ignored) {
            } finally {
                inPreDraw = false;
            }
            return true;
        }
    };

    private final Choreographer.FrameCallback videoTickCallback = new Choreographer.FrameCallback() {
        @Override public void doFrame(long frameTimeNanos) {
            if (!videoTickRunning || destroyed || paused) {
                videoTickRunning = false;
                return;
            }
            if (activity.isFinishing() || activity.isDestroyed()) {
                stopVideoTick();
                return;
            }
            if (!capturedThisVsync) {
                // Keep video playback mirroring even if SurfaceTexture updates
                // without invalidating the parent content frame.
                content.postInvalidateOnAnimation();
            }
            capturedThisVsync = false;
            if (videoTickRunning) {
                Choreographer.getInstance().postFrameCallback(this);
            }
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
                generation++;
                hasDisplayedFrame = false;
                detachPreDrawObserver();
                releaseSourceRoot();
                removeOverlayViews();
                restoreWindowState();
                content.removeOnLayoutChangeListener(layoutListener);
                if (content.getTag(RENDERER_TAG) == this) content.setTag(RENDERER_TAG, null);
                content = frame;
                applyWindowState();
                content.addOnLayoutChangeListener(layoutListener);
                attachPreDrawObserver();
                frame.setTag(RENDERER_TAG, this);
            } else {
                attachPreDrawObserver();
            }
            View root = findAppChild();
            if (root != sourceRoot) {
                generation++;
                hasDisplayedFrame = false;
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

    /** Stops or resumes mirror updates for lifecycle pauses. */
    public void setPaused(boolean value) {
        if (destroyed || paused == value) return;
        paused = value;
        if (value) {
            generation++;
            stopVideoTick();
            handler.removeCallbacks(hideCursor);
        } else {
            hasDisplayedFrame = false;
            if (videoSurfaceVisible) startVideoTick();
            content.postInvalidateOnAnimation();
        }
    }

    /** Restores the window to its pre-attach state and releases resources. */
    public void destroy() {
        if (destroyed) return;
        destroyed = true;
        paused = false;
        generation++;
        stopVideoTick();
        detachPreDrawObserver();
        try { handler.removeCallbacks(hideCursor); } catch (Throwable ignored) { }
        releaseSourceRoot();
        removeOverlayViews();
        restoreWindowState();
        try { content.removeOnLayoutChangeListener(layoutListener); } catch (Throwable ignored) { }
        try {
            if (content.getTag(RENDERER_TAG) == this) content.setTag(RENDERER_TAG, null);
        } catch (Throwable ignored) { }
        mirrorView.setMirror(null);
        recycleBitmap(textureBitmap);
        textureBitmap = null;
        recycleBitmap(displayedBitmap);
        displayedBitmap = null;
        recycleBitmap(scratchBitmap);
        scratchBitmap = null;
        hasDisplayedFrame = false;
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
        attachPreDrawObserver();
        updateCursorViews(true);
        if (content.getWidth() > 0 && content.getHeight() > 0) {
            syncMirrorFrame(findVisibleTextureView(content), true);
        }
    }

    private void attachPreDrawObserver() {
        ViewTreeObserver vto = content.getViewTreeObserver();
        if (vto == null || !vto.isAlive()) return;
        if (preDrawObserver == vto) return;
        detachPreDrawObserver();
        vto.addOnPreDrawListener(preDrawListener);
        preDrawObserver = vto;
    }

    private void detachPreDrawObserver() {
        if (preDrawObserver != null) {
            try {
                if (preDrawObserver.isAlive()) preDrawObserver.removeOnPreDrawListener(preDrawListener);
            } catch (Throwable ignored) { }
            preDrawObserver = null;
        }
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
                FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) current;
                params.width = originalWidth;
                params.height = originalHeight;
                params.gravity = originalGravity;
                params.leftMargin = originalLeftMargin;
                params.topMargin = originalTopMargin;
                root.setLayoutParams(params);
            } else if (originalParams != null) {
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

    private void startVideoTick() {
        if (destroyed || paused || videoTickRunning) return;
        videoTickRunning = true;
        Choreographer.getInstance().removeFrameCallback(videoTickCallback);
        Choreographer.getInstance().postFrameCallback(videoTickCallback);
    }

    private void stopVideoTick() {
        videoTickRunning = false;
        try { Choreographer.getInstance().removeFrameCallback(videoTickCallback); } catch (Throwable ignored) { }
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

    private boolean ensureBitmaps(int width, int height) {
        if (width <= 0) width = FALLBACK_EYE_WIDTH;
        if (height <= 0) height = FALLBACK_EYE_HEIGHT;
        boolean displayedOk = displayedBitmap != null && !displayedBitmap.isRecycled()
                && displayedBitmap.getWidth() == width && displayedBitmap.getHeight() == height;
        boolean scratchOk = scratchBitmap != null && !scratchBitmap.isRecycled()
                && scratchBitmap.getWidth() == width && scratchBitmap.getHeight() == height;
        if (displayedOk && scratchOk) return true;
        mirrorView.setMirror(null);
        recycleBitmap(displayedBitmap);
        recycleBitmap(scratchBitmap);
        displayedBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        scratchBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        hasDisplayedFrame = false;
        return displayedBitmap != null && scratchBitmap != null;
    }

    private boolean ensureTextureBitmap(int width, int height) {
        if (width <= 0) width = 1;
        if (height <= 0) height = 1;
        if (textureBitmap != null && !textureBitmap.isRecycled()
                && textureBitmap.getWidth() == width && textureBitmap.getHeight() == height) return true;
        recycleBitmap(textureBitmap);
        textureBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        return textureBitmap != null;
    }

    private static void recycleBitmap(Bitmap b) {
        if (b != null && !b.isRecycled()) b.recycle();
    }

    private void syncMirrorFrame(TextureView activeVideo, boolean forceSwap) {
        if (destroyed || paused) return;
        if (!ensureBitmaps(eyeWidth(), eyeHeight())) return;
        try {
            renderIntoBitmap(scratchBitmap, activeVideo);
            boolean changed = forceSwap || !hasDisplayedFrame || activeVideo != null
                    || !bitmapsSame(scratchBitmap, displayedBitmap);
            if (changed) {
                Bitmap previous = displayedBitmap;
                displayedBitmap = scratchBitmap;
                scratchBitmap = previous;
                hasDisplayedFrame = true;
                mirrorView.setMirror(displayedBitmap);
                mirrorView.invalidate();
            }
        } catch (Throwable ignored) {
            clearMirror();
        }
    }

    private static boolean bitmapsSame(Bitmap a, Bitmap b) {
        if (a == null || b == null || a.isRecycled() || b.isRecycled()) return false;
        return a.sameAs(b);
    }

    private void renderIntoBitmap(Bitmap target, TextureView activeVideo) {
        Canvas canvas = new Canvas(target);
        canvas.drawColor(Color.BLACK);
        int count = content.getChildCount();
        for (int i = 0; i < count; i++) {
            View child = content.getChildAt(i);
            if (child == null || child == mirrorView || child == leftCursorView
                    || child == rightCursorView || child.getVisibility() != View.VISIBLE) {
                continue;
            }
            if (activeVideo != null && isDescendantOrSelf(activeVideo, child)) {
                drawSubtreeWithVideo(canvas, child, activeVideo);
            } else {
                int saved = canvas.save();
                canvas.translate(child.getLeft() + child.getTranslationX(),
                        child.getTop() + child.getTranslationY());
                child.draw(canvas);
                canvas.restoreToCount(saved);
            }
        }
    }

    /**
     * Draws the branch leading to an active {@link TextureView} in exact Z-order
     * without toggling any view visibility. Container backgrounds draw before the
     * video frame; the video frame draws at its exact Z slot via
     * {@link TextureView#getBitmap(Bitmap)}; all sibling overlays (danmaku,
     * subtitles, controls, HUD) draw on top via standard {@link View#draw(Canvas)}.
     */
    private void drawSubtreeWithVideo(Canvas canvas, View view, TextureView videoView) {
        int saved = canvas.save();
        canvas.translate(view.getLeft() + view.getTranslationX(),
                view.getTop() + view.getTranslationY());
        int w = view.getWidth();
        int h = view.getHeight();
        if (w > 0 && h > 0) {
            canvas.clipRect(0, 0, w, h);
        }
        if (view == videoView) {
            drawTextureViewAtOrigin(canvas, videoView);
            canvas.restoreToCount(saved);
            return;
        }
        Drawable bg = view.getBackground();
        if (bg != null && w > 0 && h > 0) {
            bg.setBounds(0, 0, w, h);
            bg.draw(canvas);
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            canvas.translate(-view.getScrollX(), -view.getScrollY());
            int count = group.getChildCount();
            for (int i = 0; i < count; i++) {
                View child = group.getChildAt(i);
                if (child == null || child.getVisibility() != View.VISIBLE) continue;
                if (child == videoView || isDescendantOrSelf(videoView, child)) {
                    drawSubtreeWithVideo(canvas, child, videoView);
                } else {
                    float alpha = child.getAlpha();
                    if (alpha <= 0.0f) continue;
                    int childSaved = alpha < 0.999f
                            ? canvas.saveLayerAlpha(child.getLeft() + child.getTranslationX(),
                                    child.getTop() + child.getTranslationY(),
                                    child.getRight() + child.getTranslationX(),
                                    child.getBottom() + child.getTranslationY(),
                                    Math.round(alpha * 255.0f))
                            : canvas.save();
                    canvas.translate(child.getLeft() + child.getTranslationX(),
                            child.getTop() + child.getTranslationY());
                    Object frameSupplier = child.getTag(STEREO_FRAME_SUPPLIER_TAG);
                    Bitmap suppliedFrame = null;
                    if (frameSupplier instanceof java.util.concurrent.Callable) {
                        try {
                            Object result = ((java.util.concurrent.Callable<?>) frameSupplier).call();
                            if (result instanceof Bitmap) {
                                suppliedFrame = (Bitmap) result;
                            }
                        } catch (Throwable ignored) { }
                    }
                    if (suppliedFrame != null && !suppliedFrame.isRecycled()) {
                        canvas.drawBitmap(suppliedFrame, 0.0f, 0.0f, null);
                    } else {
                        child.draw(canvas);
                    }
                    canvas.restoreToCount(childSaved);
                }
            }
        } else {
            view.draw(canvas);
        }
        canvas.restoreToCount(saved);
    }

    private void drawTextureViewAtOrigin(Canvas canvas, TextureView textureView) {
        if (textureView == null || !textureView.isAvailable()) return;
        int width = textureView.getWidth();
        int height = textureView.getHeight();
        if (width <= 0 || height <= 0) return;
        if (!ensureTextureBitmap(width, height)) return;
        if (textureBitmap == null || textureBitmap.isRecycled()) return;
        textureView.getBitmap(textureBitmap);
        canvas.drawBitmap(textureBitmap, 0.0f, 0.0f, null);
    }

    private static boolean isDescendantOrSelf(View target, View ancestor) {
        if (target == ancestor) return true;
        ViewParent parent = target.getParent();
        while (parent instanceof View) {
            if (parent == ancestor) return true;
            parent = parent.getParent();
        }
        return false;
    }

    private void clearMirror() {
        if (displayedBitmap == null || displayedBitmap.isRecycled()) return;
        try {
            Canvas canvas = new Canvas(displayedBitmap);
            canvas.drawColor(Color.BLACK);
            mirrorView.setMirror(displayedBitmap);
            mirrorView.invalidate();
        } catch (Throwable ignored) { }
    }

    private TextureView findVisibleTextureView(View view) {
        if (view == null || view.getVisibility() != View.VISIBLE
                || view == mirrorView || view == leftCursorView || view == rightCursorView) return null;
        if (view instanceof TextureView) {
            TextureView tv = (TextureView) view;
            return tv.getWidth() > 0 && tv.getHeight() > 0 && tv.isAvailable() ? tv : null;
        }
        if (!(view instanceof ViewGroup)) return null;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) {
            TextureView found = findVisibleTextureView(group.getChildAt(i));
            if (found != null) return found;
        }
        return null;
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
        if (leftCursorView.getX() != leftX) leftCursorView.setX(leftX);
        if (leftCursorView.getY() != leftY) leftCursorView.setY(leftY);
        if (rightCursorView.getX() != rightX) rightCursorView.setX(rightX);
        if (rightCursorView.getY() != leftY) rightCursorView.setY(leftY);
        boolean visible = requested && !cursorTemporarilyHidden;
        int vis = visible ? View.VISIBLE : View.GONE;
        if (leftCursorView.getVisibility() != vis) leftCursorView.setVisibility(vis);
        if (rightCursorView.getVisibility() != vis) rightCursorView.setVisibility(vis);
    }

    private void updateVideoCursorState(boolean visible) {
        if (visible == videoSurfaceVisible) {
            if (visible && !videoTickRunning) startVideoTick();
            return;
        }
        videoSurfaceVisible = visible;
        handler.removeCallbacks(hideCursor);
        if (!visible) {
            stopVideoTick();
            if (cursorTemporarilyHidden) {
                cursorTemporarilyHidden = false;
                updateCursorViews(true);
            }
            return;
        }
        startVideoTick();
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
        if (mirrorParams.width != eyeWidth || mirrorParams.height != eyeHeight
                || mirrorParams.leftMargin != eyeWidth) {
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
