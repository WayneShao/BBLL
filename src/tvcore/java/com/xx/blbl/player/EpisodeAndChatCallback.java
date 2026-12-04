package com.xx.blbl.player;

import android.content.Context;
import android.text.TextUtils;
import com.xx.blbl.model.episode.EpisodeModel;
import com.xx.blbl.model.live.ChatHostUrlModel;
import com.xx.blbl.model.series.EpisodesDetailModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.chat.WebSocketEcho;
import com.xx.blbl.network.response.Base2Response;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.network.response.ChatRoomWrapper;
import com.xx.blbl.ui.MainActivity;
import com.xx.blbl.ui.fragment.VideoPlayerFragment;
import com.xx.blbl.ui.view.seekpreview.SeekPreviewRequestToken;
import java.util.List;

/* JADX INFO: loaded from: classes.dex */
public final class EpisodeAndChatCallback implements NetResultCallback {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ int requestType;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final /* synthetic */ PlaybackController controller;

    /* JADX INFO: renamed from: c, reason: collision with root package name */
    public final /* synthetic */ VideoModel video;

    /**
     * The preview request this pre-request answers; {@code null} for callers
     * outside the play-info boundary (chat room, legacy episode loads).
     */
    private final SeekPreviewRequestToken seekPreviewRequest;
    private final int liveChatGen;

    public /* synthetic */ EpisodeAndChatCallback(PlaybackController eVar, VideoModel videoModel, int i4) {
        this(eVar, videoModel, i4, null, -1);
    }

    public EpisodeAndChatCallback(PlaybackController eVar, VideoModel videoModel, int i4,
            SeekPreviewRequestToken seekPreviewRequest) {
        this(eVar, videoModel, i4, seekPreviewRequest, -1);
    }

    private EpisodeAndChatCallback(PlaybackController eVar, VideoModel videoModel, int i4,
            SeekPreviewRequestToken seekPreviewRequest, int liveChatGen) {
        this.requestType = i4;
        this.controller = eVar;
        this.video = videoModel;
        this.seekPreviewRequest = seekPreviewRequest;
        this.liveChatGen = liveChatGen;
    }

    public static EpisodeAndChatCallback forLiveChat(PlaybackController eVar, VideoModel videoModel, int liveChatGen) {
        return new EpisodeAndChatCallback(eVar, videoModel, 0, null, liveChatGen);
    }

