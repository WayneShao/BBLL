package com.xx.blbl.ui.view.youtubeTapView.youtube;

import androidx.media3.common.Player;
import com.xx.blbl.ui.view.exoplayer.MyPlayerView;

/* JADX INFO: loaded from: classes.dex */
public interface YouTubeOverlayPerformListener {
    void onAnimationEnd();

    void onAnimationStart();

    Boolean shouldForward(Player player, MyPlayerView playerView, float touchX);
}
