package com.xx.blbl.playback.skip;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Pure per-source skip-segment evaluator.
 *
 * <p>Tracks handled segment IDs so that once a segment has been auto-skipped,
 * manually skipped, or dismissed, seeking back into it never re-triggers a
 * repeat skip or prompt for the same source.</p>
 */
public final class SkipSegmentTracker {

    public static final int MODE_OFF = 0;
    public static final int MODE_PROMPT = 1;
    public static final int MODE_AUTO = 2;

    public enum DecisionType {
        NONE,
        AUTO_SKIP,
        SHOW_PROMPT,
        HIDE_PROMPT
    }

    public static final class Decision {
        public final DecisionType type;
        public final SkipSegment segment;

        public Decision(DecisionType type, SkipSegment segment) {
            this.type = type;
            this.segment = segment;
        }

        public static final Decision NONE = new Decision(DecisionType.NONE, null);
        public static final Decision HIDE_PROMPT = new Decision(DecisionType.HIDE_PROMPT, null);
    }

    private String sourceKey = "";
    private final List<SkipSegment> segments = new ArrayList<>();
    private final Set<String> handledIds = new HashSet<>();
    private String activePromptId = null;

    /**
     * Switches or refreshes segments for {@code nextSourceKey}. Preserves
     * handled segment IDs when {@code nextSourceKey} matches the current source
     * (e.g. same-episode quality/codec reload).
     */
    public void bindSource(String nextSourceKey, List<SkipSegment> nextSegments) {
        String key = nextSourceKey != null ? nextSourceKey : "";
        if (!key.equals(this.sourceKey)) {
            this.sourceKey = key;
            this.handledIds.clear();
            this.activePromptId = null;
        }
        this.segments.clear();
        if (nextSegments != null) {
            this.segments.addAll(nextSegments);
        }
    }

    /** Appends/replaces async segments (e.g. SponsorBlock) only if sourceKey still matches. */
    public boolean attachSegmentsIfCurrent(String expectedSourceKey, List<SkipSegment> extraSegments) {
        String key = expectedSourceKey != null ? expectedSourceKey : "";
        if (!key.equals(this.sourceKey)) {
            return false;
        }
        if (extraSegments != null && !extraSegments.isEmpty()) {
            Set<String> existing = new HashSet<>();
            for (SkipSegment s : this.segments) {
                existing.add(s.id);
            }
            for (SkipSegment s : extraSegments) {
                if (s != null && existing.add(s.id)) {
                    this.segments.add(s);
                }
            }
        }
        return true;
    }

    public void clear() {
        this.sourceKey = "";
        this.segments.clear();
        this.handledIds.clear();
        this.activePromptId = null;
    }

    /**
     * Replaces the community (SponsorBlock) segments for {@code expectedSourceKey}
     * while preserving official bangumi OP/ED segments bound from the play info.
     * An empty list therefore clears community segments only.
     */
    public boolean replaceSponsorSegments(String expectedSourceKey, List<SkipSegment> nextSegments) {
        String key = expectedSourceKey != null ? expectedSourceKey : "";
        if (!key.equals(this.sourceKey)) {
            return false;
        }
        List<SkipSegment> official = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (SkipSegment segment : this.segments) {
            if (segment != null && segment.kind != null && segment.kind.isOfficialOpEd()) {
                official.add(segment);
                seen.add(segment.id);
            }
        }
        this.segments.clear();
        this.segments.addAll(official);
        if (nextSegments != null) {
            for (SkipSegment segment : nextSegments) {
                if (segment == null || seen.contains(segment.id)) {
                    continue;
                }
                if (segment.kind != null && segment.kind.isOfficialOpEd()) {
                    continue;
                }
                seen.add(segment.id);
                this.segments.add(segment);
            }
        }
        if (this.activePromptId != null && !seen.contains(this.activePromptId)) {
            this.activePromptId = null;
        }
        return true;
    }

    /** Immutable snapshot of the currently bound segments, in display order. */
    public List<SkipSegment> segmentsSnapshot() {
        return Collections.unmodifiableList(new ArrayList<>(this.segments));
    }

