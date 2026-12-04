package com.xx.blbl.playback;

import com.xx.blbl.model.subtitle.SubtitleInfoModel;
import java.util.List;
import java.util.Locale;

/**
 * Pure subtitle track selection and AI-label formatting rules.
 *
 * <p>Persists user intent as unset/default, explicit Off, or a preferred
 * language code ({@code lan}), never a list index or transient URL.</p>
 */
public final class SubtitleSelector {

    public static final int MODE_UNSET = 0;
    public static final int MODE_OFF = 1;
    public static final int MODE_ON = 2;

    private SubtitleSelector() {
    }

    public static boolean isOffEntry(SubtitleInfoModel item) {
        return item != null && "-1".equals(item.getId());
    }

    public static boolean isAi(SubtitleInfoModel item) {
        if (item == null || isOffEntry(item)) {
            return false;
        }
        Integer type = item.getType();
        if (type != null && type == 1) {
            return true;
        }
        String lan = item.getLan();
        return lan != null && lan.toLowerCase(Locale.ROOT).startsWith("ai-");
    }

    public static boolean isAiTranslation(SubtitleInfoModel item) {
        if (!isAi(item)) {
            return false;
        }
        Integer aiType = item.getAi_type();
        return aiType != null && aiType == 1;
    }

    public static String formatLabel(SubtitleInfoModel item, String aiSuffix, String aiTranslateSuffix) {
        if (item == null) {
            return "";
        }
        String base = item.getLan_doc();
        if (base == null || base.trim().isEmpty()) {
            base = item.getLan() != null ? item.getLan() : "";
        }
        if (isOffEntry(item) || !isAi(item)) {
            return base;
        }
        String upper = base.toUpperCase(Locale.ROOT);
        if (upper.contains("AI") || base.contains("自动")) {
            return base;
        }
        return base + (isAiTranslation(item) ? aiTranslateSuffix : aiSuffix);
    }

    /**
     * Picks the best track index in {@code tracks}, or {@code tracks.size()} to
     * select the appended Off row.
     */
    public static int chooseIndex(List<SubtitleInfoModel> tracks, int mode,
            String preferredLan, boolean legacyShowSubtitle) {
        if (tracks == null || tracks.isEmpty()) {
            return 0;
        }
        if (mode == MODE_OFF) {
            return tracks.size();
        }
        if (mode == MODE_UNSET && !legacyShowSubtitle) {
            return tracks.size();
        }
        if (preferredLan != null && !preferredLan.trim().isEmpty()) {
            String target = preferredLan.trim().toLowerCase(Locale.ROOT);
            for (int i = 0; i < tracks.size(); i++) {
                SubtitleInfoModel item = tracks.get(i);
                if (item != null && target.equals(norm(item.getLan()))) {
                    return i;
                }
            }
            String family = languageFamily(target);
            int aiFallback = -1;
            for (int i = 0; i < tracks.size(); i++) {
                SubtitleInfoModel item = tracks.get(i);
                if (item != null && family.equals(languageFamily(norm(item.getLan())))) {
                    if (!isAi(item)) {
                        return i;
                    }
                    if (aiFallback < 0) {
                        aiFallback = i;
                    }
                }
            }
            if (aiFallback >= 0) {
                return aiFallback;
            }
        }
        // Prefer manual Chinese, then any Chinese, then index 0.
        int anyChinese = -1;
        for (int i = 0; i < tracks.size(); i++) {
            SubtitleInfoModel item = tracks.get(i);
            if (item != null && "zh".equals(languageFamily(norm(item.getLan())))) {
                if (!isAi(item)) {
                    return i;
                }
                if (anyChinese < 0) {
                    anyChinese = i;
                }
            }
        }
        return anyChinese >= 0 ? anyChinese : 0;
    }

    private static String norm(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
    }

    static String languageFamily(String lan) {
        String s = norm(lan);
        if (s.startsWith("ai-")) {
            s = s.substring(3);
        }
        int dash = s.indexOf('-');
        int under = s.indexOf('_');
        int cut = dash >= 0 && under >= 0 ? Math.min(dash, under) : Math.max(dash, under);
        return cut > 0 ? s.substring(0, cut) : s;
    }
}
