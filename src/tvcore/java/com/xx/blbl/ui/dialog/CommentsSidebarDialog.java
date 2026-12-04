package com.xx.blbl.ui.dialog;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatDialog;
import androidx.core.content.ContextCompat;
import com.google.android.flexbox.FlexWrap;
import com.google.android.flexbox.FlexboxLayout;
import com.xx.blbl.R;
import com.xx.blbl.network.response.CommentItemModel;
import com.xx.blbl.network.response.VideoCommentsResponse;
import com.xx.blbl.platform.Presentation;
import com.xx.blbl.playback.CommentTimestampParser;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Right-hand comment sidebar used by the player.
 *
 * <p>The panel occupies the right edge of the logical content area and is
 * 48% of that width: the full screen on a 1920x1080 TV and one eye panel on
 * the RayNeo X3 Pro, because {@link Presentation#show} wraps the dialog and
 * the panel is measured from its own root instead of the physical display.
 * Comment text is scanned for
 * {@code mm:ss} and {@code h:mm:ss} positions; every one becomes a focusable
 * chip that jumps the player and closes the panel. Hot/latest switching,
 * paging and nested replies are all driven through {@link CommentSource}, so
 * this view owns no network code and the player keeps request lifetime.</p>
 *
 * <p>Every actionable control is a focusable, clickable {@link TextView}, so a
 * TV D-pad and the RayNeo touchpad both work without extra key handling.</p>
 */
public final class CommentsSidebarDialog {

    /** Comment ordering requested from the API. */
    public enum Sort {
        HOT,
        LATEST
    }

    /** Called with a millisecond position when a comment timestamp is chosen. */
    public interface JumpListener {
        void onJumpToMs(long positionMs);
    }

    /** Data callbacks; the player may deliver them on any thread. */
    public interface CommentSource {
        /**
         * Loads one root-comment page.
         *
         * @param sort   requested ordering
         * @param cursor opaque {@code pagination_str} token, {@code null} on
         *               the first page
         * @param callback called at most once
         */
        void load(Sort sort, String cursor, PageCallback callback);

        /**
         * Loads one nested-reply page for {@code rootRpid}.
         *
         * @param page one-based reply page, matching the reply endpoint
         */
        void loadReplies(String rootRpid, int page, ReplyCallback callback);
    }

    public interface PageCallback {
        void onPage(VideoCommentsResponse response);

        void onError();
    }

    public interface ReplyCallback {
        void onReplies(VideoCommentsResponse response);

        void onError();
    }

    public static final String TAG_SORT_HOT = "comments:sort:hot";
    public static final String TAG_SORT_LATEST = "comments:sort:latest";
    public static final String TAG_CLOSE = "comments:close";
    public static final String TAG_COUNT = "comments:count";
    public static final String TAG_STATUS = "comments:status";
    public static final String TAG_RETRY = "comments:retry";
    public static final String TAG_LIST = "comments:list";
    public static final String TAG_LOAD_MORE = "comments:load_more";
    public static final String TAG_COMMENT_PREFIX = "comments:item:";
    public static final String TAG_TIMESTAMP_PREFIX = "comments:ts:";
    public static final String TAG_REPLY_TOGGLE_PREFIX = "comments:reply_toggle:";
    public static final String TAG_REPLY_PREFIX = "comments:reply:";
    public static final String TAG_MORE_REPLIES_PREFIX = "comments:more_replies:";
    public static final String TAG_PANEL = "comments:panel";
    public static final String TAG_ROOT = "comments:root";

    /** Panel width as a fraction of the logical dialog root (46%..52%). */
    public static final float PANEL_WIDTH_RATIO = 0.48f;

    private static final int COLOR_SELECTED = 0xFF3D5AFE;
    private static final int COLOR_FOCUS = 0xFF5C7CFF;
    private static final int COLOR_IDLE = 0x33FFFFFF;
    private static final int COLOR_ROW = 0x1AFFFFFF;
    private static final int COLOR_SCRIM = 0x66000000;

    private CommentsSidebarDialog() {
    }

    /** Shows the sidebar with hot comments first and an unknown duration. */
    public static AppCompatDialog show(Context context, CommentSource source,
            JumpListener listener) {
        return show(context, Sort.HOT, 0L, source, listener);
    }

    /** Shows the sidebar with the given initial ordering. */
    public static AppCompatDialog show(Context context, Sort initialSort,
            CommentSource source, JumpListener listener) {
        return show(context, initialSort, 0L, source, listener);
    }

    /**
     * Shows the sidebar.
     *
     * @param durationMs known video duration, or a non-positive value when
     *                   timestamps should not be range-checked
     */
    public static AppCompatDialog show(Context context, Sort initialSort, long durationMs,
            final CommentSource source, final JumpListener listener) {
        final Sort startSort = initialSort == null ? Sort.HOT : initialSort;
        final long duration = durationMs;

        final AppCompatDialog dialog = new AppCompatDialog(context, R.style.DialogTheme);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        SidebarLayout root = new SidebarLayout(context);
        root.setTag(TAG_ROOT);
        root.setBackgroundColor(Color.TRANSPARENT);

        View scrim = new View(context);
        scrim.setBackgroundColor(COLOR_SCRIM);
        scrim.setClickable(true);
        scrim.setFocusable(false);
        scrim.setOnClickListener(v -> dialog.dismiss());
        root.addView(scrim, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout sidebar = new LinearLayout(context);
        sidebar.setOrientation(LinearLayout.VERTICAL);
        sidebar.setBackgroundResource(R.drawable.dialog_background);
        int hPad = dp(context, 18);
        sidebar.setPadding(hPad, dp(context, 16), hPad, dp(context, 14));

        // Header: title, count and close.
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = label(context, context.getString(R.string.comments_sidebar_title),
                20, R.color.textColor);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        header.addView(title, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView close = chip(context, context.getString(R.string.comments_sidebar_close));
        close.setTag(TAG_CLOSE);
        close.setOnClickListener(v -> dialog.dismiss());
        header.addView(close);
        sidebar.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final TextView countView = label(context, "", 13, R.color.subTextColor);
        countView.setTag(TAG_COUNT);
        LinearLayout.LayoutParams countLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        countLp.topMargin = dp(context, 4);
        sidebar.addView(countView, countLp);

        // Hot/latest switch.
        LinearLayout sortRow = new LinearLayout(context);
        sortRow.setOrientation(LinearLayout.HORIZONTAL);
        final TextView hot = sortChip(context, context.getString(R.string.comments_sidebar_hot));
        hot.setTag(TAG_SORT_HOT);
        final TextView latest = sortChip(context,
                context.getString(R.string.comments_sidebar_latest));
        latest.setTag(TAG_SORT_LATEST);
        LinearLayout.LayoutParams hotLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hotLp.setMarginEnd(dp(context, 10));
        sortRow.addView(hot, hotLp);
        sortRow.addView(latest, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams sortLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sortLp.topMargin = dp(context, 10);
        sidebar.addView(sortRow, sortLp);

        // Loading / empty / error state with a retry chip.
        LinearLayout statusBox = new LinearLayout(context);
        statusBox.setOrientation(LinearLayout.VERTICAL);
        final TextView status = label(context,
                context.getString(R.string.comments_sidebar_loading), 14, R.color.subTextColor);
        status.setTag(TAG_STATUS);
        statusBox.addView(status);
        final TextView retry = chip(context, context.getString(R.string.comments_sidebar_retry));
        retry.setTag(TAG_RETRY);
        retry.setVisibility(View.GONE);
        LinearLayout.LayoutParams retryLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        retryLp.topMargin = dp(context, 8);
        statusBox.addView(retry, retryLp);
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        statusLp.topMargin = dp(context, 10);
        sidebar.addView(statusBox, statusLp);

        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(true);
        final LinearLayout list = new LinearLayout(context);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setTag(TAG_LIST);
        scroll.addView(list, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        scrollLp.topMargin = dp(context, 8);
        sidebar.addView(scroll, scrollLp);

        final TextView more = chip(context,
                context.getString(R.string.comments_sidebar_load_more));
        more.setTag(TAG_LOAD_MORE);
        more.setVisibility(View.GONE);
        LinearLayout.LayoutParams moreLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        moreLp.topMargin = dp(context, 10);
        sidebar.addView(more, moreLp);

        sidebar.setTag(TAG_PANEL);
        root.addView(sidebar, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        dialog.setContentView(root);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setDimAmount(0f);
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT);
            window.setGravity(Gravity.CENTER);
        }
        dialog.setCanceledOnTouchOutside(false);

        final Panel panel = new Panel(context, dialog, startSort, duration, source, listener,
                list, status, countView, retry, more, hot, latest);
        hot.setOnClickListener(v -> panel.switchSort(Sort.HOT));
        latest.setOnClickListener(v -> panel.switchSort(Sort.LATEST));
        retry.setOnClickListener(v -> panel.reload());
        more.setOnClickListener(v -> panel.loadNext());
        dialog.setOnKeyListener((d, keyCode, event) -> panel.handleKey(keyCode, event));

        dialog.setOnShowListener(d -> {
            if (startSort == Sort.LATEST) {
                latest.requestFocus();
            } else {
                hot.requestFocus();
            }
        });

        Presentation.show(dialog);
        panel.reload();
        return dialog;
    }

    /** Holds the loaded pages, renders rows and owns request generations. */
    private static final class Panel {
        final Context context;
        final AppCompatDialog dialog;
        final long durationMs;
        final CommentSource source;
        final JumpListener listener;
        final LinearLayout list;
        final TextView status;
        final TextView countView;
        final TextView retry;
        final TextView more;
        final TextView hot;
        final TextView latest;
        final Handler main = new Handler(Looper.getMainLooper());
        final List<CommentItemModel> items = new ArrayList<>();
        final List<ReplyGroup> expandedGroups = new ArrayList<>();

        Sort sort;
        String cursor;
        int total;
        int generation;
        int timestampIndex;
        int commentIndex;
        boolean loading;

        Panel(Context context, AppCompatDialog dialog, Sort sort, long durationMs,
                CommentSource source, JumpListener listener, LinearLayout list, TextView status,
                TextView countView, TextView retry, TextView more, TextView hot, TextView latest) {
            this.context = context;
            this.dialog = dialog;
            this.sort = sort;
            this.durationMs = durationMs;
            this.source = source;
            this.listener = listener;
            this.list = list;
            this.status = status;
            this.countView = countView;
            this.retry = retry;
            this.more = more;
            this.hot = hot;
            this.latest = latest;
        }

        void switchSort(Sort next) {
            if (next == null) {
                return;
            }
            if (next != sort) {
                sort = next;
                reload();
            }
            syncSort();
        }

        /**
         * Back collapses the most recently opened reply thread before the
         * dialog itself is dismissed.
         */
        boolean handleKey(int keyCode, KeyEvent event) {
            if (keyCode != KeyEvent.KEYCODE_BACK || expandedGroups.isEmpty()) {
                return false;
            }
            if (event.getAction() != KeyEvent.ACTION_UP) {
                return true;
            }
            ReplyGroup group = expandedGroups.remove(expandedGroups.size() - 1);
            group.collapse();
            group.toggle.requestFocus();
            return true;
        }

        void reload() {
            generation++;
            loading = false;
            items.clear();
            cursor = null;
            total = 0;
            syncSort();
            renderList();
            showState(R.string.comments_sidebar_loading, false);
            final int gen = generation;
            final Sort requested = sort;
            if (source == null) {
                showState(R.string.comments_sidebar_empty, false);
                return;
            }
            try {
                source.load(requested, null, new PageCallback() {
                    @Override
                    public void onPage(VideoCommentsResponse response) {
                        runOnMain(() -> applyPage(gen, response, false));
                    }

                    @Override
                    public void onError() {
                        runOnMain(() -> fail(gen));
                    }
                });
            } catch (RuntimeException error) {
                fail(gen);
            }
        }

        void loadNext() {
            if (loading || cursor == null || source == null) {
                return;
            }
            loading = true;
            final int gen = generation;
            final Sort requested = sort;
            final String next = cursor;
            more.setText(R.string.comments_sidebar_loading);
            more.setEnabled(false);
            try {
                source.load(requested, next, new PageCallback() {
                    @Override
                    public void onPage(VideoCommentsResponse response) {
                        runOnMain(() -> applyPage(gen, response, true));
                    }

                    @Override
                    public void onError() {
                        runOnMain(() -> fail(gen));
                    }
                });
            } catch (RuntimeException error) {
                fail(gen);
            }
        }

        void applyPage(int gen, VideoCommentsResponse response, boolean append) {
            if (gen != generation || !dialog.isShowing()) {
                return;
            }
            loading = false;
            if (response == null || response.getCode() != 0) {
                fail(gen);
                return;
            }
            List<CommentItemModel> page = response.collectPinnedAndReplies();
            if (!append) {
                items.clear();
            }
            int newItems = 0;
            Set<String> seen = new HashSet<>();
            for (CommentItemModel existing : items) {
                String id = existing.effectiveRpid();
                if (!id.isEmpty()) {
                    seen.add(id);
                }
            }
            for (CommentItemModel item : page) {
                if (item == null) {
                    continue;
                }
                String id = item.effectiveRpid();
                if (id.isEmpty() || seen.add(id)) {
                    items.add(item);
                    newItems++;
                }
            }
            int all = response.allCount();
            if (all > 0) {
                total = all;
            } else if (total <= 0) {
                total = items.size();
            }
            cursor = response.isEnd() ? null : response.nextOffset();
            // A page that repeats known rpids, or an empty page, would make
            // "load more" spin forever; stop paging even if the cursor is set.
            if (page.isEmpty() || (append && newItems == 0)) {
                cursor = null;
            }
            if (items.isEmpty()) {
                showState(R.string.comments_sidebar_empty, false);
                renderList();
                return;
            }
            status.setVisibility(View.GONE);
            retry.setVisibility(View.GONE);
            renderList();
        }

        void fail(int gen) {
            if (gen != generation || !dialog.isShowing()) {
                return;
            }
            loading = false;
            showState(R.string.comments_sidebar_error, true);
            if (items.isEmpty()) {
                renderList();
            } else {
                more.setVisibility(View.GONE);
            }
        }

        void renderList() {
            list.removeAllViews();
            // Rows (and their ReplyGroups) are rebuilt from scratch; stale groups
            // must not survive in the back-collapse stack.
            expandedGroups.clear();
            timestampIndex = 0;
            commentIndex = 0;
            if (items.isEmpty()) {
                countView.setVisibility(View.GONE);
                more.setVisibility(View.GONE);
                return;
            }
            for (CommentItemModel item : items) {
                int index = commentIndex++;
                addCommentRow(list, item, 0, index);
            }
            if (total > 0) {
                countView.setText(context.getString(R.string.comments_sidebar_count, total));
                countView.setVisibility(View.VISIBLE);
            } else {
                countView.setVisibility(View.GONE);
            }
            updateMore();
        }

        void updateMore() {
            more.setEnabled(true);
            if (items.isEmpty()) {
                more.setVisibility(View.GONE);
                return;
            }
            more.setVisibility(View.VISIBLE);
            if (cursor != null && source != null) {
                more.setText(R.string.comments_sidebar_load_more);
                more.setFocusable(true);
                more.setFocusableInTouchMode(false);
                more.setClickable(true);
            } else {
                more.setText(R.string.comments_sidebar_no_more);
                more.setFocusable(false);
                more.setClickable(false);
            }
        }

        void showState(int textRes, boolean retryVisible) {
            status.setText(textRes);
            status.setVisibility(View.VISIBLE);
            retry.setVisibility(retryVisible ? View.VISIBLE : View.GONE);
        }

        void syncSort() {
            hot.setSelected(sort == Sort.HOT);
            latest.setSelected(sort == Sort.LATEST);
        }

        void addCommentRow(LinearLayout parent, CommentItemModel item, int depth, int index) {
            if (item == null) {
                return;
            }
            LinearLayout box = new LinearLayout(context);
            box.setOrientation(LinearLayout.VERTICAL);
            int hPad = dp(context, 11);
            box.setPadding(hPad, dp(context, 9), hPad, dp(context, 9));
            box.setBackground(rowBackground(context, depth == 0));
            if (depth == 0) {
                box.setTag(TAG_COMMENT_PREFIX + index);
            }
            LinearLayout.LayoutParams boxLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            boxLp.topMargin = dp(context, 7);
            parent.addView(box, boxLp);

            String author = item.effectiveAuthor().trim();
            if (author.isEmpty()) {
                author = context.getString(R.string.comments_sidebar_author_unknown);
            }
            String meta = author;
            if (item.getLike() > 0) {
                meta = author + "    "
                        + context.getString(R.string.comments_sidebar_like_count, item.getLike());
            }
            box.addView(label(context, meta, 13, R.color.subTextColor));

            String message = item.effectiveMessage();
            TextView body = label(context, message, 15, R.color.textColor);
            body.setLineSpacing(dp(context, 2), 1f);
            LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bodyLp.topMargin = dp(context, 4);
            box.addView(body, bodyLp);

            List<CommentTimestampParser.TimestampMatch> stamps =
                    CommentTimestampParser.parse(message, durationMs);
            if (!stamps.isEmpty()) {
                FlexboxLayout stampRow = new FlexboxLayout(context);
                stampRow.setFlexWrap(FlexWrap.WRAP);
                for (CommentTimestampParser.TimestampMatch stamp : stamps) {
                    TextView jump = chip(context, formatTime(stamp.getTimeMs()));
                    jump.setTag(TAG_TIMESTAMP_PREFIX + (timestampIndex++));
                    jump.setContentDescription(context.getString(
                            R.string.comments_sidebar_jump_hint,
                            formatTime(stamp.getTimeMs())));
                    final long target = stamp.getTimeMs();
                    jump.setOnClickListener(v -> jump(target));
                    FlexboxLayout.LayoutParams chipLp = new FlexboxLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT);
                    chipLp.setMargins(0, dp(context, 6), dp(context, 8), 0);
                    stampRow.addView(jump, chipLp);
                }
                LinearLayout.LayoutParams stampLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                box.addView(stampRow, stampLp);
            }

            int replyCount = item.effectiveReplyCount();
            List<CommentItemModel> preview = item.collectPinnedAndReplies();
            if (depth == 0 && (replyCount > 0 || !preview.isEmpty())) {
                final ReplyGroup group = new ReplyGroup(item, index, preview);
                LinearLayout.LayoutParams toggleLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                toggleLp.topMargin = dp(context, 8);
                box.addView(group.toggle, toggleLp);
                LinearLayout.LayoutParams groupLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                box.addView(group.container, groupLp);
            }
        }

        void jump(long positionMs) {
            if (listener != null) {
                listener.onJumpToMs(positionMs);
            }
            dialog.dismiss();
        }

        void runOnMain(Runnable action) {
            if (Looper.myLooper() == Looper.getMainLooper()) {
                action.run();
            } else {
                main.post(action);
            }
        }

        /** One expanded nested-reply thread under a root comment. */
        private final class ReplyGroup {
            final CommentItemModel root;
            final int index;
            final LinearLayout container = new LinearLayout(context);
            final TextView toggle;
            final List<CommentItemModel> replies = new ArrayList<>();
            boolean expanded;
            boolean loading;
            boolean failed;
            int generation;
            int nextPage;

            ReplyGroup(CommentItemModel root, int index, List<CommentItemModel> preview) {
                this.root = root;
                this.index = index;
                replies.addAll(preview);
                container.setOrientation(LinearLayout.VERTICAL);
                container.setVisibility(View.GONE);
                toggle = chip(context, replyLabel());
                toggle.setTag(TAG_REPLY_TOGGLE_PREFIX + index);
                toggle.setOnClickListener(v -> toggle());
            }

            String replyLabel() {
                int count = Math.max(root.effectiveReplyCount(), replies.size());
                return context.getString(R.string.comments_sidebar_reply_count, count);
            }

            void toggle() {
                if (expanded) {
                    collapse();
                } else {
                    expand();
                }
            }

            void expand() {
                expanded = true;
                container.setVisibility(View.VISIBLE);
                toggle.setSelected(true);
                if (!expandedGroups.contains(this)) {
                    expandedGroups.add(this);
                }
                renderReplies();
                if (source == null || loading || nextPage > 0 || loadedFromSource) {
                    return;
                }
                loadPage(1);
            }

            void collapse() {
                expanded = false;
                container.setVisibility(View.GONE);
                toggle.setSelected(false);
                expandedGroups.remove(this);
            }

            boolean loadedFromSource;

            void loadPage(int page) {
                loading = true;
                failed = false;
                final int gen = ++generation;
                final int panelGen = Panel.this.generation;
                try {
                    source.loadReplies(root.effectiveRpid(), page, new ReplyCallback() {
                        @Override
                        public void onReplies(VideoCommentsResponse response) {
                            runOnMain(() -> applyReplies(panelGen, gen, page, response));
                        }

                        @Override
                        public void onError() {
                            runOnMain(() -> failReplies(panelGen, gen));
                        }
                    });
                } catch (RuntimeException error) {
                    failReplies(panelGen, gen);
                }
            }

            void applyReplies(int panelGen, int gen, int page, VideoCommentsResponse response) {
                // Both the reply generation and the main panel generation must
                // still be current: a sort reload invalidates every open thread.
                if (panelGen != Panel.this.generation || gen != generation) {
                    return;
                }
                loading = false;
                if (response == null || response.getCode() != 0) {
                    failReplies(panelGen, gen);
                    return;
                }
                List<CommentItemModel> loaded = response.collectPinnedAndReplies();
                if (page <= 1) {
                    replies.clear();
                    replies.addAll(loaded);
                } else {
                    // Later pages append; the endpoint can repeat pinned replies,
                    // so de-duplicate by rpid instead of replacing the list.
                    Set<String> seen = new HashSet<>();
                    for (CommentItemModel existing : replies) {
                        String id = existing == null ? "" : existing.effectiveRpid();
                        if (!id.isEmpty()) {
                            seen.add(id);
                        }
                    }
                    for (CommentItemModel item : loaded) {
                        if (item == null) {
                            continue;
                        }
                        String id = item.effectiveRpid();
                        if (id.isEmpty() || seen.add(id)) {
                            replies.add(item);
                        }
                    }
                }
                failed = false;
                loadedFromSource = true;
                nextPage = nextReplyPage(response);
                toggle.setText(replyLabel());
                renderReplies();
            }

            void failReplies(int panelGen, int gen) {
                if (panelGen != Panel.this.generation || gen != generation) {
                    return;
                }
                loading = false;
                failed = true;
                renderReplies();
            }

            void renderReplies() {
                container.removeAllViews();
                TextView header = label(context, context.getString(
                        R.string.comments_sidebar_replies_of, root.effectiveAuthor()), 13,
                        R.color.subTextColor);
                LinearLayout.LayoutParams headerLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                headerLp.topMargin = dp(context, 8);
                container.addView(header, headerLp);

                for (CommentItemModel reply : replies) {
                    addCommentRow(container, reply, 1, -1);
                }
                if (loading) {
                    container.addView(label(context,
                            context.getString(R.string.comments_sidebar_reply_loading), 13,
                            R.color.subTextColor));
                } else if (failed && replies.isEmpty()) {
                    container.addView(label(context,
                            context.getString(R.string.comments_sidebar_reply_error), 13,
                            R.color.subTextColor));
                } else if (replies.isEmpty()) {
                    container.addView(label(context,
                            context.getString(R.string.comments_sidebar_reply_empty), 13,
                            R.color.subTextColor));
                } else if (nextPage > 0) {
                    TextView loadMore = chip(context,
                            context.getString(R.string.comments_sidebar_reply_load_more));
                    loadMore.setTag(TAG_MORE_REPLIES_PREFIX + index);
                    loadMore.setOnClickListener(v -> loadPage(nextPage));
                    LinearLayout.LayoutParams loadLp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT);
                    loadLp.topMargin = dp(context, 6);
                    container.addView(loadMore, loadLp);
                } else {
                    TextView end = label(context,
                            context.getString(R.string.comments_sidebar_reply_no_more), 13,
                            R.color.subTextColor);
                    LinearLayout.LayoutParams endLp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT);
                    endLp.topMargin = dp(context, 6);
                    container.addView(end, endLp);
                }
            }
        }
    }

    /**
     * Full-screen transparent root that anchors the panel to its own right
     * edge at {@link #PANEL_WIDTH_RATIO} of its width.
     *
     * <p>Measuring the panel from this view instead of the display is what
     * keeps the sidebar at half of one eye on the RayNeo X3 Pro, where
     * {@link Presentation#show} wraps the dialog in a stereo container that
     * measures its child at the logical eye width.</p>
     */
    private static final class SidebarLayout extends ViewGroup {

        SidebarLayout(Context context) {
            super(context);
            setClipChildren(false);
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int width = MeasureSpec.getSize(widthSpec);
            if (MeasureSpec.getMode(widthSpec) == MeasureSpec.UNSPECIFIED || width <= 0) {
                width = getResources().getDisplayMetrics().widthPixels;
            }
            int height = MeasureSpec.getSize(heightSpec);
            if (MeasureSpec.getMode(heightSpec) == MeasureSpec.UNSPECIFIED || height <= 0) {
                height = getResources().getDisplayMetrics().heightPixels;
            }
            int panelWidth = Math.max(1, Math.round(width * PANEL_WIDTH_RATIO));
            int exactHeight = MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY);

            for (int index = 0; index < getChildCount(); index++) {
                View child = getChildAt(index);
                if (child.getVisibility() == GONE) {
                    continue;
                }
                int childWidth = index == 0 ? width : panelWidth;
                child.measure(MeasureSpec.makeMeasureSpec(childWidth, MeasureSpec.EXACTLY),
                        exactHeight);
            }
            setMeasuredDimension(width, resolveSize(height, heightSpec));
        }

        @Override
        protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
            int width = getWidth();
            int height = getHeight();
            for (int index = 0; index < getChildCount(); index++) {
                View child = getChildAt(index);
                if (child.getVisibility() == GONE) {
                    continue;
                }
                if (index == 0) {
                    child.layout(0, 0, width, height);
                } else {
                    child.layout(width - child.getMeasuredWidth(), 0, width, height);
                }
            }
        }
    }

    /** Next reply page, or {@code 0} when the reply endpoint reported the end. */
    static int nextReplyPage(VideoCommentsResponse response) {
        if (response == null) {
            return 0;
        }
        VideoCommentsResponse.Page page = response.getPage();
        if (page == null || page.getSize() <= 0 || page.getNum() <= 0) {
            return 0;
        }
        return page.getNum() * page.getSize() < page.getCount() ? page.getNum() + 1 : 0;
    }

    static String formatTime(long positionMs) {
        long seconds = Math.max(0L, positionMs) / 1000L;
        long hours = seconds / 3600L;
        long minutes = (seconds % 3600L) / 60L;
        long secs = seconds % 60L;
        if (hours > 0L) {
            return String.format(Locale.US, "%d:%02d:%02d", hours, minutes, secs);
        }
        return String.format(Locale.US, "%02d:%02d", minutes, secs);
    }

    private static TextView label(Context context, String text, float sp, int colorRes) {
        TextView tv = new TextView(context);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTextColor(ContextCompat.getColor(context, colorRes));
        return tv;
    }

    private static TextView chip(Context context, String text) {
        TextView tv = new TextView(context);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tv.setTextColor(ContextCompat.getColor(context, R.color.textColor));
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(context, 12), dp(context, 8), dp(context, 12), dp(context, 8));
        tv.setFocusable(true);
        tv.setFocusableInTouchMode(false);
        tv.setClickable(true);
        tv.setBackground(chipBackground(context));
        return tv;
    }

    private static TextView sortChip(Context context, String text) {
        return chip(context, text);
    }

    private static Drawable rowBackground(Context context, boolean root) {
        float radius = dp(context, 8);
        GradientDrawable idle = new GradientDrawable();
        idle.setColor(root ? COLOR_ROW : 0x12FFFFFF);
        idle.setCornerRadius(radius);
        return idle;
    }

    private static Drawable chipBackground(Context context) {
        float radius = dp(context, 8);
        int stroke = dp(context, 2);
        StateListDrawable states = new StateListDrawable();

        GradientDrawable focusedSelected = new GradientDrawable();
        focusedSelected.setColor(COLOR_SELECTED);
        focusedSelected.setCornerRadius(radius);
        focusedSelected.setStroke(stroke, 0xFFFFFFFF);
        states.addState(new int[]{android.R.attr.state_focused, android.R.attr.state_selected},
                focusedSelected);

        GradientDrawable focused = new GradientDrawable();
        focused.setColor(COLOR_FOCUS);
        focused.setCornerRadius(radius);
        focused.setStroke(stroke, 0xFFFFFFFF);
        states.addState(new int[]{android.R.attr.state_focused}, focused);

        GradientDrawable selected = new GradientDrawable();
        selected.setColor(COLOR_SELECTED);
        selected.setCornerRadius(radius);
        states.addState(new int[]{android.R.attr.state_selected}, selected);

        GradientDrawable idle = new GradientDrawable();
        idle.setColor(COLOR_IDLE);
        idle.setCornerRadius(radius);
        states.addState(new int[0], idle);
        return states;
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