    /**
     * Drops an answer whose request is no longer current before it can rewrite
     * the episode model or rebuild the player.
     */
    private boolean isSeekPreviewRequestCurrent() {
        SeekPreviewRequestToken request = this.seekPreviewRequest;
        if (request == null) {
            return true;
        }
        VideoPlayerFragment owner = (VideoPlayerFragment) this.controller.fragmentRef.get();
        return owner != null && owner.isSeekPreviewRequestCurrent(request);
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public final void onFailure(Throwable th) {
        switch (this.requestType) {
            case 0:
                break;
            default:
                if (!isSeekPreviewRequestCurrent()) {
                    break;
                }
                PlaybackController eVar = this.controller;
                Context context = eVar.context;
                if (context instanceof MainActivity) {
                    if (!((MainActivity) context).isFinishing()) {
                        com.xx.blbl.ui.view.InAppToast.show(eVar.context, String.valueOf(th), 0);
                    }
                }
                eVar.requestPlayInfo();
                break;
        }
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public final void onResponse(Object obj) {
        ChatRoomWrapper chatRoomWrapper;
        EpisodesDetailModel episodesDetailModel;
        EpisodesDetailModel episodesDetailModel2;
        List<EpisodeModel> episodes;
        EpisodesDetailModel episodesDetailModel3;
        String title;
        VideoModel videoModel;
        EpisodesDetailModel episodesDetailModel4;
        switch (this.requestType) {
            case 0:
                BaseResponse baseResponse = (BaseResponse) obj;
                if (baseResponse != null && (chatRoomWrapper = (ChatRoomWrapper) baseResponse.getData()) != null) {
                    String token = chatRoomWrapper.getToken();
                    List<ChatHostUrlModel> host_list = chatRoomWrapper.getHost_list();
                    java.util.ArrayList<String> wssUrls = new java.util.ArrayList<>();
                    if (host_list != null) {
                        for (ChatHostUrlModel item : host_list) {
                            if (item != null && !TextUtils.isEmpty(item.getHost()) && item.getWss_port() > 0) {
                                wssUrls.add("wss://" + item.getHost() + ':' + item.getWss_port() + "/sub");
                            }
                        }
                    }
                    String str = wssUrls.isEmpty() ? "" : wssUrls.get(0);
                    if (!TextUtils.isEmpty(str) && !TextUtils.isEmpty(token)) {
                        PlaybackController eVar = this.controller;
                        boolean currentChat = this.liveChatGen >= 0
                                ? eVar.isLiveChatSessionCurrent(this.liveChatGen, this.video.getAid())
                                : (eVar.playbackType == 2 && eVar.activeLiveChatRoomId > 0L
                                        && eVar.activeLiveChatRoomId == this.video.getAid()
                                        && eVar.isLivePageForeground());
                        if (!currentChat) {
                            break;
                        }
                        WebSocketEcho webSocketEcho = eVar.liveChatClient;
                        if (webSocketEcho != null) {
                            webSocketEcho.release();
                            eVar.liveChatClient = null;
                        }
                        WebSocketEcho webSocketEchoBuild = WebSocketEcho.build(str, token, Long.valueOf(this.video.getAid()), Long.valueOf(eVar.appSession.userMid));
                        eVar.liveChatClient = webSocketEchoBuild;
                        if (webSocketEchoBuild != null) {
                            webSocketEchoBuild.setHostList(wssUrls);
                            webSocketEchoBuild.setOnDanmakuListener(eVar.liveDanmakuCallback::appendLiveDanmaku);
                        }
                        break;
                    }
                }
                break;
            default:
                if (!isSeekPreviewRequestCurrent()) {
                    break;
                }
                Base2Response base2Response = (Base2Response) obj;
                PlaybackController eVar2 = this.controller;
                if (base2Response == null || base2Response.getCode() != 0) {
                    Context context = eVar2.context;
                    if (context instanceof MainActivity) {
                        if (!((MainActivity) context).isFinishing()) {
                            com.xx.blbl.ui.view.InAppToast.show(eVar2.context, String.valueOf(base2Response != null ? base2Response.getMessage() : null), 0);
                        }
                    }
                }
                if (base2Response != null && (episodesDetailModel4 = (EpisodesDetailModel) base2Response.getResult()) != null) {
                    long season_id = episodesDetailModel4.getSeason_id();
                    VideoModel videoModel2 = eVar2.currentVideo;
                    if (videoModel2 != null) {
                        videoModel2.setSid(season_id);
                    }
                }
                if (base2Response != null && (episodesDetailModel3 = (EpisodesDetailModel) base2Response.getResult()) != null && (title = episodesDetailModel3.getTitle()) != null && (videoModel = eVar2.currentVideo) != null) {
                    videoModel.setTitle(title);
                }
                if (base2Response != null && (episodesDetailModel2 = (EpisodesDetailModel) base2Response.getResult()) != null && (episodes = episodesDetailModel2.getEpisodes()) != null && !episodes.isEmpty()) {
                    eVar2.seasonEpisodes = episodes;
                    EpisodeModel episodeModel = episodes.get(episodes.size() - 1);
                    VideoModel videoModel3 = this.video;
                    if (TextUtils.isEmpty(videoModel3.getBvid()) && videoModel3.getAid() == 0) {
                        int i4 = eVar2.startEpisodeIndex;
                        if (i4 > 0 && i4 < episodes.size()) {
                            episodeModel = episodes.get(eVar2.startEpisodeIndex);
                        }
                        VideoModel videoModel4 = eVar2.currentVideo;
                        if (videoModel4 != null) {
                            videoModel4.setBvid(episodeModel.getBvid());
                        }
                        VideoModel videoModel5 = eVar2.currentVideo;
                        if (videoModel5 != null) {
                            videoModel5.setAid(episodeModel.getAid());
                        }
                        VideoModel videoModel6 = eVar2.currentVideo;
                        if (videoModel6 != null) {
                            videoModel6.setCid(episodeModel.getCid());
                        }
                    }
                }
                if (base2Response != null && (episodesDetailModel = (EpisodesDetailModel) base2Response.getResult()) != null) {
                    eVar2.seasonType = episodesDetailModel.getType();
                }
                VideoPlayerFragment uVar = (VideoPlayerFragment) eVar2.fragmentRef.get();
                if (uVar != null) {
                    uVar.refreshBangumiMetadata();
                }
                eVar2.requestPlayInfo();
                break;
        }
    }

    private final void ignoreFailure(Throwable th) {
    }
}
