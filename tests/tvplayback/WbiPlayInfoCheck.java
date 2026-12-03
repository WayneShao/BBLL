package com.xx.blbl.playback;

import com.xx.blbl.model.player.DashInfoModel;
import com.xx.blbl.model.player.PlayInfoModel;
import java.util.Collections;

public final class WbiPlayInfoCheck {
    private static void check(PlayInfoModel info, boolean ok, String expected) {
        StringBuilder calls = new StringBuilder();
        WbiPlayInfo.dispatch(info, ok, new WbiPlayInfo.Actions() {
            public void play(PlayInfoModel model) {
                if (model != info) throw new AssertionError("WBI must hand off the original model");
                calls.append('P');
            }
            public void requestOrdinaryStream() { calls.append('R'); }
            public void reportApiError() { calls.append('E'); }
        });
        if (!expected.contentEquals(calls)) throw new AssertionError(expected + " != " + calls);
    }

    public static void main(String[] args) {
        PlayInfoModel info = new PlayInfoModel();
        check(null, true, "R");
        check(null, false, "RER");
        check(info, true, "R");
        DashInfoModel dash = new DashInfoModel();
        info.setDash(dash);
        check(info, false, "RER");
        dash.setVideo(Collections.emptyList()); // Present, not necessarily populated.
        check(info, true, "P");
        check(info, false, "PER");
        System.out.println("WbiPlayInfoCheck: 6 callback sequences OK");
    }
}
