package com.xx.blbl.ui.fragment;

import android.content.Context;
import android.view.View;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import com.xx.blbl.ui.view.InAppToast;
import kotlin.jvm.internal.Intrinsics;

/** Keeps the watch progress, interaction overlay and danmaku in sync with the player. */
public final class o implements Player.Listener {
    private final u fragment;

    public o(u fragment) {
        this.fragment = fragment;
    }

    @Override public void onEvents(Player player, Player.Events events) {
        Intrinsics.checkNotNullParameter(player, "player");
        if (!fragment.isAdded()) return;
        if (events.contains(Player.EVENT_IS_PLAYING_CHANGED)) {
            if (fragment.r0 != null) fragment.r0.setKeepScreenOn(player.isPlaying());
            fragment.c0(player.isPlaying() ? 3 : 2);

            // 1.5.2 also compares against 11, although it is not a public Media3 playback state.
            if (player.getPlaybackState() == 11) finishInteraction();
            if (player.getPlaybackState() == Player.STATE_ENDED
                    && player.getDuration() - player.getCurrentPosition() < 20L
                    && (fragment.x0 == null || fragment.x0.getVisibility() != View.VISIBLE)) {
                finishInteraction();
            }

            if (player.isPlaying()) {
                if (fragment.isAdded() && fragment.r0 != null) fragment.r0.startDm();
                long position = player.getCurrentPosition();
                if (fragment.isAdded() && fragment.r0 != null) fragment.r0.seekDmTo(position);
                if (fragment.t0 != null) fragment.t0.setVisibility(View.GONE);
            } else {
                if (fragment.isAdded() && fragment.r0 != null) fragment.r0.pauseDm();
                if (fragment.t0 != null) fragment.t0.setVisibility(View.VISIBLE);
            }
        }
        if (events.contains(Player.EVENT_PLAYER_ERROR)) {
            Context context = fragment.getContext();
            if (context != null) {
                PlaybackException error = player.getPlayerError();
                InAppToast.show(context, String.valueOf(error == null ? null : error.getMessage()), 1);
            }
        }
    }

    private void finishInteraction() {
        fragment.G0.m(false);
        if (fragment.G0.t0 && fragment.F0 != null) fragment.F0.d();
    }
}
