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

    /**
     * First flat index of the season entry that describes {@code playing}, or
     * {@code -1}.
     *
     * <p>A collection entry stands for a whole video, so the playing video is
     * matched by {@code aid}/{@code bvid} first. After a part switch the playing
     * {@code cid} is that of a page, not the entry's first page; the identity of
     * the video does not change, which is why the CID is only the last resort.
     * The fallback keeps a model that carries nothing but a CID usable.</p>
     */
    public static int indexOfVideo(List<UgcEpisodeModel> episodes, VideoModel playing) {
        if (episodes == null || playing == null) {
            return -1;
        }
        int size = episodes.size();
        for (int index = 0; index < size; index++) {
            if (isSameVideo(playing, episodes.get(index))) {
                return index;
            }
        }
        return -1;
    }

    /**
     * Whether the season entry describes the playing video.
     *
     * <p>{@code aid} first, then {@code bvid}; a CID is the last resort because
     * a part switch leaves the playing CID on a page while the entry keeps its
     * first page. The entry's identity does not change with the page.</p>
     */
    public static boolean isSameVideo(VideoModel playing, UgcEpisodeModel episode) {
        if (playing == null || episode == null) {
            return false;
        }
        long aid = playing.getAid();
        if (aid > 0 && episode.getAid() == aid) {
            return true;
        }
        String bvid = playing.getBvid();
        if (bvid != null && !bvid.isEmpty() && bvid.equals(episode.getBvid())) {
            return true;
        }
        long cid = playing.getCid();
        return cid != 0L && episode.getCid() == cid;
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
     * Next item, advancing parts before the collection.
     *
     * <p>The single decision shared by the next-episode action and the
     * end-of-video preview, so both always agree:</p>
     * <ol>
     *   <li>a CID that is one of the multipart pages advances within the pages
     *       (P1 → P2 → … → Pn), even when that CID is also the first page of a
     *       season entry;</li>
     *   <li>at the last page the playing video is located in the season by
     *       {@code aid}/{@code bvid} (falling back to the CID) and the next
     *       entry continues the advance. The next entry starts at its own first
     *       page, which is the CID the season carries;</li>
     *   <li>a CID that is a season episode but not a page advances within the
     *       season;</li>
     *   <li>an unknown CID keeps the shipped season-index advance.</li>
     * </ol>
     *
     * <p>{@link Next#PAGE_END} means the multipart list is exhausted and the
     * caller must not use the season index as a second cursor; it is also the
     * answer when the last page is the collection's last video, so a list that
     * ends here stops instead of wrapping. {@link Next#NONE} is the collection
     * end of a video that is not a page.</p>
     */
    public static Next next(List<UgcEpisodeModel> episodes, List<VideoPvModel> pages,
            VideoModel playing, int fallback) {
        long cid = playing == null ? 0L : playing.getCid();
        int pageIndex = indexOfPageCid(pages, cid);
        if (pageIndex >= 0) {
            if (pageIndex + 1 < pages.size()) {
                return new Next(Next.PAGE, pageIndex + 1);
            }
            // Last part: the collection may hold the next video. Identity is
            // the video's aid/bvid, not the page CID the model now carries.
            int collectionIndex = indexOfVideo(episodes, playing);
            if (collectionIndex >= 0 && collectionIndex + 1 < episodes.size()) {
                return new Next(Next.EPISODE, collectionIndex + 1);
            }
            return new Next(Next.PAGE_END, -1);
        }
        if (cid != 0L) {
            int episodeIndex = indexOfCid(episodes, cid);
            if (episodeIndex >= 0) {
                if (episodeIndex + 1 < episodes.size()) {
                    return new Next(Next.EPISODE, episodeIndex + 1);
                }
                return new Next(Next.NONE, -1);
            }
        }
        if (episodes != null && fallback >= 0 && fallback + 1 < episodes.size()) {
            return new Next(Next.EPISODE, fallback + 1);
        }
        return new Next(Next.NONE, -1);
    }
}
