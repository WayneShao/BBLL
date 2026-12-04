package com.xx.blbl.ui.dialog;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatDialog;
import androidx.core.content.ContextCompat;
import com.xx.blbl.R;
import com.xx.blbl.network.response.AiConclusionResponse;
import com.xx.blbl.network.response.ViewPointModel;
import com.xx.blbl.platform.Presentation;
import com.xx.blbl.playback.pbp.PbpCurve;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Chapters ({@code view_points}) and on-demand AI conclusion dialog.
 *
 * <p>Chapters are supplied by the player and are clickable straight away. The
 * AI section starts in a loading state and asks {@link AiSummarySource} for the
 * conclusion only when the dialog is actually shown. Every response shape is
 * represented explicitly: loading, signed out, model still processing
 * ({@code code == 1}), unavailable/empty, and the finished summary with
 * focusable timestamped outline entries. The dialog itself never calls the
 * network, so the player owns request lifetime and cancellation.</p>
 */
public final class ChaptersAndAiSummaryDialog {

    public static final String TAG_AI_STATUS = "pbp_ai_status";
    public static final String TAG_AI_SUMMARY = "pbp_ai_summary";
    public static final String TAG_CHAPTER_PREFIX = "pbp_chapter_";
    public static final String TAG_AI_PART_PREFIX = "pbp_ai_part_";

    private static final int COLOR_ACCENT = 0xFF3D5AFE;
    private static final int COLOR_FOCUS = 0xFF5C7CFF;
    private static final int COLOR_IDLE = 0x33FFFFFF;

    public interface JumpListener {
        /** Called with a millisecond position when a chapter or AI entry is chosen. */
        void onJumpToMs(long fromMs);
    }

    public interface AiSummarySource {
        /** Starts the AI request; call the callback at most once, on any thread. */
        void load(AiSummaryCallback callback);
    }

    public interface AiSummaryCallback {
        void onConclusion(AiConclusionResponse response);

        void onNotLoggedIn();

        void onUnavailable();
    }

    private ChaptersAndAiSummaryDialog() {
    }

    /**
     * Maps and filters {@code view_points} into chapter ranges. The payload's
     * {@code from}/{@code to} are seconds, so they are converted to milliseconds
     * here exactly once; entries without a positive range or a title are
     * dropped before reaching the dialog and the seek-bar markers.
     */
    public static List<PbpCurve.Chapter> toChapters(List<ViewPointModel> viewPoints, long durationMs) {
        if (viewPoints == null || viewPoints.isEmpty()) {
            return Collections.emptyList();
        }
        List<PbpCurve.Chapter> chapters = new ArrayList<>(viewPoints.size());
        for (ViewPointModel point : viewPoints) {
            if (point == null) {
                continue;
            }
            chapters.add(new PbpCurve.Chapter(
                    point.getFrom() * 1000L, point.getTo() * 1000L, point.getContent()));
        }
        return PbpCurve.filterChapters(chapters, durationMs);
    }

    /**
     * Shows the dialog. {@code jumpListener} and {@code aiSource} may be null;
     * without a source the AI section is omitted entirely.
     */
    public static AppCompatDialog show(Context context, CharSequence title,
            List<PbpCurve.Chapter> chapters, JumpListener jumpListener,
            AiSummarySource aiSource) {
        List<PbpCurve.Chapter> safeChapters =
                chapters == null ? Collections.<PbpCurve.Chapter>emptyList() : chapters;

        final AppCompatDialog dialog = new AppCompatDialog(context, R.style.DialogTheme);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.dialog_background);
        int hPad = dp(context, 24);
        root.setPadding(hPad, dp(context, 18), hPad, dp(context, 14));

        TextView heading = label(context,
                title == null ? context.getString(R.string.pbp_ai_dialog_title) : title.toString(),
                20, R.color.textColor);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(heading);

        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(true);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        scrollLp.topMargin = dp(context, 10);
        root.addView(scroll, scrollLp);

        // AI summary section (only when the player can supply it).
        TextView status = null;
        TextView summary = null;
        LinearLayout outlineContainer = null;
        if (aiSource != null) {
            content.addView(sectionHeader(context, context.getString(R.string.pbp_ai_header)));

            status = label(context, context.getString(R.string.pbp_ai_loading),
                    14, R.color.subTextColor);
            status.setTag(TAG_AI_STATUS);
            LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            statusLp.topMargin = dp(context, 6);
            content.addView(status, statusLp);

            summary = label(context, "", 14, R.color.textColor);
            summary.setTag(TAG_AI_SUMMARY);
            summary.setVisibility(View.GONE);
            LinearLayout.LayoutParams summaryLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            summaryLp.topMargin = dp(context, 6);
            content.addView(summary, summaryLp);

            outlineContainer = new LinearLayout(context);
            outlineContainer.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams outlineLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            outlineLp.topMargin = dp(context, 4);
            content.addView(outlineContainer, outlineLp);
        }

