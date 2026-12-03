package com.xx.blbl.playback;

import com.xx.blbl.model.player.DashInfoModel;
import com.xx.blbl.model.player.PlayInfoModel;

public final class WbiPlayInfo {
    private WbiPlayInfo() {}

    public interface Actions {
        void play(PlayInfoModel info);
        void requestOrdinaryStream();
        void reportApiError();
    }

    public static void dispatch(PlayInfoModel info, boolean apiSucceeded, Actions actions) {
        DashInfoModel dash = info == null ? null : info.getDash();
        if (dash == null || dash.getVideo() == null) {
            actions.requestOrdinaryStream();
        } else {
            actions.play(info);
        }

        // BBLL handles the API status after inspecting the payload, even on a fallback.
        if (!apiSucceeded) {
            actions.reportApiError();
            actions.requestOrdinaryStream();
        }
    }
}
