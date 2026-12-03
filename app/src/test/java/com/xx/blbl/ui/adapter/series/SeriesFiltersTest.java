package com.xx.blbl.ui.adapter.series;

import android.app.Application;
import com.xx.blbl.R;
import com.xx.blbl.model.series.AllSeriesFilterModel;
import com.xx.blbl.model.series.AllSeriesFilterOption;
import com.xx.blbl.model.series.SeriesTypeEnum;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

/**
 * Freezes the filter bar the detail page builds for every series type.
 *
 * <p>The expected rows, keys, resource ids and option lists come from the
 * shipped decompiled detail page, not from {@link SeriesFilters} itself, so a
 * change in the ordering, a dropped option or an edited label fails here.</p>
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class SeriesFiltersTest {
    @Test public void animeBarMatchesTheReference() {
        Application context = RuntimeEnvironment.getApplication();
        List<AllSeriesFilterModel> rows = SeriesFilters.forType(context, SeriesTypeEnum.Anime.getType());
        assertEquals(9, rows.size());
        assertRow(rows.get(0), context, "order", R.string.filter_order, R.drawable.ic_sort,
                "追番人数|3", "最近更新|0", "最高评分|4", "播放数量|2", "开播时间|5");
        assertRow(rows.get(1), context, "season_version", R.string.filter_type, R.drawable.tab_recommend,
                "全部类型|-1", "正片|1", "电影|2", "其他|3");
        assertRow(rows.get(2), context, "spoken_language_type", R.string.filter_spoken, R.drawable.ic_voice,
                "全部配音|-1", "原声|1", "中文配音|2");
        assertRow(rows.get(3), context, "area", R.string.filter_area, R.drawable.ic_earth,
                "全部地区|-1", "日本|2", "美国|3",
                "其他|1,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,31,32,33,34,35,36,37,38,39,40,41,42,43,44,45,46,47,48,49,50,51,52,53,54,55,56,57,58,59,60,61,62,63,64,65,66,67,68,69,70");
        assertRow(rows.get(4), context, "is_finish", R.string.filter_status, R.drawable.ic_status,
                "全部状态|-1", "完结|1", "连载|0");
        assertRow(rows.get(5), context, "season_status", R.string.filter_pay_type, R.drawable.ic_pay,
                "全部付费类型|-1", "免费|1", "付费|2,6", "大会员|4,6");
        assertRow(rows.get(6), context, "season_month", R.string.filter_season, R.drawable.ic_flower,
                "全部季度|-1", "一月|1", "四月|4", "七月|7", "十月|10");
        assertRow(rows.get(7), context, "year", R.string.filter_year, R.drawable.ic_calendar,
                "全部年份|-1", "2023|[2023,2024)", "2022|[2022,2023)", "2021|[2021,2022)",
                "2020|[2020,2021)", "2019|[2019,2020)", "2018|[2018,2019)", "2017|[2017,2018)",
                "2016|[2016,2017)", "2015|[2015,2016)", "2014-2010|[2010,2015)",
                "2009-2005|[2005,2010)", "2004-2000|[2000,2005)", "90年代|[1990,2000)",
                "80年代|[1980,1990)", "更早|[,1980)");
        assertRow(rows.get(8), context, "style_id", R.string.filter_style, R.drawable.tab_dynamic,
                "全部风格|-1", "原创|10010", "漫画改|10011", "小说改|10012", "游戏改|10013", "特摄|10102", "布袋戏|10015",
                "热血|10016", "穿越|10017", "奇幻|10018", "战斗|10020", "搞笑|10021", "日常|10022", "科幻|10023",
                "萌系|10024", "治愈|10025", "校园|10026", "少儿|10027", "泡面|10028", "恋爱|10029", "少女|10030",
                "魔法|10031", "冒险|10032", "历史|10033", "架空|10034", "机战|10035", "神魔|10036", "声控|10037",
                "运动|10038", "励志|10039", "音乐|10040", "推理|10041", "社团|10042", "智斗|10043", "催泪|10044",
                "美食|10045", "偶像|10046", "乙女|10047", "职场|10048");
    }

    @Test public void chinaAnimeBarMatchesTheReference() {
        Application context = RuntimeEnvironment.getApplication();
        List<AllSeriesFilterModel> rows = SeriesFilters.forType(context, SeriesTypeEnum.ChinaAnime.getType());
        assertEquals(6, rows.size());
        assertRow(rows.get(0), context, "order", R.string.filter_order, R.drawable.ic_sort,
                "追番人数|3", "最近更新|0", "最高评分|4", "播放数量|2", "开播时间|5");
        assertRow(rows.get(1), context, "season_version", R.string.filter_type, R.drawable.tab_recommend,
                "全部类型|-1", "正片|1", "电影|2", "其他|3");
        assertRow(rows.get(2), context, "is_finish", R.string.filter_status, R.drawable.ic_status,
                "全部状态|-1", "完结|1", "连载|0");
        assertRow(rows.get(3), context, "season_status", R.string.filter_pay_type, R.drawable.ic_pay,
                "全部付费类型|-1", "免费|1", "付费|2,6", "大会员|4,6");
        assertRow(rows.get(4), context, "year", R.string.filter_year, R.drawable.ic_calendar,
                "全部年份|-1", "2023|[2023,2024)", "2022|[2022,2023)", "2021|[2021,2022)",
                "2020|[2020,2021)", "2019|[2019,2020)", "2018|[2018,2019)", "2017|[2017,2018)",
                "2016|[2016,2017)", "2015|[2015,2016)", "2014-2010|[2010,2015)",
                "2009-2005|[2005,2010)", "2004-2000|[2000,2005)", "90年代|[1990,2000)",
                "80年代|[1980,1990)", "更早|[,1980)");
        assertRow(rows.get(5), context, "style_id", R.string.filter_style, R.drawable.tab_dynamic,
                "全部风格|-1", "原创|10010", "漫画改|10011", "小说改|10012", "游戏改|10013", "特摄|10102", "布袋戏|10015",
                "热血|10016", "穿越|10017", "奇幻|10018", "战斗|10020", "搞笑|10021", "日常|10022", "科幻|10023",
                "萌系|10024", "治愈|10025", "校园|10026", "少儿|10027", "泡面|10028", "恋爱|10029", "少女|10030",
                "魔法|10031", "冒险|10032", "历史|10033", "架空|10034", "机战|10035", "神魔|10036", "声控|10037",
                "运动|10038", "励志|10039", "音乐|10040", "推理|10041", "社团|10042", "智斗|10043", "催泪|10044",
                "美食|10045", "偶像|10046", "乙女|10047", "职场|10048");
    }

    @Test public void movieBarMatchesTheReference() {
        Application context = RuntimeEnvironment.getApplication();
        List<AllSeriesFilterModel> rows = SeriesFilters.forType(context, SeriesTypeEnum.Movie.getType());
        assertEquals(5, rows.size());
        assertRow(rows.get(0), context, "order", R.string.filter_order, R.drawable.ic_sort,
                "播放数量|2", "最近更新|0", "最新上映|6", "最高评分|4");
        assertRow(rows.get(1), context, "area", R.string.filter_area, R.drawable.ic_earth,
                "全部地区|-1", "中国大陆|1", "中国港台|6,7", "美国|3", "日本|2", "韩国|8", "法国|9", "英国|4", "德国|15",
                "泰国|10", "意大利|35", "西班牙|13",
                "其他|5,11,12,14,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,31,32,33,34,36,37,38,39,40,41,42,43,44,45,46,47,48,49,50,51,52,53,54,55,56,57,58,59,60,61,62,63,64,65,66,67,68,69,70");
        assertRow(rows.get(2), context, "style_id", R.string.filter_style, R.drawable.tab_dynamic,
                "全部风格|-1", "短片|10104", "剧情|10050", "喜剧|10051", "爱情|10052", "动作|10053", "恐怖|10054",
                "科幻|10023", "犯罪|10055", "惊悚|10056", "悬疑|10057", "奇幻|10018", "战争|10058", "动画|10059",
                "传记|10060", "家庭|10061", "歌舞|10062", "历史|10033", "冒险|10032", "纪实|10063", "灾难|10064",
                "灾难|10064", "漫画改|10011", "小说改|10012");
        assertRow(rows.get(3), context, "release_date", R.string.filter_year, R.drawable.ic_calendar,
                "全部年份|-1", "2023|[2023-01-01 00:00:00,2024-01-01 00:00:00)",
                "2022|[2022-01-01 00:00:00,2023-01-01 00:00:00)",
                "2021|[2021-01-01 00:00:00,2022-01-01 00:00:00)",
                "2020|[2020-01-01 00:00:00,2021-01-01 00:00:00)",
                "2019|[2019-01-01 00:00:00,2020-01-01 00:00:00)",
                "2018|[2018-01-01 00:00:00,2019-01-01 00:00:00)",
                "2017|[2017-01-01 00:00:00,2018-01-01 00:00:00)",
                "2016|[2016-01-01 00:00:00,2017-01-01 00:00:00)",
                "2015-2010|[2010-01-01 00:00:00,2016-01-01 00:00:00)",
                "2009-2005|[2005-01-01 00:00:00,2010-01-01 00:00:00)",
                "2004-2000|[2000-01-01 00:00:00,2005-01-01 00:00:00)",
                "90年代|[1990-01-01 00:00:00,2000-01-01 00:00:00)",
                "80年代|[1980-01-01 00:00:00,1990-01-01 00:00:00)", "更早|[,1980-01-01 00:00:00)");
        assertRow(rows.get(4), context, "season_status", R.string.filter_pay_type, R.drawable.ic_pay,
                "全部付费类型|-1", "免费|1", "付费|2,6", "大会员|4,6");
    }

    @Test public void dramaBarMatchesTheReference() {
        Application context = RuntimeEnvironment.getApplication();
        List<AllSeriesFilterModel> rows = SeriesFilters.forType(context, SeriesTypeEnum.Drama.getType());
        assertEquals(5, rows.size());
        assertRow(rows.get(0), context, "order", R.string.filter_order, R.drawable.ic_sort,
                "播放数量|2", "最近更新|0", "弹幕数量|1", "追剧人数|3", "最高评分|4");
        assertRow(rows.get(1), context, "area", R.string.filter_area, R.drawable.ic_earth,
                "全部地区|-1", "中国|1", "日本|2", "美国|3", "英国|4", "泰国|10",
                "其他|5,8,9,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,31,32,33,34,35,36,37,38,39,40,41,42,43,44,45,46,47,48,49,50,51,52,53,54,55,56,57,58,59,60,61,62,63,64,65,66,67,68,69,70");
        assertRow(rows.get(2), context, "style_id", R.string.filter_style, R.drawable.tab_dynamic,
                "全部风格|-1", "搞笑|10021", "奇幻|10018", "战争|10058", "武侠|10078", "青春|10079", "短剧|10103",
                "都市|10080", "古装|10081", "谍战|10082", "经典|10083", "情感|10084", "悬疑|10057", "励志|10039",
                "神话|10085", "穿越|10017", "年代|10086", "农村|10087", "刑侦|10088", "剧情|10050", "家庭|10061",
                "历史|10033", "军旅|10089");
        assertRow(rows.get(3), context, "release_date", R.string.filter_year, R.drawable.ic_calendar,
                "全部年份|-1", "2023|[2023-01-01 00:00:00,2024-01-01 00:00:00)",
                "2022|[2022-01-01 00:00:00,2023-01-01 00:00:00)",
                "2021|[2021-01-01 00:00:00,2022-01-01 00:00:00)",
                "2020|[2020-01-01 00:00:00,2021-01-01 00:00:00)",
                "2019|[2019-01-01 00:00:00,2020-01-01 00:00:00)",
                "2018|[2018-01-01 00:00:00,2019-01-01 00:00:00)",
                "2017|[2017-01-01 00:00:00,2018-01-01 00:00:00)",
                "2016|[2016-01-01 00:00:00,2017-01-01 00:00:00)",
                "2015-2010|[2010-01-01 00:00:00,2016-01-01 00:00:00)",
                "2009-2005|[2005-01-01 00:00:00,2010-01-01 00:00:00)",
                "2004-2000|[2000-01-01 00:00:00,2005-01-01 00:00:00)",
                "90年代|[1990-01-01 00:00:00,2000-01-01 00:00:00)",
                "80年代|[1980-01-01 00:00:00,1990-01-01 00:00:00)", "更早|[,1980-01-01 00:00:00)");
        assertRow(rows.get(4), context, "season_status", R.string.filter_pay_type, R.drawable.ic_pay,
                "全部付费类型|-1", "免费|1", "付费|2,6", "大会员|4,6");
    }

    @Test public void documentaryBarMatchesTheReference() {
        Application context = RuntimeEnvironment.getApplication();
        List<AllSeriesFilterModel> rows = SeriesFilters.forType(context, SeriesTypeEnum.Documentary.getType());
        assertEquals(5, rows.size());
        assertRow(rows.get(0), context, "order", R.string.filter_order, R.drawable.ic_sort,
                "播放数量|2", "最高评分|4", "最近更新|0", "最新上映|6", "弹幕数量|1");
        assertRow(rows.get(1), context, "style_id", R.string.filter_style, R.drawable.tab_dynamic,
                "全部风格|-1", "历史|10033", "美食|10045", "人文|10065", "科技|10066", "探险|10067", "宇宙|10068",
                "萌宠|10069", "社会|10070", "动物|10071", "自然|10072", "医疗|10073", "军事|10074", "灾难|10064",
                "罪案|10075", "神秘|10076", "旅行|10077", "运动|10038", "电影|-10");
        assertRow(rows.get(2), context, "producer_id", R.string.filter_publish, R.drawable.ic_publish,
                "全部出品|-1", "央视|4", "BBC|1", "探索频道|7", "国家地理|14", "NHK|2", "历史频道|6", "卫视|8", "自制|9",
                "ITV|5", "SKY|3", "ZDF|10", "合作机构|11", "国内其他|12", "国外其他|13");
        assertRow(rows.get(3), context, "release_date", R.string.filter_year, R.drawable.ic_calendar,
                "全部年份|-1", "2023|[2023-01-01 00:00:00,2024-01-01 00:00:00)",
                "2022|[2022-01-01 00:00:00,2023-01-01 00:00:00)",
                "2021|[2021-01-01 00:00:00,2022-01-01 00:00:00)",
                "2020|[2020-01-01 00:00:00,2021-01-01 00:00:00)",
                "2019|[2019-01-01 00:00:00,2020-01-01 00:00:00)",
                "2018|[2018-01-01 00:00:00,2019-01-01 00:00:00)",
                "2017|[2017-01-01 00:00:00,2018-01-01 00:00:00)",
                "2016|[2016-01-01 00:00:00,2017-01-01 00:00:00)",
                "2015-2010|[2010-01-01 00:00:00,2016-01-01 00:00:00)",
                "2009-2005|[2005-01-01 00:00:00,2010-01-01 00:00:00)",
                "2004-2000|[2000-01-01 00:00:00,2005-01-01 00:00:00)",
                "90年代|[1990-01-01 00:00:00,2000-01-01 00:00:00)",
                "80年代|[1980-01-01 00:00:00,1990-01-01 00:00:00)", "更早|[,1980-01-01 00:00:00)");
        assertRow(rows.get(4), context, "season_status", R.string.filter_pay_type, R.drawable.ic_pay,
                "全部付费类型|-1", "免费|1", "付费|2,6", "大会员|4,6");
    }

    @Test public void varietyBarMatchesTheReference() {
        Application context = RuntimeEnvironment.getApplication();
        List<AllSeriesFilterModel> rows = SeriesFilters.forType(context, SeriesTypeEnum.Variety.getType());
        assertEquals(3, rows.size());
        assertRow(rows.get(0), context, "order", R.string.filter_order, R.drawable.ic_sort,
                "播放数量|2", "最近更新|0", "最新上映|6", "最高评分|4", "弹幕数量|1");
        assertRow(rows.get(1), context, "season_status", R.string.filter_pay_type, R.drawable.ic_pay,
                "全部付费类型|-1", "免费|1", "付费|2,6", "大会员|4,6");
        assertRow(rows.get(2), context, "style_id", R.string.filter_style, R.drawable.tab_dynamic,
                "全部风格|-1", "音乐|10040", "访谈|10090", "脱口秀|10091", "真人秀|10092", "选秀|10094", "美食|10045",
                "旅游|10095", "晚会|10098", "演唱会|10096", "情感|10084", "喜剧|10051", "亲子|10097", "文化|10100",
                "职场|10048", "萌宠|10069", "养成|10099");
    }

    @Test public void unknownTypeHasNoFilterBar() {
        Application context = RuntimeEnvironment.getApplication();
        assertEquals(0, SeriesFilters.forType(context, 0).size());
        assertEquals(0, SeriesFilters.forType(context, 999).size());
    }

    private static void assertRow(AllSeriesFilterModel row, Application context, String key,
                                  int titleResId, int iconResId, String... options) {
        assertEquals(key, row.getKey());
        assertEquals(context.getString(titleResId), row.getTitle());
        assertEquals(iconResId, row.getIconResourceId());
        assertEquals("a fresh bar keeps the first option selected", 0, row.getCurrentSelect());
        List<AllSeriesFilterOption> actual = row.getOptions();
        assertNotNull(actual);
        assertEquals(options.length, actual.size());
        for (int i = 0; i < options.length; i++) {
            int separator = options[i].indexOf('|');
            assertEquals("title of " + key + " option " + i,
                    options[i].substring(0, separator), actual.get(i).getTitle());
            assertEquals("value of " + key + " option " + i,
                    options[i].substring(separator + 1), actual.get(i).getValue());
        }
    }
}
