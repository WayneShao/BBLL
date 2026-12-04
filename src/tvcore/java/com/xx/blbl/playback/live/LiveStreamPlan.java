package com.xx.blbl.playback.live;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Immutable live playback decision: the quality list, every CDN line found for
 * the selected quality and the line currently in use.
 *
 * <p>Pure Java (no Android, no Gson) so the plan can be built and tested in
 * {@code :tv-playback} and handed to the Media3 player without coupling.</p>
 */
public final class LiveStreamPlan {

    /** {@code live_status} value for a room that is broadcasting. */
    public static final int LIVE_STATUS_LIVE = 1;

    private final long canonicalRoomId;
    private final int liveStatus;
    private final int currentQn;
    private final List<QualityOption> qualities;
    private final List<LineOption> lines;
    private final int selectedLineIndex;

    public LiveStreamPlan(long canonicalRoomId, int liveStatus, int currentQn,
                          List<QualityOption> qualities, List<LineOption> lines,
                          int selectedLineIndex) {
        this.canonicalRoomId = canonicalRoomId;
        this.liveStatus = liveStatus;
        this.currentQn = currentQn;
        this.qualities = qualities == null
                ? Collections.<QualityOption>emptyList()
                : Collections.unmodifiableList(new ArrayList<QualityOption>(qualities));
        this.lines = lines == null
                ? Collections.<LineOption>emptyList()
                : Collections.unmodifiableList(new ArrayList<LineOption>(lines));
        this.selectedLineIndex = clampIndex(selectedLineIndex, this.lines.size());
    }

    /** Empty plan used for offline rooms, failures and malformed answers. */
    public static LiveStreamPlan empty(long canonicalRoomId, int liveStatus) {
        return new LiveStreamPlan(canonicalRoomId, liveStatus, 0,
                Collections.<QualityOption>emptyList(),
                Collections.<LineOption>emptyList(), 0);
    }

    private static int clampIndex(int index, int size) {
        if (size <= 0) {
            return 0;
        }
        if (index < 0) {
            return 0;
        }
        return index >= size ? size - 1 : index;
    }

    public long getCanonicalRoomId() {
        return canonicalRoomId;
    }

    public int getLiveStatus() {
        return liveStatus;
    }

    public boolean isLive() {
        return liveStatus == LIVE_STATUS_LIVE;
    }

    public int getCurrentQn() {
        return currentQn;
    }

    public List<QualityOption> getQualities() {
        return qualities;
    }

    public List<LineOption> getLines() {
        return lines;
    }

    public int getSelectedLineIndex() {
        return selectedLineIndex;
    }

    /** The selected line, or {@code null} when the plan has no lines. */
    public LineOption getSelectedLine() {
        return lines.isEmpty() ? null : lines.get(selectedLineIndex);
    }

    public boolean hasPlayableLine() {
        return getSelectedLine() != null;
    }

    /** Returns a copy of this plan with another line selected; out-of-range is a no-op. */
    public LiveStreamPlan withLine(int index) {
        if (index < 0 || index >= lines.size() || index == selectedLineIndex) {
            return this;
        }
        return new LiveStreamPlan(canonicalRoomId, liveStatus, currentQn,
                qualities, lines, index);
    }

    /**
     * First line whose URL has not been tried yet, scanning from the selected
     * line and wrapping around. Returns {@code null} when every line was tried
     * (or the plan has no lines).
     */
    public LineOption nextUntriedLine(Set<String> triedUrls) {
        if (lines.isEmpty()) {
            return null;
        }
        for (int offset = 0; offset < lines.size(); offset++) {
            LineOption candidate = lines.get((selectedLineIndex + offset) % lines.size());
            if (triedUrls == null || !triedUrls.contains(candidate.getUrl())) {
                return candidate;
            }
        }
        return null;
    }

    @Override
    public String toString() {
        return "LiveStreamPlan(roomId=" + canonicalRoomId + ", liveStatus=" + liveStatus
                + ", currentQn=" + currentQn + ", qualities=" + qualities
                + ", lines=" + lines + ", selectedLineIndex=" + selectedLineIndex + ")";
    }

    /** One selectable quality, e.g. {@code qn=10000, label="原画"}. */
    public static final class QualityOption {

        private final int qn;
        private final String label;

        public QualityOption(int qn, String label) {
            this.qn = qn;
            this.label = label == null ? "" : label;
        }

        public int getQn() {
            return qn;
        }

        public String getLabel() {
            return label;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof QualityOption)) {
                return false;
            }
            QualityOption that = (QualityOption) other;
            return qn == that.qn && label.equals(that.label);
        }

        @Override
        public int hashCode() {
            return 31 * qn + label.hashCode();
        }

        @Override
        public String toString() {
            return "QualityOption(qn=" + qn + ", label='" + label + "')";
        }
    }

    /** One CDN line: display label, host hint and the complete stream URL. */
    public static final class LineOption {

        private final String label;
        private final String host;
        private final String url;

        public LineOption(String label, String host, String url) {
            this.label = label == null ? "" : label;
            this.host = host == null ? "" : host;
            this.url = url == null ? "" : url;
        }

        public String getLabel() {
            return label;
        }

        public String getHost() {
            return host;
        }

        public String getUrl() {
            return url;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof LineOption)) {
                return false;
            }
            LineOption that = (LineOption) other;
            return label.equals(that.label) && host.equals(that.host) && url.equals(that.url);
        }

        @Override
        public int hashCode() {
            int result = label.hashCode();
            result = 31 * result + host.hashCode();
            result = 31 * result + url.hashCode();
            return result;
        }

        @Override
        public String toString() {
            return "LineOption(label='" + label + "', host='" + host + "', url='" + url + "')";
        }
    }
}
