package com.xx.blbl.ui.fragment;

import android.content.Context;
import android.view.View;
import androidx.media3.exoplayer.ExoPlayer;
import com.xx.blbl.model.live.LiveQuality;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.playback.PreviousEpisode;
import com.xx.blbl.ui.MainActivity;
import com.xx.blbl.ui.adapter.video.VideoThumbnail;
import com.xx.blbl.ui.dialog.VideoInfoDialog;
import com.xx.blbl.ui.dialog.videoactions.VideoActionsDialog;
import com.xx.blbl.ui.view.exoplayer.MyPlayerView;
import com.xx.blbl.ui.view.exoplayer.OnVideoSettingChangeListener;
import java.util.List;

/* JADX INFO: loaded from: classes.dex */
public final class PlayerActionListener implements OnVideoSettingChangeListener, com.xx.blbl.ui.adapter.OnItemClickListener {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ VideoPlayerFragment fragment;

    public /* synthetic */ PlayerActionListener(VideoPlayerFragment uVar) {
        this.fragment = uVar;
    }

    @Override // com.xx.blbl.ui.view.exoplayer.OnVideoSettingChangeListener
    public void onAspectRatioChange(int i4) {
        MyPlayerView myPlayerView;
        VideoPlayerFragment uVar = this.fragment;
        if (uVar.isAdded() && (myPlayerView = uVar.playerView) != null) {
            myPlayerView.setResizeMode(i4);
        }
    }

    @Override // com.xx.blbl.ui.view.exoplayer.OnVideoSettingChangeListener
    public void onAudioChange(int i4) {
        VideoPlayerFragment.switchAudioTrack(this.fragment, i4);
    }

    @Override // com.xx.blbl.ui.view.exoplayer.OnVideoSettingChangeListener
    public void onButtonClick(int i4) {
        VideoModel videoModel;
        Context contextJ;
        VideoPlayerFragment uVar = this.fragment;
        if (i4 == -1) {
            if (!uVar.isAdded() || (videoModel = uVar.controller.currentVideo) == null || (contextJ = uVar.getContext()) == null) {
                return;
            }
            VideoInfoDialog.show(contextJ, videoModel, VideoThumbnail::load);
            return;
        }
        if (i4 == 0) {
            VideoPlayerFragment.showEpisodeChooser(uVar);
            return;
        }
        if (i4 == 1) {
            VideoPlayerFragment.showUploaderVideos(uVar);
            return;
        }
        if (i4 != 2) {
            if (i4 == 3) {
                uVar.setRelatedVideosVisible(true);
                return;
            }
            if (i4 != 4) {
                return;
            }
            uVar.exitingPlayer = true;
            MainActivity mainActivityH = ((MainActivity) uVar.getActivity());
            if (mainActivityH != null) {
                mainActivityH.onBackPressed();
                return;
            }
            return;
        }
        if (uVar.isAdded()) {
            ExoPlayer f7 = uVar.player;
            if (f7 != null) {
                f7.pause();
            }
            Context context = uVar.getContext();
            if (!(context instanceof MainActivity) || ((MainActivity) context).isFinishing()) {
                return;
            }
            VideoActionsDialog.show(context, uVar.controller.currentVideo, new PlayerDialogActionHandler(uVar, 3));
        }
    }

    @Override // a5.c
    public void onClick(View view, int i4) {
        VideoPlayerFragment uVar = this.fragment;
        List list = uVar.controller.relatedVideos;
        if (list == null || i4 < 0 || i4 >= list.size()) {
            return;
        }
        uVar.controller.currentVideo = (VideoModel) list.get(i4);
        uVar.controller.startPlayback();
        uVar.setRelatedVideosVisible(false);
    }

    @Override
    public void onLiveOptionsClick() {
        this.fragment.openLiveStreamOptions();
    }

    @Override // com.xx.blbl.ui.view.exoplayer.OnVideoSettingChangeListener
    public void onLiveQualityChange(int i4) {
        LiveQuality liveQuality;
        VideoPlayerFragment uVar = this.fragment;
        if (i4 == 0) {
            liveQuality = LiveQuality.Fluent;
        } else if (i4 == 1) {
            liveQuality = LiveQuality.StandardDefinition;
        } else {
            liveQuality = LiveQuality.HighDefinition;
        }
        com.xx.blbl.player.PlaybackController eVar = uVar.controller;
        if (liveQuality != eVar.selectedLiveQuality) {
            eVar.selectedLiveQuality = liveQuality;
            VideoModel videoModel = eVar.currentVideo;
            if (videoModel != null) {
                eVar.network().getLiveUrl(videoModel.getAid(), eVar.selectedLiveQuality.getCode(), new com.xx.blbl.player.StreamAndSubtitleCallback(eVar, 0));
            }
        }
    }

    @Override // com.xx.blbl.ui.view.exoplayer.OnVideoSettingChangeListener
    public void onMenuDown() {
        VideoPlayerFragment uVar = this.fragment;
        com.xx.blbl.player.PlaybackController eVar = uVar.controller;
        int i4 = eVar.playbackType;
        if (i4 != 0) {
            if (i4 == 1) {
                VideoPlayerFragment.showEpisodeChooser(uVar);
            }
        } else if (eVar.ugcSeries != null) {
            VideoPlayerFragment.showEpisodeChooser(uVar);
        } else {
            VideoPlayerFragment.showUploaderVideos(uVar);
        }
    }

    @Override // com.xx.blbl.ui.view.exoplayer.OnVideoSettingChangeListener
    public void onNext() {
        this.fragment.controller.playNext(true);
    }

    @Override // com.xx.blbl.ui.view.exoplayer.OnVideoSettingChangeListener
    public void onPlaySpeedChange(float f7) {
    }

    @Override // com.xx.blbl.ui.view.exoplayer.OnVideoSettingChangeListener
    public void onPrevious() {
        com.xx.blbl.player.PlaybackController controller = this.fragment.controller;
        PreviousEpisode result = PreviousEpisode.select(controller.playbackType, controller.currentEpisodeIndex, controller.currentVideo,
                controller.seasonEpisodes, controller.ugcSeries, controller.videoPages);
        if (result == PreviousEpisode.NONE) return;
        controller.requestPlayInfo();
        if (result == PreviousEpisode.PAGE) {
            VideoPlayerFragment page = (VideoPlayerFragment) controller.fragmentRef.get();
            if (page != null) page.refreshVideoMetadata();
        }
    }

    @Override // com.xx.blbl.ui.view.exoplayer.OnVideoSettingChangeListener
    public void onResolutionChange(int i4) {
        VideoPlayerFragment.switchVideoQuality(this.fragment, i4);
    }

    @Override // com.xx.blbl.ui.view.exoplayer.OnVideoSettingChangeListener
    public void onSubtitleChange(int i4) {
        this.fragment.controller.selectSubtitleByIndex(i4);
    }

    @Override // com.xx.blbl.ui.view.exoplayer.OnVideoSettingChangeListener
    public void onVideoCodecChange(int i4) {
        VideoPlayerFragment.switchVideoCodec(this.fragment, i4);
    }
}
