package com.xx.blbl.rayneo;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.PorterDuff;
import android.graphics.RecordingCanvas;
import android.graphics.RenderNode;
import android.os.Build;

/** Records one content traversal, then reuses it for both eyes. No View-private reflection. */
final class StereoDraw {
    interface Content { void draw(Canvas canvas); }
    private RenderNode node;
    private Bitmap software;
    long recordings;
    long softwareRecordings;

    void draw(Canvas canvas, int eyeWidth, int height, Content content) {
        if (eyeWidth < 1 || height < 1) return;
        if (Build.VERSION.SDK_INT >= 29 && canvas.isHardwareAccelerated()) {
            if (node == null) {
                node = new RenderNode("BBLL single-eye content");
                node.setUseCompositingLayer(true, null);
            }
            node.setPosition(0, 0, eyeWidth, height);
            RecordingCanvas recording = node.beginRecording(eyeWidth, height);
            try { content.draw(recording); recordings++; }
            finally { node.endRecording(); }
            for (int eye = 0; eye < 2; eye++) {
                int saved = canvas.save();
                canvas.translate(eye * eyeWidth, 0); canvas.clipRect(0, 0, eyeWidth, height);
                canvas.drawRenderNode(node); canvas.restoreToCount(saved);
            }
        } else {
            // Explicit software snapshots cannot replay RenderNode. Keep their single-traversal semantics.
            if (software == null || software.getWidth() != eyeWidth || software.getHeight() != height) {
                if (software != null) software.recycle();
                software = Bitmap.createBitmap(eyeWidth, height, Bitmap.Config.ARGB_8888);
            }
            Canvas recording = new Canvas(software); recording.drawColor(0, PorterDuff.Mode.CLEAR);
            content.draw(recording); softwareRecordings++;
            canvas.drawBitmap(software, 0, 0, null); canvas.drawBitmap(software, eyeWidth, 0, null);
        }
    }

    void release() {
        if (node != null) { node.discardDisplayList(); node = null; }
        if (software != null) { software.recycle(); software = null; }
    }
}
