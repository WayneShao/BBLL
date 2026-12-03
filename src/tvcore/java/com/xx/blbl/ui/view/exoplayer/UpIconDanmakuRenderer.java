package com.xx.blbl.ui.view.exoplayer;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import com.kuaishou.akdanmaku.DanmakuConfig;
import com.kuaishou.akdanmaku.data.DanmakuItem;
import com.kuaishou.akdanmaku.render.SimpleRenderer;
import com.kuaishou.akdanmaku.ui.DanmakuDisplayer;
import com.kuaishou.akdanmaku.utils.Size;

/**
 * Renders danmaku whose style is {@code DanmakuItemData.DANMAKU_STYLE_ICON_UP}: a rounded translucent
 * pill with the "up" icon drawn on its left edge, and the normal text drawn after it.
 *
 * <p>This is the source port of the app's shipped {@code q5.a} renderer (a {@code q4.d} =
 * {@code SimpleRenderer} subclass).
 */
final class UpIconDanmakuRenderer extends SimpleRenderer {

    public static final int DEFAULT_DARK_COLOR = Color.argb(0x66, 0, 0, 0);

    private static final int PADDING_HORIZONTAL = 26;
    private static final int PADDING_VERTICAL = 12;
    private static final float TEXT_TRANSLATE_Y = 12.0f;
    private static final int ICON_TEXT_GAP = 8;
    private static final int MEASURE_EXTRA_WIDTH = 52;

    private final Drawable icon;
    private final Paint backgroundPaint;
    private final RectF backgroundRect;

    UpIconDanmakuRenderer(Drawable icon) {
        if (icon == null) {
            throw new NullPointerException("icon");
        }
        this.icon = icon;
        Paint paint = new Paint();
        paint.setAntiAlias(true);
        paint.setColor(DEFAULT_DARK_COLOR);
        this.backgroundPaint = paint;
        this.backgroundRect = new RectF();
    }

    @Override
    public void draw(DanmakuItem item, Canvas canvas, DanmakuDisplayer displayer, DanmakuConfig config) {
        if (item == null) {
            throw new NullPointerException("item");
        }
        if (canvas == null) {
            throw new NullPointerException("canvas");
        }
        if (displayer == null) {
            throw new NullPointerException("displayer");
        }
        if (config == null) {
            throw new NullPointerException("config");
        }

        backgroundRect.set(0.0f, 0.0f, canvas.getWidth(), canvas.getHeight());
        float radius = canvas.getHeight() * 0.5f;
        canvas.drawRoundRect(backgroundRect, radius, radius, backgroundPaint);

        int height = canvas.getHeight();
        int iconHeight = height - 2 * PADDING_VERTICAL;
        int iconWidth = (int) (iconHeight * (icon.getIntrinsicWidth() / (float) icon.getIntrinsicHeight()));
        icon.setBounds(
                PADDING_HORIZONTAL,
                PADDING_VERTICAL,
                PADDING_HORIZONTAL + iconWidth,
                height - PADDING_VERTICAL);
        icon.draw(canvas);

        int saved = canvas.save();
        canvas.translate(iconWidth + PADDING_HORIZONTAL + ICON_TEXT_GAP, TEXT_TRANSLATE_Y);
        try {
            super.draw(item, canvas, displayer, config);
        } finally {
            canvas.restoreToCount(saved);
        }
    }

    @Override
    public Size measure(DanmakuItem item, DanmakuDisplayer displayer, DanmakuConfig config) {
        Size textSize = super.measure(item, displayer, config);
        int iconWidth = (int) (textSize.getHeight()
                * (icon.getIntrinsicWidth() / (float) icon.getIntrinsicHeight()));
        return new Size(
                textSize.getWidth() + MEASURE_EXTRA_WIDTH + iconWidth + ICON_TEXT_GAP,
                textSize.getHeight() + 2 * PADDING_VERTICAL);
    }
}