        // Chapters section.
        content.addView(sectionHeader(context, context.getString(R.string.pbp_chapters_header)));
        LinearLayout chapterContainer = new LinearLayout(context);
        chapterContainer.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams chapterLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chapterLp.topMargin = dp(context, 4);
        content.addView(chapterContainer, chapterLp);

        if (safeChapters.isEmpty()) {
            chapterContainer.addView(label(context,
                    context.getString(R.string.pbp_chapters_empty), 14, R.color.subTextColor));
        } else {
            for (int i = 0; i < safeChapters.size(); i++) {
                PbpCurve.Chapter chapter = safeChapters.get(i);
                if (chapter == null) {
                    continue;
                }
                TextView item = row(context,
                        formatTime(chapter.getFromMs()) + "  " + chapter.getTitle());
                item.setTag(TAG_CHAPTER_PREFIX + i);
                item.setOnClickListener(v -> {
                    jump(jumpListener, chapter.getFromMs());
                    dialog.dismiss();
                });
                chapterContainer.addView(item);
            }
        }

        LinearLayout footer = new LinearLayout(context);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setGravity(Gravity.END);
        LinearLayout.LayoutParams footLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        footLp.topMargin = dp(context, 12);
        TextView close = chip(context, context.getString(R.string.pbp_ai_close));
        close.setOnClickListener(v -> dialog.dismiss());
        footer.addView(close);
        root.addView(footer, footLp);

        dialog.setContentView(root);
        Window window = dialog.getWindow();
        if (window != null) {
            DisplayMetrics dm = context.getResources().getDisplayMetrics();
            int width = Math.min(dp(context, 640), Math.round(dm.widthPixels * 0.92f));
            int height = Math.min(dp(context, 540), Math.round(dm.heightPixels * 0.82f));
            window.setLayout(width, height);
            window.setGravity(Gravity.CENTER);
        }
        dialog.setCanceledOnTouchOutside(true);

        final boolean[] closed = {false};
        dialog.setOnDismissListener(d -> closed[0] = true);

        final TextView statusView = status;
        final TextView summaryView = summary;
        final LinearLayout outlineView = outlineContainer;
        final TextView[] firstFocus = {null};
        if (safeChapters != null && !safeChapters.isEmpty()) {
            firstFocus[0] = chapterContainer.getChildCount() > 0
                    ? (TextView) chapterContainer.getChildAt(0) : null;
        }
        final TextView closeView = close;
        dialog.setOnShowListener(d -> {
            if (firstFocus[0] != null) {
                firstFocus[0].requestFocus();
            } else {
                closeView.requestFocus();
            }
        });

        Presentation.show(dialog);

