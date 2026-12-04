package com.xx.blbl.network.response;

import com.google.gson.annotations.SerializedName;
import com.xx.blbl.model.user.OwnerModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.model.video.VideoStatModel;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The {@code data} object of {@code /x/polymer/web-dynamic/v1/feed/all}.
 *
 * <p>The endpoint paginates with a string {@code offset} and returns dynamic
 * cards, so its items cannot reuse {@link AllDynamicResponse}.  Use
 * {@link #toVideoModels(DynamicFeedAllResponse)} to keep only playable AV and
 * PGC cards.</p>
 */
public final class DynamicFeedAllResponse implements Serializable {

    private static final long serialVersionUID = 1L;

    private static final String MAJOR_ARCHIVE = "MAJOR_TYPE_ARCHIVE";
    private static final String MAJOR_PGC = "MAJOR_TYPE_PGC";

    @SerializedName("has_more")
    private boolean has_more;

    @SerializedName("offset")
    private String offset = "";

    @SerializedName("items")
    private List<DynamicFeedItemModel> items;

    public boolean getHas_more() {
        return has_more;
    }

    public String getOffset() {
        return offset;
    }

    public List<DynamicFeedItemModel> getItems() {
        return items;
    }

    /**
     * Extracts playable archive and PGC cards, preserving their order.
     * Unsupported cards, cards without a major payload and incomplete cards
     * are skipped rather than surfaced as blank rows.
     */
    public static List<VideoModel> toVideoModels(DynamicFeedAllResponse response) {
        if (response == null || response.items == null || response.items.isEmpty()) {
            return Collections.emptyList();
        }
        List<VideoModel> videos = new ArrayList<>();
        for (DynamicFeedItemModel item : response.items) {
            VideoModel video = toVideoModel(item);
            if (video != null) {
                videos.add(video);
            }
        }
        return videos;
    }

    private static VideoModel toVideoModel(DynamicFeedItemModel item) {
        if (item == null || item.getModules() == null) {
            return null;
        }
        DynamicFeedItemModel.ModuleDynamic dynamic = item.getModules().getModule_dynamic();
        if (dynamic == null || dynamic.getMajor() == null) {
            return null;
        }
        DynamicFeedItemModel.Major major = dynamic.getMajor();
        String majorType = safe(major.getType());
        if (major.getArchive() != null
                && (majorType.isEmpty() || MAJOR_ARCHIVE.equals(majorType))) {
            return fromArchive(major.getArchive(), item.getModules().getModule_author());
        }
        if (major.getPgc() != null
                && (majorType.isEmpty() || MAJOR_PGC.equals(majorType))) {
            return fromPgc(major.getPgc(), item.getModules().getModule_author());
        }
        return null;
    }

    private static VideoModel fromArchive(DynamicFeedItemModel.Archive archive,
            DynamicFeedItemModel.ModuleAuthor author) {
        long aid = parseLong(archive.getAid());
        String bvid = safe(archive.getBvid());
        String title = safe(archive.getTitle());
        if (title.isEmpty() || (aid <= 0 && bvid.isEmpty())) {
            return null;
        }
        VideoModel video = new VideoModel();
        video.setAid(aid);
        video.setBvid(bvid);
        video.setTitle(title);
        String cover = safe(archive.getCover());
        video.setCover(cover);
        video.setPic(cover);
        video.setDesc(safe(archive.getDesc()));
        video.setDuration(parseDuration(archive.getDuration_text()));
        attachAuthor(video, author);
        if (archive.getStat() != null) {
            long play = parseLong(archive.getStat().getPlay());
            long danmaku = parseLong(archive.getStat().getDanmaku());
            if (play > 0 || danmaku > 0) {
                VideoStatModel stat = new VideoStatModel();
                stat.setView(play);
                stat.setDanmaku(danmaku);
                video.setStat(stat);
            }
        }
        return video;
    }

    private static VideoModel fromPgc(DynamicFeedItemModel.Pgc pgc,
            DynamicFeedItemModel.ModuleAuthor author) {
        String title = safe(pgc.getTitle());
        if (title.isEmpty() || pgc.getEpid() <= 0) {
            return null;
        }
        VideoModel video = new VideoModel();
        video.setEpid(pgc.getEpid());
        video.setSid(pgc.getSeason_id());
        video.setTitle(title);
        String cover = safe(pgc.getCover());
        video.setCover(cover);
        video.setPic(cover);
        video.setDuration(pgc.getDuration() > 0
                ? pgc.getDuration() : parseDuration(pgc.getDuration_text()));
        attachAuthor(video, author);
        return video;
    }

    private static void attachAuthor(VideoModel video, DynamicFeedItemModel.ModuleAuthor author) {
        if (author == null) {
            return;
        }
        String name = safe(author.getName());
        String face = safe(author.getFace());
        if (author.getMid() > 0 || !name.isEmpty() || !face.isEmpty()) {
            OwnerModel owner = new OwnerModel();
            owner.setMid(author.getMid() > 0 ? String.valueOf(author.getMid()) : "");
            owner.setName(name);
            owner.setFace(face);
            video.setOwner(owner);
        }
        if (author.getPub_ts() > 0) {
            video.setPubdate(author.getPub_ts());
        }
    }

    private static String safe(String value) {
        return value != null ? value : "";
    }

    private static long parseLong(String value) {
        if (value == null) {
            return 0L;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException ignored) {
            return 0L;
        }
    }

    /** {@code "12:34"} and {@code "1:02:03"} become seconds. */
    static long parseDuration(String value) {
        if (value == null) {
            return 0L;
        }
        String text = value.trim();
        if (text.isEmpty()) {
            return 0L;
        }
        long total = 0L;
        for (String part : text.split(":")) {
            long number = parseLong(part);
            if (number < 0) {
                return 0L;
            }
            total = total * 60L + number;
        }
        return total;
    }
}
