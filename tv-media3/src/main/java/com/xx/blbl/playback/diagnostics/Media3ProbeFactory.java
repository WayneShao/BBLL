package com.xx.blbl.playback.diagnostics;

import androidx.media3.common.Player;

/** Production probe factory. */
public final class Media3ProbeFactory implements ProbeFactory {

    @Override
    public SessionProbe create(Player player) {
        return new Media3PlayerProbe(player);
    }
}
