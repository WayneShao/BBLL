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
    private Bitmap stereoFrameBitmap;
    private Canvas stereoFrameCanvas;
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
        if (stereoFrameBitmap == null || stereoFrameBitmap.isRecycled()
                || stereoFrameBitmap.getWidth() != w || stereoFrameBitmap.getHeight() != h) {
            if (stereoFrameBitmap != null && !stereoFrameBitmap.isRecycled()) {
                stereoFrameBitmap.recycle();
            }
            stereoFrameBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            stereoFrameCanvas = new Canvas(stereoFrameBitmap);
        }
        stereoFrameBitmap.eraseColor(Color.TRANSPARENT);
        int save = stereoFrameCanvas.save();
        try {
            if (hasMappedPath) {
                stereoFrameCanvas.clipPath(mappedPath);
            }
            super.dispatchDraw(stereoFrameCanvas);
        } finally {
            stereoFrameCanvas.restoreToCount(save);
        }
        hasCapturedStereoFrame = true;
        return stereoFrameBitmap;
    }

    public void clearStereoFrame() {
        hasCapturedStereoFrame = false;
        if (stereoFrameBitmap != null && !stereoFrameBitmap.isRecycled()) {
            stereoFrameBitmap.recycle();
        }
        stereoFrameBitmap = null;
        stereoFrameCanvas = null;
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        clearStereoFrame();
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        if (hasCapturedStereoFrame && stereoFrameBitmap != null && !stereoFrameBitmap.isRecycled()) {
            hasCapturedStereoFrame = false;
            canvas.drawBitmap(stereoFrameBitmap, 0f, 0f, null);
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
