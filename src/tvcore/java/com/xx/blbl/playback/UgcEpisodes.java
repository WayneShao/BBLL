package com.xx.blbl.playback;

import com.xx.blbl.model.series.UgcEpisodeModel;
import com.xx.blbl.model.series.UgcSectionModel;
import com.xx.blbl.model.series.UgcSeriesModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.model.video.VideoPvModel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Flat, read-only view over a UGC season's sections.
 *
 * <p>A season owns several sections ("正片", "花絮", ...) and each section owns
 * episodes. The player and the detail rail present one continuous collection,
 * so every section that actually has episodes contributes to the flat list, in
 * season order. Empty or null sections are skipped; no section is invented and
 * the season models are never mutated.</p>
 */
public final class UgcEpisodes {

    private UgcEpisodes() {
    }

    /** All episodes of a season, or an empty list when it has none. */
    public static List<UgcEpisodeModel> flatten(UgcSeriesModel series) {
        return series == null ? Collections.<UgcEpisodeModel>emptyList()
                : flatten(series.getSections());
    }

    /** All episodes of the given sections, skipping empty sections and null rows. */
    public static List<UgcEpisodeModel> flatten(List<UgcSectionModel> sections) {
        if (sections == null || sections.isEmpty()) {
            return Collections.emptyList();
        }
        ArrayList<UgcEpisodeModel> episodes = new ArrayList<>();
        for (UgcSectionModel section : sections) {
            if (section == null) {
                continue;
            }
            List<UgcEpisodeModel> group = section.getEpisodes();
            if (group == null || group.isEmpty()) {
                continue;
            }
            for (UgcEpisodeModel episode : group) {
                if (episode != null) {
                    episodes.add(episode);
                }
            }
        }
        return episodes;
    }

    /** First flat index of {@code cid}, or {@code -1} when it is absent. */
    public static int indexOfCid(List<UgcEpisodeModel> episodes, long cid) {
        if (episodes == null || cid == 0) {
            return -1;
        }
        int size = episodes.size();
        for (int index = 0; index < size; index++) {
            UgcEpisodeModel episode = episodes.get(index);
            if (episode != null && episode.getCid() == cid) {
                return index;
            }
        }
        return -1;
    }

    /**
     * Flat index of the playing episode.
     *
     * <p>The playing CID wins over the caller's index, so a resumed episode is
     * found in any section. When the CID is unknown the caller's index is used
     * as long as it is in range; otherwise {@code -1} means "not in the
     * collection".</p>
     */
    public static int currentIndex(List<UgcEpisodeModel> episodes, int fallback,
            VideoModel playing) {
        if (episodes == null || episodes.isEmpty()) {
            return -1;
        }
        long cid = playing == null ? 0L : playing.getCid();
        if (cid != 0L) {
            int byCid = indexOfCid(episodes, cid);
            if (byCid >= 0) {
                return byCid;
            }
        }
        return fallback >= 0 && fallback < episodes.size() ? fallback : -1;
    }

    /**
     * Index of the section that owns the flat episode index, or {@code -1}.
     * Empty sections never own an index.
     */
    public static int sectionIndexAt(List<UgcSectionModel> sections, int flatIndex) {
        if (sections == null || flatIndex < 0) {
            return -1;
        }
        int cursor = 0;
        int size = sections.size();
        for (int sectionIndex = 0; sectionIndex < size; sectionIndex++) {
            UgcSectionModel section = sections.get(sectionIndex);
            if (section == null) {
                continue;
            }
            List<UgcEpisodeModel> group = section.getEpisodes();
            if (group == null || group.isEmpty()) {
                continue;
            }
            int count = 0;
            for (UgcEpisodeModel episode : group) {
                if (episode != null) {
                    count++;
                }
            }
            if (flatIndex < cursor + count) {
                return sectionIndex;
            }
            cursor += count;
        }
        return -1;
    }

    /** The playing CID is in neither collection, or unknown. */
    public static final int OWNER_UNKNOWN = 0;
    /** The playing CID is one of the season's episodes. */
    public static final int OWNER_EPISODES = 1;
    /** The playing CID is one of the video's multipart pages. */
    public static final int OWNER_PAGES = 2;