    public String getSourceKey() {
        return this.sourceKey;
    }

    public List<SkipSegment> getSegments() {
        return Collections.unmodifiableList(this.segments);
    }

    public void markHandled(String segmentId) {
        if (segmentId != null) {
            this.handledIds.add(segmentId);
            if (segmentId.equals(this.activePromptId)) {
                this.activePromptId = null;
            }
        }
    }

    public boolean isHandled(String segmentId) {
        return segmentId != null && this.handledIds.contains(segmentId);
    }

    /**
     * Returns the earliest unhandled auto-skip segment starting strictly after
     * {@code positionMs}, or {@code null} if none exists.
     */
    public SkipSegment findNextAutoSkip(
            long positionMs, long durationMs, int opEdMode, int sponsorBlockMode) {
        if (positionMs < 0L || this.segments.isEmpty()) {
            return null;
        }
        SkipSegment earliest = null;
        for (SkipSegment seg : this.segments) {
            if (seg == null || seg.kind == null || this.handledIds.contains(seg.id)) {
                continue;
            }
            int mode = seg.kind.isOfficialOpEd() ? opEdMode : sponsorBlockMode;
            if (mode != MODE_AUTO) {
                continue;
            }
            long effectiveEnd = (durationMs > 0L && seg.endMs > durationMs) ? durationMs : seg.endMs;
            if (effectiveEnd <= seg.startMs + 300L) {
                continue;
            }
            if (seg.startMs > positionMs) {
                if (earliest == null || seg.startMs < earliest.startMs) {
                    earliest = seg;
                }
            }
        }
        return earliest;
    }

    /**
     * Returns the earliest unhandled auto-skip segment starting within
     * {@code (positionMs, positionMs + leadWindowMs]}, used to trigger Plan B
     * destination prefetching before playback reaches the segment boundary.
     */
    public SkipSegment findUpcomingAutoSkipWithin(
            long positionMs, long durationMs, int opEdMode, int sponsorBlockMode, long leadWindowMs) {
        if (leadWindowMs <= 0L) {
            return null;
        }
        SkipSegment next = findNextAutoSkip(positionMs, durationMs, opEdMode, sponsorBlockMode);
        if (next == null) {
            return null;
        }
        return (next.startMs - positionMs) <= leadWindowMs ? next : null;
    }

    public Decision evaluate(long positionMs, long durationMs, int opEdMode, int sponsorBlockMode) {
        if (positionMs < 0L || this.segments.isEmpty()) {
            if (this.activePromptId != null) {
                this.activePromptId = null;
                return Decision.HIDE_PROMPT;
            }
            return Decision.NONE;
        }
        SkipSegment match = null;
        int matchMode = MODE_OFF;
        for (SkipSegment seg : this.segments) {
            int mode = seg.kind.isOfficialOpEd() ? opEdMode : sponsorBlockMode;
            if (mode == MODE_OFF || this.handledIds.contains(seg.id)) {
                continue;
            }
            // Clamp check against known duration when available.
            long effectiveEnd = (durationMs > 0L && seg.endMs > durationMs) ? durationMs : seg.endMs;
            if (effectiveEnd <= seg.startMs) {
                continue;
            }
            if (positionMs >= seg.startMs && positionMs < effectiveEnd - 300L) {
                match = seg;
                matchMode = mode;
                break;
            }
        }
        if (match == null) {
            if (this.activePromptId != null) {
                this.activePromptId = null;
                return Decision.HIDE_PROMPT;
            }
            return Decision.NONE;
        }
        if (matchMode == MODE_AUTO) {
            this.handledIds.add(match.id);
            this.activePromptId = null;
            return new Decision(DecisionType.AUTO_SKIP, match);
        }
        if (matchMode == MODE_PROMPT) {
            if (!match.id.equals(this.activePromptId)) {
                this.activePromptId = match.id;
                return new Decision(DecisionType.SHOW_PROMPT, match);
            }
            return Decision.NONE;
        }
        return Decision.NONE;
    }
}
