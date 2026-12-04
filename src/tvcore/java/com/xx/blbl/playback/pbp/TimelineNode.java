package com.xx.blbl.playback.pbp;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Unified chapter / AI outline node positioned along a video's timeline.
 *
 * <p>Official chapters ({@code view_points}) describe ranges {@code [from, to)}
 * whereas AI outline entries describe timestamps. Treating every node as the
 * start of a segment that runs until the next node gives both sources one
 * consistent model:
 * <ul>
 *     <li>on the progress bar, scrubbing anywhere between two nodes belongs to
 *     the segment started by the node on the left ({@link #activeNodeAt});</li>
 *     <li>on the focusable high-energy rail, D-pad left/right steps cleanly
 *     from node to node and OK seeks directly to {@link #getTimestampMs()}.</li>
 * </ul>
 * Kept free of Android and {@code tv-api} dependencies so it compiles and tests
 * inside {@code :tv-playback}.</p>
 */
public final class TimelineNode {

    /**
     * When an AI outline node lands within this distance of an official
     * chapter, both are folded into one {@link Source#COMBINED} marker so dots
     * do not pile on top of each other.
     */
    public static final long MERGE_THRESHOLD_MS = 3000L;

    public enum Source {
        CHAPTER,
        AI,
        COMBINED
    }

    private final long timestampMs;
    private final long endMs;
    private final Source source;
    private final String title;
    private final String summary;

    public TimelineNode(long timestampMs, long endMs, Source source,
            String title, String summary) {
        this.timestampMs = Math.max(0L, timestampMs);
        this.endMs = endMs > this.timestampMs ? endMs : 0L;
        this.source = source == null ? Source.CHAPTER : source;
        this.title = title == null ? "" : title.trim();
        this.summary = summary == null ? "" : summary.trim();
    }

    public static TimelineNode chapter(long fromMs, long toMs, String title) {
        return new TimelineNode(fromMs, toMs, Source.CHAPTER, title, "");
    }

    public static TimelineNode ai(long timestampMs, String title, String summary) {
        return new TimelineNode(timestampMs, 0L, Source.AI, title, summary);
    }

    public long getTimestampMs() {
        return this.timestampMs;
    }

    public long getEndMs() {
        return this.endMs;
    }

    public Source getSource() {
        return this.source;
    }

    public String getTitle() {
        return this.title;
    }

    public String getSummary() {
        return this.summary;
    }

    public boolean isAi() {
        return this.source == Source.AI;
    }

    public boolean isCombined() {
        return this.source == Source.COMBINED;
    }

    /** Primary headline shown on the card or fixed chapter pill. */
    public String displayTitle() {
        return !this.title.isEmpty() ? this.title : this.summary;
    }

    /** Secondary description line; empty when identical to the headline. */
    public String displaySummary() {
        if (this.summary.isEmpty() || this.summary.equals(this.title)) {
            return "";
        }
        return this.summary;
    }

    /**
     * Merges official chapters and AI outline nodes into one sorted,
     * de-duplicated timeline list.
     *
     * <p>Official chapters keep priority: an AI node within
     * {@link #MERGE_THRESHOLD_MS} of an unmerged chapter enriches that chapter
     * with its AI summary rather than adding a duplicate dot.</p>
     */
    public static List<TimelineNode> merge(List<PbpCurve.Chapter> chapters,
            List<TimelineNode> aiNodes, long durationMs) {
        List<TimelineNode> official = new ArrayList<>();
        if (chapters != null) {
            for (PbpCurve.Chapter chapter : chapters) {
                if (chapter == null) {
                    continue;
                }
                long fromMs = chapter.getFromMs();
                String title = chapter.getTitle() == null ? "" : chapter.getTitle().trim();
                if (fromMs < 0L || title.isEmpty()) {
                    continue;
                }
                if (durationMs > 0L && fromMs >= durationMs) {
                    continue;
                }
                official.add(chapter(fromMs, chapter.getToMs(), title));
            }
        }
        sortByTime(official);

        List<TimelineNode> cleanAi = new ArrayList<>();
        if (aiNodes != null) {
            for (TimelineNode node : aiNodes) {
                if (node == null) {
                    continue;
                }
                long ts = node.getTimestampMs();
                if (ts < 0L || node.displayTitle().isEmpty()) {
                    continue;
                }
                if (durationMs > 0L && ts >= durationMs) {
                    continue;
                }
                cleanAi.add(node);
            }
        }
        sortByTime(cleanAi);

        // Fold close AI points into their matching official chapter.
        TimelineNode[] officialMerged = official.toArray(new TimelineNode[0]);
        boolean[] chapterConsumedAi = new boolean[officialMerged.length];
        List<TimelineNode> leftoverAi = new ArrayList<>();

        for (TimelineNode ai : cleanAi) {
            int bestIndex = -1;
            long bestDiff = Long.MAX_VALUE;
            for (int i = 0; i < officialMerged.length; i++) {
                if (chapterConsumedAi[i]) {
                    continue;
                }
                long diff = Math.abs(ai.getTimestampMs() - officialMerged[i].getTimestampMs());
                if (diff <= MERGE_THRESHOLD_MS && diff < bestDiff) {
                    bestDiff = diff;
                    bestIndex = i;
                }
            }
            if (bestIndex >= 0) {
                TimelineNode base = officialMerged[bestIndex];
                String aiDetail = !ai.getSummary().isEmpty() ? ai.getSummary() : ai.getTitle();
                String combinedSummary = aiDetail.equals(base.getTitle()) ? "" : aiDetail;
                officialMerged[bestIndex] = new TimelineNode(
                        base.getTimestampMs(),
                        base.getEndMs(),
                        Source.COMBINED,
                        base.getTitle(),
                        combinedSummary);
                chapterConsumedAi[bestIndex] = true;
            } else {
                leftoverAi.add(ai);
            }
        }

        List<TimelineNode> combined = new ArrayList<>(officialMerged.length + leftoverAi.size());
        Collections.addAll(combined, officialMerged);
        combined.addAll(leftoverAi);
        sortByTime(combined);

        // Deduplicate exact same timestamps, preferring official/combined over raw AI.
        List<TimelineNode> result = new ArrayList<>(combined.size());
        for (TimelineNode node : combined) {
            if (!result.isEmpty()) {
                TimelineNode prev = result.get(result.size() - 1);
                if (prev.getTimestampMs() == node.getTimestampMs()) {
                    if (prev.getSource() == Source.AI && node.getSource() != Source.AI) {
                        result.set(result.size() - 1, node);
                    }
                    continue;
                }
            }
            result.add(node);
        }
        return Collections.unmodifiableList(result);
    }

    /**
     * Returns the segment active at {@code positionMs}: the latest node whose
     * start timestamp is {@code <= positionMs}, or {@code null} if playback is
     * before the first node or the list is empty.
     */
    public static TimelineNode activeNodeAt(List<TimelineNode> nodes, long positionMs) {
        if (nodes == null || nodes.isEmpty() || positionMs < 0L) {
            return null;
        }
        TimelineNode active = null;
        for (TimelineNode node : nodes) {
            if (node == null) {
                continue;
            }
            if (node.getTimestampMs() <= positionMs) {
                active = node;
            } else {
                break;
            }
        }
        return active;
    }

    /**
     * Initial cursor index when the user moves focus onto the chapter rail:
     * snaps to the active segment's starting node, or {@code 0} when the
     * current position precedes the first node.
     */
    public static int nearestIndex(List<TimelineNode> nodes, long positionMs) {
        if (nodes == null || nodes.isEmpty()) {
            return -1;
        }
        int best = 0;
        for (int i = 0; i < nodes.size(); i++) {
            TimelineNode node = nodes.get(i);
            if (node != null && node.getTimestampMs() <= Math.max(0L, positionMs)) {
                best = i;
            } else {
                break;
            }
        }
        return best;
    }

    /** Formats a millisecond timestamp as {@code mm:ss}, or {@code h:mm:ss}. */
    public static String formatTimestamp(long ms) {
        long totalSeconds = Math.max(0L, ms / 1000L);
        long hours = totalSeconds / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        long seconds = totalSeconds % 60L;
        if (hours > 0L) {
            return String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds);
        }
        return String.format(Locale.US, "%02d:%02d", minutes, seconds);
    }

    private static void sortByTime(List<TimelineNode> list) {
        Collections.sort(list, new Comparator<TimelineNode>() {
            @Override
            public int compare(TimelineNode a, TimelineNode b) {
                int cmp = Long.compare(a.getTimestampMs(), b.getTimestampMs());
                if (cmp != 0) {
                    return cmp;
                }
                return Integer.compare(sourcePriority(a.getSource()), sourcePriority(b.getSource()));
            }
        });
    }

    private static int sourcePriority(Source source) {
        if (source == Source.COMBINED) {
            return 0;
        }
        if (source == Source.CHAPTER) {
            return 1;
        }
        return 2;
    }

    @Override
    public String toString() {
        return "TimelineNode(" + this.source + "@" + this.timestampMs
                + ", title=" + this.title + ')';
    }
}
