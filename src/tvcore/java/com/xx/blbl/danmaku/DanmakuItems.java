package com.xx.blbl.danmaku;

import com.kuaishou.akdanmaku.data.DanmakuItemData;

public final class DanmakuItems {
    private DanmakuItems() {}

    public static DanmakuItemData create(long id, long positionMs, String content, int mode,
            int textSize, int color, int rank) {
        if (mode != DanmakuItemData.DANMAKU_MODE_CENTER_BOTTOM
                && mode != DanmakuItemData.DANMAKU_MODE_CENTER_TOP) {
            mode = DanmakuItemData.DANMAKU_MODE_ROLLING;
        }
        return new DanmakuItemData(id, positionMs, content, mode, textSize, color,
                0, DanmakuItemData.DANMAKU_STYLE_NONE, rank, null, DanmakuItemData.MERGED_TYPE_NORMAL);
    }
}
