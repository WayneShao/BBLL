package o5;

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
import com.xx.blbl.ui.fragment.u;
import com.xx.blbl.ui.view.seekpreview.SeekPreviewRequestToken;
import java.util.List;

/* JADX INFO: loaded from: classes.dex */
public final class a implements NetResultCallback {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ int a;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final /* synthetic */ e b;

    /* JADX INFO: renamed from: c, reason: collision with root package name */
    public final /* synthetic */ VideoModel c;

    /**
     * The preview request this pre-request answers; {@code null} for callers
     * outside the play-info boundary (chat room, legacy episode loads).
     */
    private final SeekPreviewRequestToken seekPreviewRequest;

    public /* synthetic */ a(e eVar, VideoModel videoModel, int i4) {
        this(eVar, videoModel, i4, null);
    }

    public a(e eVar, VideoModel videoModel, int i4,
            SeekPreviewRequestToken seekPreviewRequest) {
        this.a = i4;
        this.b = eVar;
        this.c = videoModel;
        this.seekPreviewRequest = seekPreviewRequest;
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
        u owner = (u) this.b.T.get();
        return owner != null && owner.isSeekPreviewRequestCurrent(request);
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public final void onFailure(Throwable th) {
        switch (this.a) {
            case 0:
                break;
            default:
                if (!isSeekPreviewRequestCurrent()) {
                    break;
                }
                e eVar = this.b;
                Context context = eVar.a;
                if (context instanceof MainActivity) {
                    if (!((MainActivity) context).isFinishing()) {
                        com.xx.blbl.ui.view.InAppToast.show(eVar.a, String.valueOf(th), 0);
                    }
                }
                eVar.g();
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
        switch (this.a) {
            case 0:
                BaseResponse baseResponse = (BaseResponse) obj;
                if (baseResponse != null && (chatRoomWrapper = (ChatRoomWrapper) baseResponse.getData()) != null) {
                    String token = chatRoomWrapper.getToken();
                    List<ChatHostUrlModel> host_list = chatRoomWrapper.getHost_list();
                    String str = "";
                    if (host_list != null && !host_list.isEmpty()) {
                        ChatHostUrlModel chatHostUrlModel = host_list.get(0);
                        str = "wss://" + chatHostUrlModel.getHost() + ':' + chatHostUrlModel.getWss_port() + "/sub";
                    }
                    if (!TextUtils.isEmpty(str) && !TextUtils.isEmpty(token)) {
                        e eVar = this.b;
                        WebSocketEcho webSocketEcho = eVar.w0;
                        if (webSocketEcho != null) {
                            webSocketEcho.release();
                            eVar.w0 = null;
                        }
                        WebSocketEcho webSocketEchoBuild = WebSocketEcho.build(str, token, Long.valueOf(this.c.getAid()), Long.valueOf(eVar.S.e));
                        eVar.w0 = webSocketEchoBuild;
                        if (webSocketEchoBuild != null) {
                            webSocketEchoBuild.setOnDanmakuListener(eVar.z0::c);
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
                e eVar2 = this.b;
                if (base2Response == null || base2Response.getCode() != 0) {
                    Context context = eVar2.a;
                    if (context instanceof MainActivity) {
                        if (!((MainActivity) context).isFinishing()) {
                            com.xx.blbl.ui.view.InAppToast.show(eVar2.a, String.valueOf(base2Response != null ? base2Response.getMessage() : null), 0);
                        }
                    }
                }
                if (base2Response != null && (episodesDetailModel4 = (EpisodesDetailModel) base2Response.getResult()) != null) {
                    long season_id = episodesDetailModel4.getSeason_id();
                    VideoModel videoModel2 = eVar2.b;
                    if (videoModel2 != null) {
                        videoModel2.setSid(season_id);
                    }
                }
                if (base2Response != null && (episodesDetailModel3 = (EpisodesDetailModel) base2Response.getResult()) != null && (title = episodesDetailModel3.getTitle()) != null && (videoModel = eVar2.b) != null) {
                    videoModel.setTitle(title);
                }
                if (base2Response != null && (episodesDetailModel2 = (EpisodesDetailModel) base2Response.getResult()) != null && (episodes = episodesDetailModel2.getEpisodes()) != null && !episodes.isEmpty()) {
                    eVar2.e = episodes;
                    EpisodeModel episodeModel = episodes.get(episodes.size() - 1);
                    VideoModel videoModel3 = this.c;
                    if (TextUtils.isEmpty(videoModel3.getBvid()) && videoModel3.getAid() == 0) {
                        int i4 = eVar2.e0;
                        if (i4 > 0 && i4 < episodes.size()) {
                            episodeModel = episodes.get(eVar2.e0);
                        }
                        VideoModel videoModel4 = eVar2.b;
                        if (videoModel4 != null) {
                            videoModel4.setBvid(episodeModel.getBvid());
                        }
                        VideoModel videoModel5 = eVar2.b;
                        if (videoModel5 != null) {
                            videoModel5.setAid(episodeModel.getAid());
                        }
                        VideoModel videoModel6 = eVar2.b;
                        if (videoModel6 != null) {
                            videoModel6.setCid(episodeModel.getCid());
                        }
                    }
                }
                if (base2Response != null && (episodesDetailModel = (EpisodesDetailModel) base2Response.getResult()) != null) {
                    eVar2.W = episodesDetailModel.getType();
                }
                u uVar = (u) eVar2.T.get();
                if (uVar != null) {
                    uVar.o0();
                }
                eVar2.g();
                break;
        }
    }

    private final void a(Throwable th) {
    }
}
