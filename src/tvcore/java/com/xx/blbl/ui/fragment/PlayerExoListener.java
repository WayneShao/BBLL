package com.xx.blbl.ui.fragment;

import android.content.Context;
import android.view.View;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import com.xx.blbl.ui.view.InAppToast;
import kotlin.jvm.internal.Intrinsics;

/** Keeps the watch progress, interaction overlay and danmaku in sync with the player. */
public final class PlayerExoListener implements Player.Listener {
    private final VideoPlayerFragment fragment;

    public PlayerExoListener(VideoPlayerFragment fragment) {
        this.fragment = fragment;
    }

    @Override public void onEvents(Player player, Player.Events events) {
        Intrinsics.checkNotNullParameter(player, "player");
        if (!fragment.isAdded()) return;
        if (events.contains(Player.EVENT_IS_PLAYING_CHANGED)) {
            boolean seamless = fragment.playerView != null && fragment.playerView.isSeamlessRebuildActive();
            if (fragment.playerView != null) {
                fragment.playerView.setKeepScreenOn(player.isPlaying() || seamless);
            }
            fragment.reportPlayHeartbeat(player.isPlaying() ? 3 : 2);

            // 1.5.2 also compares against 11, although it is not a public Media3 playback state.
            if (player.getPlaybackState() == 11) finishInteraction();
            if (player.getPlaybackState() == Player.STATE_ENDED
                    && player.getDuration() - player.getCurrentPosition() < 20L
                    && (fragment.relatedPanel == null || fragment.relatedPanel.getVisibility() != View.VISIBLE)) {
                finishInteraction();
            }

            if (player.isPlaying()) {
                if (fragment.isAdded() && fragment.playerView != null) fragment.playerView.startDm();
                long position = player.getCurrentPosition();
                if (fragment.isAdded() && fragment.playerView != null) fragment.playerView.seekDmTo(position);
                if (fragment.clockView != null) fragment.clockView.setVisibility(View.GONE);
            } else {
                if (fragment.isAdded() && fragment.playerView != null) fragment.playerView.pauseDm();
                if (fragment.clockView != null && !seamless) fragment.clockView.setVisibility(View.VISIBLE);
            }
            fragment.onPlayerIsPlayingChanged(player.isPlaying());
        }
        if (events.contains(Player.EVENT_PLAYER_ERROR)) {
            PlaybackException error = player.getPlayerError();
            if (error == null) {
                return;
            }
            if (fragment.controller.playbackType == 2) {
                if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW
                        && fragment.tryRecoverBehindLiveWindow()) {
                    return;
                }
                if (fragment.tryRecoverLiveStreamError()) {
                    return;
                }
            } else if (fragment.tryRecoverVodPlaybackError(error)) {
                return;
            }
            Context context = fragment.getContext();
            if (context != null) {
                InAppToast.show(context, String.valueOf(error.getMessage()), 1);
            }
        }
    }

    @Override
    public void onPlaybackStateChanged(int playbackState) {
        if (!fragment.isAdded()) {
            return;
        }
        fragment.onPlayerPlaybackStateChanged(playbackState);
    }

    @Override
    public void onPositionDiscontinuity(Player.PositionInfo oldPosition, Player.PositionInfo newPosition, int reason) {
        if (!fragment.isAdded()) {
            return;
        }
        if (reason == Player.DISCONTINUITY_REASON_SEEK) {
            fragment.onPlayerSeekDiscontinuity();
        }
    }

    @Override
    public void onAudioSessionIdChanged(int audioSessionId) {
        if (!fragment.isAdded()) {
            return;
        }
        fragment.onPlayerAudioSessionIdChanged(audioSessionId);
    }

    private void finishInteraction() {
        if (fragment.consumeSleepAfterEpisode()) {
            return;
        }
        fragment.controller.playNext(false);
        if (fragment.controller.isInteractiveVideo && fragment.interactionView != null) fragment.interactionView.refreshEdgeQuestions();
    }
}
