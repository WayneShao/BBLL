package com.xx.blbl.ui.view.exoplayer;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.widget.FrameLayout;
import com.xx.blbl.danmaku.mask.DanmakuMaskParser;

/**
 * Transparent container wrapping ONLY {@code dmk_view}. When a valid portrait
 * mask frame is active, clips the danmaku canvas to the mapped non-portrait
 * region inside the real video display rect; otherwise draws normally.
 */
public final class MaskedDanmakuContainer extends FrameLayout {

    private DanmakuMaskParser.MaskFrame activeFrame;
    private final RectF videoRect = new RectF();
    private final Matrix transformMatrix = new Matrix();
    private final Path mappedPath = new Path();
    private boolean hasMappedPath = false;
    private Bitmap stereoFrontBitmap;
    private Canvas stereoFrontCanvas;
    private Bitmap stereoBackBitmap;
    private Canvas stereoBackCanvas;
    private boolean hasCapturedStereoFrame = false;

    public MaskedDanmakuContainer(Context context) {
        this(context, null);
    }

    public MaskedDanmakuContainer(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    /** Matches {@code MainStereoRenderer.STEREO_FRAME_SUPPLIER_TAG} without importing rayneo classes. */
    private static final int STEREO_FRAME_SUPPLIER_TAG = 0x7e00bb04;

    public MaskedDanmakuContainer(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setTag(STEREO_FRAME_SUPPLIER_TAG, (java.util.concurrent.Callable<Bitmap>) this::captureStereoFrame);
    }

    public void setMaskFrame(DanmakuMaskParser.MaskFrame frame, RectF displayVideoRect) {
        this.activeFrame = frame;
        if (frame == null || frame.clipPath == null || displayVideoRect == null
                || displayVideoRect.width() <= 1f || displayVideoRect.height() <= 1f
                || frame.sourceWidth <= 0f || frame.sourceHeight <= 0f) {
            this.hasMappedPath = false;
            invalidate();
            return;
        }
        this.videoRect.set(displayVideoRect);
        this.transformMatrix.reset();
        this.transformMatrix.setScale(
                this.videoRect.width() / frame.sourceWidth,
                this.videoRect.height() / frame.sourceHeight);
        this.transformMatrix.postTranslate(this.videoRect.left, this.videoRect.top);
        this.mappedPath.reset();
        frame.clipPath.transform(this.transformMatrix, this.mappedPath);
        this.hasMappedPath = true;
        invalidate();
    }

    public void clearMask() {
        if (this.activeFrame != null || this.hasMappedPath) {
            this.activeFrame = null;
            this.hasMappedPath = false;
            invalidate();
        }
    }

    public boolean isMaskActive() {
        return this.hasMappedPath;
    }

    /**
     * Renders the danmaku subtree (with any active portrait mask clip) once into a
     * reusable software bitmap so RayNeo left and right eyes present the exact same
     * danmaku timestamp with zero inter-eye drift and half the draw work. Never
     * allocated on TV builds.
     */
    public Bitmap captureStereoFrame() {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            hasCapturedStereoFrame = false;
            return null;
        }
        if (willNotDraw()) {
            // Ensure Android HWUI records MaskedDanmakuContainer's own DisplayList when
            // invalidated below so left-eye performDraw() always invokes dispatchDraw()
            // and blits stereoFrontBitmap instead of letting child dmk_view's RenderNode
            // draw at a second timestamp.
            setWillNotDraw(false);
        }
        boolean frontOk = stereoFrontBitmap != null && !stereoFrontBitmap.isRecycled()
                && stereoFrontBitmap.getWidth() == w && stereoFrontBitmap.getHeight() == h;
        boolean backOk = stereoBackBitmap != null && !stereoBackBitmap.isRecycled()
                && stereoBackBitmap.getWidth() == w && stereoBackBitmap.getHeight() == h;
        if (!frontOk || !backOk) {
            recycleBitmap(stereoFrontBitmap);
            recycleBitmap(stereoBackBitmap);
            stereoFrontBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            stereoFrontCanvas = new Canvas(stereoFrontBitmap);
            stereoBackBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            stereoBackCanvas = new Canvas(stereoBackBitmap);
        }
        stereoBackBitmap.eraseColor(Color.TRANSPARENT);
        int save = stereoBackCanvas.save();
        try {
            if (hasMappedPath) {
                stereoBackCanvas.clipPath(mappedPath);
            }
            super.dispatchDraw(stereoBackCanvas);
        } finally {
            stereoBackCanvas.restoreToCount(save);
        }
        Bitmap prevFront = stereoFrontBitmap;
        Canvas prevFrontCanvas = stereoFrontCanvas;
        stereoFrontBitmap = stereoBackBitmap;
        stereoFrontCanvas = stereoBackCanvas;
        stereoBackBitmap = prevFront;
        stereoBackCanvas = prevFrontCanvas;
        hasCapturedStereoFrame = true;
        // Mark this container dirty before performDraw() of the same VSync so HWUI
        // re-records dispatchDraw() and presents stereoFrontBitmap on the left eye.
        invalidate();
        return stereoFrontBitmap;
    }

    private static void recycleBitmap(Bitmap b) {
        if (b != null && !b.isRecycled()) {
            b.recycle();
        }
    }

    public void clearStereoFrame() {
        hasCapturedStereoFrame = false;
        recycleBitmap(stereoFrontBitmap);
        recycleBitmap(stereoBackBitmap);
        stereoFrontBitmap = null;
        stereoFrontCanvas = null;
        stereoBackBitmap = null;
        stereoBackCanvas = null;
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        clearStereoFrame();
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        if (hasCapturedStereoFrame && stereoFrontBitmap != null && !stereoFrontBitmap.isRecycled()) {
            hasCapturedStereoFrame = false;
            canvas.drawBitmap(stereoFrontBitmap, 0f, 0f, null);
            return;
        }
        if (!hasMappedPath) {
            super.dispatchDraw(canvas);
            return;
        }
        int save = canvas.save();
        try {
            canvas.clipPath(mappedPath);
            super.dispatchDraw(canvas);
        } finally {
            canvas.restoreToCount(save);
        }
    }
}
