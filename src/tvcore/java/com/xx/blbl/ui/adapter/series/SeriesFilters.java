package com.xx.blbl.ui.adapter.series;

import android.content.Context;
import com.xx.blbl.R;
import com.xx.blbl.model.series.AllSeriesFilterModel;
import com.xx.blbl.model.series.AllSeriesFilterOption;
import com.xx.blbl.model.series.SeriesTypeEnum;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Builds the filter bar shown above the series grid on the detail page.
 *
 * <p>The bar is a list of {@link AllSeriesFilterModel} rows.  Each row carries a
 * localized title, an icon, the query key it feeds and the catalogue of options
 * the original app shipped for that series type.  Row order is behaviour, so
 * every type below is written out explicitly rather than derived from a generic
 * rule.  Option lists are reproduced verbatim, including entries that look like
 * mistakes, such as the duplicated "灾难" movie style.
 *
 * <p>{@link AllSeriesFilterModel#getCurrentSelect()} is left at its default of
 * {@code 0}, so a freshly built bar shows the first option of every row.  That is
 * the "all" entry wherever one exists; sort rows start on their default order.
 */
public final class SeriesFilters {

    private SeriesFilters() {
    }

    /**
     * Returns the ordered filter rows for a series type, or an empty list for a
     * type that has no filter bar.
     *
     * @param seriesType a {@link SeriesTypeEnum} type code
     */
    public static List<AllSeriesFilterModel> forType(Context context, int seriesType) {
        if (seriesType == SeriesTypeEnum.Anime.getType()) {
            return anime(context);
        }
        if (seriesType == SeriesTypeEnum.ChinaAnime.getType()) {
            return chinaAnime(context);
        }
        if (seriesType == SeriesTypeEnum.Movie.getType()) {
            return movie(context);
        }
        if (seriesType == SeriesTypeEnum.Drama.getType()) {
            return drama(context);
        }
        if (seriesType == SeriesTypeEnum.Documentary.getType()) {
            return documentary(context);
        }
        if (seriesType == SeriesTypeEnum.Variety.getType()) {
            return variety(context);
        }
        return Collections.emptyList();
    }

    private static List<AllSeriesFilterModel> anime(Context context) {
        int type = SeriesTypeEnum.Anime.getType();
        return rows(
                order(context, type),
                versionType(context),
                spokenLanguage(context),
                area(context, type),
                status(context),
                payType(context),
                seasonMonth(context),
                year(context),
                style(context, type));
    }

    private static List<AllSeriesFilterModel> chinaAnime(Context context) {
        int type = SeriesTypeEnum.ChinaAnime.getType();
        return rows(
                order(context, type),
                versionType(context),
                status(context),
                payType(context),
                year(context),
                style(context, type));
    }

    private static List<AllSeriesFilterModel> movie(Context context) {
        int type = SeriesTypeEnum.Movie.getType();
        return rows(
                order(context, type),
                area(context, type),
                style(context, type),
                releaseYear(context),
                payType(context));
    }

    private static List<AllSeriesFilterModel> drama(Context context) {
        int type = SeriesTypeEnum.Drama.getType();
        return rows(
                order(context, type),
                area(context, type),
                style(context, type),
                releaseYear(context),
                payType(context));
    }

    private static List<AllSeriesFilterModel> documentary(Context context) {
        int type = SeriesTypeEnum.Documentary.getType();
        return rows(
                order(context, type),
                style(context, type),
                producer(context),
                releaseYear(context),
                payType(context));
    }

    private static List<AllSeriesFilterModel> variety(Context context) {
        int type = SeriesTypeEnum.Variety.getType();
        return rows(
                order(context, type),
                payType(context),
                style(context, type));
    }

    private static AllSeriesFilterModel area(Context context, int seriesType) {
        if (seriesType == SeriesTypeEnum.Anime.getType()) {
            return row(context, R.string.filter_area, R.drawable.ic_earth, "area", options(
                    option("全部地区", "-1"),
                    option("日本", "2"),
                    option("美国", "3"),
                    option("其他", "1,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,31,32,33,34,35,36,37,38,39,40,41,42,43,44,45,46,47,48,49,50,51,52,53,54,55,56,57,58,59,60,61,62,63,64,65,66,67,68,69,70")
            ));
        }
        if (seriesType == SeriesTypeEnum.Drama.getType()) {
            return row(context, R.string.filter_area, R.drawable.ic_earth, "area", options(
                    option("全部地区", "-1"),
                    option("中国", "1"),
                    option("日本", "2"),
                    option("美国", "3"),
                    option("英国", "4"),
                    option("泰国", "10"),
                    option("其他", "5,8,9,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,31,32,33,34,35,36,37,38,39,40,41,42,43,44,45,46,47,48,49,50,51,52,53,54,55,56,57,58,59,60,61,62,63,64,65,66,67,68,69,70")
            ));
        }
        return row(context, R.string.filter_area, R.drawable.ic_earth, "area", options(
                option("全部地区", "-1"),
                option("中国大陆", "1"),
                option("中国港台", "6,7"),
                option("美国", "3"),
                option("日本", "2"),
                option("韩国", "8"),
                option("法国", "9"),
                option("英国", "4"),
                option("德国", "15"),
                option("泰国", "10"),
                option("意大利", "35"),
                option("西班牙", "13"),
                option("其他", "5,11,12,14,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,31,32,33,34,36,37,38,39,40,41,42,43,44,45,46,47,48,49,50,51,52,53,54,55,56,57,58,59,60,61,62,63,64,65,66,67,68,69,70")
        ));
    }

    private static AllSeriesFilterModel order(Context context, int seriesType) {
        if (seriesType == SeriesTypeEnum.Anime.getType()
                || seriesType == SeriesTypeEnum.ChinaAnime.getType()) {
            return row(context, R.string.filter_order, R.drawable.ic_sort, "order", options(
                    option("追番人数", "3"),
                    option("最近更新", "0"),
                    option("最高评分", "4"),
                    option("播放数量", "2"),
                    option("开播时间", "5")
            ));
        }
        if (seriesType == SeriesTypeEnum.Variety.getType()) {
            return row(context, R.string.filter_order, R.drawable.ic_sort, "order", options(
                    option("播放数量", "2"),
                    option("最近更新", "0"),
                    option("最新上映", "6"),
                    option("最高评分", "4"),
                    option("弹幕数量", "1")
            ));
        }
        if (seriesType == SeriesTypeEnum.Movie.getType()) {
            return row(context, R.string.filter_order, R.drawable.ic_sort, "order", options(
                    option("播放数量", "2"),
                    option("最近更新", "0"),
                    option("最新上映", "6"),
                    option("最高评分", "4")
            ));
        }
        if (seriesType == SeriesTypeEnum.Drama.getType()) {
            return row(context, R.string.filter_order, R.drawable.ic_sort, "order", options(
                    option("播放数量", "2"),
                    option("最近更新", "0"),
                    option("弹幕数量", "1"),
                    option("追剧人数", "3"),
                    option("最高评分", "4")
            ));
        }
        if (seriesType == SeriesTypeEnum.Documentary.getType()) {
            return row(context, R.string.filter_order, R.drawable.ic_sort, "order", options(
                    option("播放数量", "2"),
                    option("最高评分", "4"),
                    option("最近更新", "0"),
                    option("最新上映", "6"),
                    option("弹幕数量", "1")
            ));
        }
        return row(context, R.string.filter_order, R.drawable.ic_sort, "order", options(
                option("综合排序", "-1")
        ));
    }

    private static AllSeriesFilterModel payType(Context context) {
        return row(context, R.string.filter_pay_type, R.drawable.ic_pay, "season_status", options(
                option("全部付费类型", "-1"),
                option("免费", "1"),
                option("付费", "2,6"),
                option("大会员", "4,6")
        ));
    }

    /** Release-date range row used by movie, drama and documentary. */
    private static AllSeriesFilterModel releaseYear(Context context) {
        return row(context, R.string.filter_year, R.drawable.ic_calendar, "release_date", options(
                option("全部年份", "-1"),
                option("2023", "[2023-01-01 00:00:00,2024-01-01 00:00:00)"),
                option("2022", "[2022-01-01 00:00:00,2023-01-01 00:00:00)"),
                option("2021", "[2021-01-01 00:00:00,2022-01-01 00:00:00)"),
                option("2020", "[2020-01-01 00:00:00,2021-01-01 00:00:00)"),
                option("2019", "[2019-01-01 00:00:00,2020-01-01 00:00:00)"),
                option("2018", "[2018-01-01 00:00:00,2019-01-01 00:00:00)"),
                option("2017", "[2017-01-01 00:00:00,2018-01-01 00:00:00)"),
                option("2016", "[2016-01-01 00:00:00,2017-01-01 00:00:00)"),
                option("2015-2010", "[2010-01-01 00:00:00,2016-01-01 00:00:00)"),
                option("2009-2005", "[2005-01-01 00:00:00,2010-01-01 00:00:00)"),
                option("2004-2000", "[2000-01-01 00:00:00,2005-01-01 00:00:00)"),
                option("90年代", "[1990-01-01 00:00:00,2000-01-01 00:00:00)"),
                option("80年代", "[1980-01-01 00:00:00,1990-01-01 00:00:00)"),
                option("更早", "[,1980-01-01 00:00:00)")
        ));
    }

    private static AllSeriesFilterModel status(Context context) {
        return row(context, R.string.filter_status, R.drawable.ic_status, "is_finish", options(
                option("全部状态", "-1"),
                option("完结", "1"),
                option("连载", "0")
        ));
    }

    private static AllSeriesFilterModel style(Context context, int seriesType) {
        if (seriesType == SeriesTypeEnum.Anime.getType()
                || seriesType == SeriesTypeEnum.ChinaAnime.getType()) {
            return row(context, R.string.filter_style, R.drawable.tab_dynamic, "style_id", options(
                    option("全部风格", "-1"),
                    option("原创", "10010"),
                    option("漫画改", "10011"),
                    option("小说改", "10012"),
                    option("游戏改", "10013"),
                    option("特摄", "10102"),
                    option("布袋戏", "10015"),
                    option("热血", "10016"),
                    option("穿越", "10017"),
                    option("奇幻", "10018"),
                    option("战斗", "10020"),
                    option("搞笑", "10021"),
                    option("日常", "10022"),
                    option("科幻", "10023"),
                    option("萌系", "10024"),
                    option("治愈", "10025"),
                    option("校园", "10026"),
                    option("少儿", "10027"),
                    option("泡面", "10028"),
                    option("恋爱", "10029"),
                    option("少女", "10030"),
                    option("魔法", "10031"),
                    option("冒险", "10032"),
                    option("历史", "10033"),
                    option("架空", "10034"),
                    option("机战", "10035"),
                    option("神魔", "10036"),
                    option("声控", "10037"),
                    option("运动", "10038"),
                    option("励志", "10039"),
                    option("音乐", "10040"),
                    option("推理", "10041"),
                    option("社团", "10042"),
                    option("智斗", "10043"),
                    option("催泪", "10044"),
                    option("美食", "10045"),
                    option("偶像", "10046"),
                    option("乙女", "10047"),
                    option("职场", "10048")
            ));
        }
        if (seriesType == SeriesTypeEnum.Drama.getType()) {
            return row(context, R.string.filter_style, R.drawable.tab_dynamic, "style_id", options(
                    option("全部风格", "-1"),
                    option("搞笑", "10021"),
                    option("奇幻", "10018"),
                    option("战争", "10058"),
                    option("武侠", "10078"),
                    option("青春", "10079"),
                    option("短剧", "10103"),
                    option("都市", "10080"),
                    option("古装", "10081"),
                    option("谍战", "10082"),
                    option("经典", "10083"),
                    option("情感", "10084"),
                    option("悬疑", "10057"),
                    option("励志", "10039"),
                    option("神话", "10085"),
                    option("穿越", "10017"),
                    option("年代", "10086"),
                    option("农村", "10087"),
                    option("刑侦", "10088"),
                    option("剧情", "10050"),
                    option("家庭", "10061"),
                    option("历史", "10033"),
                    option("军旅", "10089")
            ));
        }
        if (seriesType == SeriesTypeEnum.Movie.getType()) {
            return row(context, R.string.filter_style, R.drawable.tab_dynamic, "style_id", options(
                    option("全部风格", "-1"),
                    option("短片", "10104"),
                    option("剧情", "10050"),
                    option("喜剧", "10051"),
                    option("爱情", "10052"),
                    option("动作", "10053"),
                    option("恐怖", "10054"),
                    option("科幻", "10023"),
                    option("犯罪", "10055"),
                    option("惊悚", "10056"),
                    option("悬疑", "10057"),
                    option("奇幻", "10018"),
                    option("战争", "10058"),
                    option("动画", "10059"),
                    option("传记", "10060"),
                    option("家庭", "10061"),
                    option("歌舞", "10062"),
                    option("历史", "10033"),
                    option("冒险", "10032"),
                    option("纪实", "10063"),
                    option("灾难", "10064"),
                    option("灾难", "10064"),
                    option("漫画改", "10011"),
                    option("小说改", "10012")
            ));
        }
        if (seriesType == SeriesTypeEnum.Variety.getType()) {
            return row(context, R.string.filter_style, R.drawable.tab_dynamic, "style_id", options(
                    option("全部风格", "-1"),
                    option("音乐", "10040"),
                    option("访谈", "10090"),
                    option("脱口秀", "10091"),
                    option("真人秀", "10092"),
                    option("选秀", "10094"),
                    option("美食", "10045"),
                    option("旅游", "10095"),
                    option("晚会", "10098"),
                    option("演唱会", "10096"),
                    option("情感", "10084"),
                    option("喜剧", "10051"),
                    option("亲子", "10097"),
                    option("文化", "10100"),
                    option("职场", "10048"),
                    option("萌宠", "10069"),
                    option("养成", "10099")
            ));
        }
        if (seriesType == SeriesTypeEnum.Documentary.getType()) {
            return row(context, R.string.filter_style, R.drawable.tab_dynamic, "style_id", options(
                    option("全部风格", "-1"),
                    option("历史", "10033"),
                    option("美食", "10045"),
                    option("人文", "10065"),
                    option("科技", "10066"),
                    option("探险", "10067"),
                    option("宇宙", "10068"),
                    option("萌宠", "10069"),
                    option("社会", "10070"),
                    option("动物", "10071"),
                    option("自然", "10072"),
                    option("医疗", "10073"),
                    option("军事", "10074"),
                    option("灾难", "10064"),
                    option("罪案", "10075"),
                    option("神秘", "10076"),
                    option("旅行", "10077"),
                    option("运动", "10038"),
                    option("电影", "-10")
            ));
        }
        return row(context, R.string.filter_style, R.drawable.tab_dynamic, "style_id", options(
                option("全部风格", "-1")
        ));
    }

    /** Anime-only season version row (main run, movie, other). */
    private static AllSeriesFilterModel versionType(Context context) {
        return row(context, R.string.filter_type, R.drawable.tab_recommend, "season_version", options(
                option("全部类型", "-1"),
                option("正片", "1"),
                option("电影", "2"),
                option("其他", "3")
        ));
    }

    /** Anime-only calendar year row, stored as a plain year range. */
    private static AllSeriesFilterModel year(Context context) {
        return row(context, R.string.filter_year, R.drawable.ic_calendar, "year", options(
                option("全部年份", "-1"),
                option("2023", "[2023,2024)"),
                option("2022", "[2022,2023)"),
                option("2021", "[2021,2022)"),
                option("2020", "[2020,2021)"),
                option("2019", "[2019,2020)"),
                option("2018", "[2018,2019)"),
                option("2017", "[2017,2018)"),
                option("2016", "[2016,2017)"),
                option("2015", "[2015,2016)"),
                option("2014-2010", "[2010,2015)"),
                option("2009-2005", "[2005,2010)"),
                option("2004-2000", "[2000,2005)"),
                option("90年代", "[1990,2000)"),
                option("80年代", "[1980,1990)"),
                option("更早", "[,1980)")
        ));
    }

    /** Anime-only spoken-language row. */
    private static AllSeriesFilterModel spokenLanguage(Context context) {
        return row(context, R.string.filter_spoken, R.drawable.ic_voice, "spoken_language_type", options(
                option("全部配音", "-1"),
                option("原声", "1"),
                option("中文配音", "2")
        ));
    }

    /** Anime-only quarterly season row. */
    private static AllSeriesFilterModel seasonMonth(Context context) {
        return row(context, R.string.filter_season, R.drawable.ic_flower, "season_month", options(
                option("全部季度", "-1"),
                option("一月", "1"),
                option("四月", "4"),
                option("七月", "7"),
                option("十月", "10")
        ));
    }

    /** Documentary-only producer row. */
    private static AllSeriesFilterModel producer(Context context) {
        return row(context, R.string.filter_publish, R.drawable.ic_publish, "producer_id", options(
                option("全部出品", "-1"),
                option("央视", "4"),
                option("BBC", "1"),
                option("探索频道", "7"),
                option("国家地理", "14"),
                option("NHK", "2"),
                option("历史频道", "6"),
                option("卫视", "8"),
                option("自制", "9"),
                option("ITV", "5"),
                option("SKY", "3"),
                option("ZDF", "10"),
                option("合作机构", "11"),
                option("国内其他", "12"),
                option("国外其他", "13")
        ));
    }

    private static AllSeriesFilterModel row(Context context, int titleResId, int iconResId,
                                            String key, List<AllSeriesFilterOption> options) {
        AllSeriesFilterModel row = new AllSeriesFilterModel();
        row.setTitle(context.getString(titleResId));
        row.setIconResourceId(iconResId);
        row.setKey(key);
        row.setOptions(options);
        return row;
    }

    private static List<AllSeriesFilterModel> rows(AllSeriesFilterModel... rows) {
        return new ArrayList<>(Arrays.asList(rows));
    }

    private static List<AllSeriesFilterOption> options(AllSeriesFilterOption... options) {
        return new ArrayList<>(Arrays.asList(options));
    }

    private static AllSeriesFilterOption option(String title, String value) {
        AllSeriesFilterOption option = new AllSeriesFilterOption();
        option.setTitle(title);
        option.setValue(value);
        return option;
    }
}
