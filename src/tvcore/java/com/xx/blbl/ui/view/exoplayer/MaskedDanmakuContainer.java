package com.xx.blbl.ui.view.exoplayer;

import android.content.Context;
import android.graphics.Canvas;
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

    public MaskedDanmakuContainer(Context context) {
        this(context, null);
    }

    public MaskedDanmakuContainer(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public MaskedDanmakuContainer(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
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

    @Override
    protected void dispatchDraw(Canvas canvas) {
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
