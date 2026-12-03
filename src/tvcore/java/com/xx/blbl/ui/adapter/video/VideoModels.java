package com.xx.blbl.ui.adapter.video;

import com.xx.blbl.model.search.SearchItemModel;
import com.xx.blbl.model.user.OwnerModel;
import com.xx.blbl.model.video.HistoryModel;
import com.xx.blbl.model.video.HistoryVideoModel;
import com.xx.blbl.model.video.VideoModel;
import java.util.ArrayList;
import android.text.Html;

/**
 * Model conversions used by the video adapters.
 *
 * <p>Direct port of the shipped {@code C5.h}. The shipped class was a JADX
 * rename of the same three conversions; they are kept next to the adapter that
 * uses them instead of depending on an unstaged {@code C5} class.</p>
 */
public final class VideoModels {

    private VideoModels() {
    }

    /** Shipped {@code C5.h.a(HistoryVideoModel)}. */
    public static VideoModel fromHistory(HistoryVideoModel historyVideoModel) {
        return copyHistory(historyVideoModel);
    }

    /** Shipped {@code C5.h.b(ArrayList)}. */
    public static ArrayList<VideoModel> fromHistoryList(ArrayList<HistoryVideoModel> list) {
        ArrayList<VideoModel> converted = new ArrayList<>();
        for (HistoryVideoModel historyVideoModel : list) {
            converted.add(copyHistory(historyVideoModel));
        }
        return converted;
    }

    /** Shipped {@code C5.h.c(SearchItemModel)}. */
    public static VideoModel fromSearch(SearchItemModel searchItemModel) {
        applyLiveRedirect(searchItemModel);
        VideoModel videoModel = new VideoModel();
        videoModel.setBvid(searchItemModel.getBvid());
        videoModel.setAid(searchItemModel.getAid());
        videoModel.setPic("https:" + searchItemModel.getPic());
        videoModel.setRedirect_url(searchItemModel.getArcurl());
        videoModel.setTitle(Html.fromHtml(searchItemModel.getTitle()).toString());
        videoModel.setOwner(new OwnerModel());
        OwnerModel owner = videoModel.getOwner();
        if (owner != null) {
            owner.setMid(searchItemModel.getMid());
        }
        OwnerModel owner2 = videoModel.getOwner();
        if (owner2 != null) {
            owner2.setFace(searchItemModel.getUpic());
        }
        OwnerModel owner3 = videoModel.getOwner();
        if (owner3 != null) {
            owner3.setName(searchItemModel.getAuthor());
        }
        return videoModel;
    }

    /** Shipped live-room rewrite shared by {@code C5.h.c} and {@code p031e5.k}. */
    public static void applyLiveRedirect(SearchItemModel searchItemModel) {
        if (searchItemModel.getRoomid() != 0) {
            searchItemModel.setArcurl("https://live.bilibili.com/" + searchItemModel.getRoomid());
            searchItemModel.setAid(searchItemModel.getRoomid());
            searchItemModel.setAuthor(searchItemModel.getUname());
        }
    }

    private static VideoModel copyHistory(HistoryVideoModel historyVideoModel) {
        VideoModel videoModel = new VideoModel();
        videoModel.setBvid(historyVideoModel.getBvid());
        HistoryModel history = historyVideoModel.getHistory();
        if (history != null) {
            videoModel.setEpid(history.getEpid());
            videoModel.setCid(history.getCid());
            videoModel.setAid(history.getOid());
            videoModel.setBvid(history.getBvid());
        }
        videoModel.setPic(historyVideoModel.getCover());
        videoModel.setRedirect_url(historyVideoModel.getUri());
        videoModel.setTitle(historyVideoModel.getTitle());
        videoModel.setOwner(new OwnerModel());
        OwnerModel owner = videoModel.getOwner();
        if (owner != null) {
            owner.setMid(historyVideoModel.getAuthor_mid());
        }
        OwnerModel owner2 = videoModel.getOwner();
        if (owner2 != null) {
            owner2.setFace(historyVideoModel.getAuthor_face());
        }
        OwnerModel owner3 = videoModel.getOwner();
        if (owner3 != null) {
            owner3.setName(historyVideoModel.getAuthor_name());
        }
        videoModel.setProgress(historyVideoModel.getProgress() * ((long) 1000));
        return videoModel;
    }
}