        if (aiSource != null) {
            loadAiSummary(context, aiSource, closed, dialog, statusView, summaryView,
                    outlineView, jumpListener, firstFocus, closeView);
        }
        return dialog;
    }

    private static void loadAiSummary(Context context, AiSummarySource source,
            boolean[] closed, AppCompatDialog dialog, TextView statusView, TextView summaryView,
            LinearLayout outlineView, JumpListener jumpListener, TextView[] firstFocus,
            TextView closeView) {
        final Handler main = new Handler(Looper.getMainLooper());
        final boolean[] delivered = {false};
        AiSummaryCallback callback = new AiSummaryCallback() {
            @Override
            public void onConclusion(AiConclusionResponse response) {
                deliver(main, closed, delivered, () -> renderConclusion(context, response,
                        dialog, statusView, summaryView, outlineView, jumpListener,
                        firstFocus, closeView));
            }

            @Override
            public void onNotLoggedIn() {
                deliver(main, closed, delivered,
                        () -> renderStatus(statusView, context.getString(R.string.pbp_ai_not_logged_in)));
            }

            @Override
            public void onUnavailable() {
                deliver(main, closed, delivered,
                        () -> renderStatus(statusView, context.getString(R.string.pbp_ai_unavailable)));
            }
        };
        try {
            source.load(callback);
        } catch (Exception ignored) {
            callback.onUnavailable();
        }
    }

    private static void renderConclusion(Context context, AiConclusionResponse response,
            AppCompatDialog dialog, TextView statusView, TextView summaryView,
            LinearLayout outlineView, JumpListener jumpListener, TextView[] firstFocus,
            TextView closeView) {
        if (response == null || response.isProcessing()) {
            renderStatus(statusView, context.getString(
                    response == null ? R.string.pbp_ai_unavailable : R.string.pbp_ai_processing));
            return;
        }
        if (!response.isSuccessful()) {
            renderStatus(statusView, context.getString(R.string.pbp_ai_unavailable));
            return;
        }
        if (!response.hasContent()) {
            renderStatus(statusView, context.getString(R.string.pbp_ai_empty));
            return;
        }

        statusView.setVisibility(View.GONE);
        String summary = response.getSummary().trim();
        if (!summary.isEmpty()) {
            summaryView.setText(summary);
            summaryView.setVisibility(View.VISIBLE);
        }

        int partIndex = 0;
        for (AiConclusionResponse.Outline outline : response.getOutline()) {
            if (outline == null) {
                continue;
            }
            String outlineTitle = outline.getTitle().trim();
            if (!outlineTitle.isEmpty()) {
                TextView header = label(context, outlineTitle, 14, R.color.textColor);
                header.setTypeface(Typeface.DEFAULT_BOLD);
                LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                hp.topMargin = dp(context, 10);
                outlineView.addView(header, hp);
            }
            for (AiConclusionResponse.Part part : outline.getPartOutline()) {
                if (part == null || part.getContent().trim().isEmpty()) {
                    continue;
                }
                long fromMs = part.getTimestampMs();
                TextView item = row(context,
                        formatTime(fromMs) + "  " + part.getContent().trim());
                item.setTag(TAG_AI_PART_PREFIX + partIndex);
                item.setOnClickListener(v -> {
                    jump(jumpListener, fromMs);
                    dialog.dismiss();
                });
                if (firstFocus[0] == null) {
                    firstFocus[0] = item;
                }
                outlineView.addView(item);
                partIndex++;
            }
        }
        // The AI reply may arrive while the user is already browsing the chapter
        // list or the outline; only install a default focus when nothing owns it.
        if (!hasValidFocus(dialog)) {
            if (firstFocus[0] != null && firstFocus[0].isShown()) {
                firstFocus[0].requestFocus();
            } else {
                closeView.requestFocus();
            }
        }
    }

    /** True when the dialog, or its content root, already owns a focused view. */
    private static boolean hasValidFocus(AppCompatDialog dialog) {
        if (dialog == null) {
            return false;
        }
        if (dialog.getCurrentFocus() != null) {
            return true;
        }
        View contentRoot = dialog.findViewById(android.R.id.content);
        return contentRoot != null && contentRoot.findFocus() != null;
    }

    private static void deliver(Handler main, boolean[] closed, boolean[] delivered,
            Runnable action) {
        Runnable guarded = () -> {
            if (closed[0] || delivered[0]) {
                return;
            }
            delivered[0] = true;
            action.run();
        };
        if (Looper.myLooper() == Looper.getMainLooper()) {
            guarded.run();
        } else {
            main.post(guarded);
        }
    }

    private static void renderStatus(TextView statusView, String text) {
        statusView.setText(text);
        statusView.setVisibility(View.VISIBLE);
    }

    private static void jump(JumpListener listener, long fromMs) {
        if (listener != null) {
            listener.onJumpToMs(fromMs);
        }
    }

    private static TextView sectionHeader(Context context, String text) {
        TextView header = label(context, text, 16, R.color.textColor);
        header.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(context, 12);
        header.setLayoutParams(lp);
        return header;
    }

    private static TextView label(Context context, String text, float sp, int colorRes) {
        TextView tv = new TextView(context);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTextColor(ContextCompat.getColor(context, colorRes));
        return tv;
    }

    private static TextView row(Context context, String text) {
        TextView tv = new TextView(context);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tv.setTextColor(ContextCompat.getColor(context, R.color.textColor));
        tv.setGravity(Gravity.CENTER_VERTICAL);
        tv.setSingleLine(false);
        tv.setPadding(dp(context, 12), dp(context, 9), dp(context, 12), dp(context, 9));
        tv.setFocusable(true);
        tv.setFocusableInTouchMode(false);
        tv.setClickable(true);
        tv.setBackground(rowBg(context));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(context, 6);
        tv.setLayoutParams(lp);
        return tv;
    }

    private static TextView chip(Context context, String text) {
        TextView tv = new TextView(context);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tv.setTextColor(ContextCompat.getColor(context, R.color.textColor));
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(context, 16), dp(context, 9), dp(context, 16), dp(context, 9));
        tv.setFocusable(true);
        tv.setFocusableInTouchMode(false);
        tv.setClickable(true);
        tv.setBackground(rowBg(context));
        return tv;
    }

    private static Drawable rowBg(Context context) {
        float radius = dp(context, 8);
        int stroke = dp(context, 2);
        StateListDrawable states = new StateListDrawable();

        GradientDrawable focused = new GradientDrawable();
        focused.setColor(COLOR_FOCUS);
        focused.setCornerRadius(radius);
        focused.setStroke(stroke, 0xFFFFFFFF);
        states.addState(new int[]{android.R.attr.state_focused}, focused);

        GradientDrawable idle = new GradientDrawable();
        idle.setColor(COLOR_IDLE);
        idle.setCornerRadius(radius);
        states.addState(new int[0], idle);
        return states;
    }

    static String formatTime(long positionMs) {
        long seconds = Math.max(0L, positionMs) / 1000L;
        long hours = seconds / 3600L;
        long minutes = (seconds % 3600L) / 60L;
        long secs = seconds % 60L;
        if (hours > 0L) {
            return String.format(java.util.Locale.US, "%d:%02d:%02d", hours, minutes, secs);
        }
        return String.format(java.util.Locale.US, "%02d:%02d", minutes, secs);
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
