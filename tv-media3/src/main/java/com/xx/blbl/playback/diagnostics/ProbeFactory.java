package com.xx.blbl.playback.diagnostics;

import androidx.media3.common.Player;

/** Creates the probe for one bind. One factory call must not allocate history. */
public interface ProbeFactory {
    SessionProbe create(Player player);
}