    /**
     * Which collection the playing CID belongs to.
     *
     * <p>A season episode wins when the CID is in both collections; a CID that
     * only exists among the pages belongs to the pages. An unknown CID has no
     * owner, so callers keep their shipped index-based behaviour.</p>
     */
    public static int owner(List<UgcEpisodeModel> episodes, List<VideoPvModel> pages,
            VideoModel playing) {
        long cid = playing == null ? 0L : playing.getCid();
        if (cid == 0L) {
            return OWNER_UNKNOWN;
        }
        if (indexOfCid(episodes, cid) >= 0) {
            return OWNER_EPISODES;
        }
        if (indexOfPageCid(pages, cid) >= 0) {
            return OWNER_PAGES;
        }
        return OWNER_UNKNOWN;
    }

    /** First index of {@code cid} among the multipart pages, or {@code -1}. */
    public static int indexOfPageCid(List<VideoPvModel> pages, long cid) {
        if (pages == null || cid == 0L) {
            return -1;
        }
        int size = pages.size();
        for (int index = 0; index < size; index++) {
            VideoPvModel page = pages.get(index);
            if (page != null && page.getCid() == cid) {
                return index;
            }
        }
        return -1;
    }

    /**
     * Cursor to use when a navigation path falls back to the multipart pages.
     *
     * <p>The page that holds the playing CID wins. Only when the CID is not a
     * page does the caller's index apply, as long as it is a page index. This
     * keeps a season index from being used as a page index after the season was
     * exhausted.</p>
     */
    public static int pageCursor(List<VideoPvModel> pages, VideoModel playing, int fallback) {
        if (pages == null || pages.isEmpty()) {
            return -1;
        }
        int byCid = indexOfPageCid(pages, playing == null ? 0L : playing.getCid());
        if (byCid >= 0) {
            return byCid;
        }
        return fallback >= 0 && fallback < pages.size() ? fallback : -1;
    }

    /** Collection and index of the next item, already resolved by CID. */
    public static final class Next {
        /** No next item; the caller keeps its shipped fallback. */
        public static final int NONE = 0;
        /** {@link #index} points into the flattened season. */
        public static final int EPISODE = 1;
        /** {@link #index} points into the multipart pages. */
        public static final int PAGE = 2;
        /** The last page; the season index must not be used as a cursor. */
        public static final int PAGE_END = 3;

        public final int kind;
        public final int index;

        Next(int kind, int index) {
            this.kind = kind;
            this.index = index;
        }
    }

    /**
     * Next item of the collection that owns the playing CID.
     *
     * <p>This is the single decision shared by the next-episode action and the
     * end-of-video preview, so both always agree. A CID that is one of the
     * multipart pages advances within the pages even when the caller's index
     * still points into the season; a CID in both collections keeps the season
     * first, and only when that season has no next episode does its page
     * position continue the advance; an unknown CID keeps the shipped
     * season-index advance. At the last page {@link Next#PAGE_END} tells the
     * caller to skip the season-index fallback instead of jumping through the
     * other collection.</p>
     */
    public static Next next(List<UgcEpisodeModel> episodes, List<VideoPvModel> pages,
            VideoModel playing, int fallback) {
        int owner = owner(episodes, pages, playing);
        if (owner == OWNER_PAGES) {
            int pageIndex = indexOfPageCid(pages, playing.getCid());
            int next = pageIndex + 1;
            if (pageIndex >= 0 && next < pages.size()) {
                return new Next(Next.PAGE, next);
            }
            return new Next(Next.PAGE_END, -1);
        }
        if (owner == OWNER_EPISODES) {
            int next = indexOfCid(episodes, playing.getCid()) + 1;
            if (next < episodes.size()) {
                return new Next(Next.EPISODE, next);
            }
            // The season has no next episode. When this same CID is also a
            // multipart page, the page cursor must be found by the CID; the
            // caller's index may still be the season index and would point at
            // a different page (or past the end of the page list).
            if (pages != null) {
                int pageIndex = indexOfPageCid(pages, playing.getCid());
                if (pageIndex >= 0) {
                    if (pageIndex + 1 < pages.size()) {
                        return new Next(Next.PAGE, pageIndex + 1);
                    }
                    return new Next(Next.PAGE_END, -1);
                }
            }
            return new Next(Next.NONE, -1);
        }
        if (episodes != null && fallback >= 0 && fallback + 1 < episodes.size()) {
            return new Next(Next.EPISODE, fallback + 1);
        }
        return new Next(Next.NONE, -1);
    }
}
