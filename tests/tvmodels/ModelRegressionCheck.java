import com.google.gson.Gson;
import com.xx.blbl.model.SettingModel;
import com.xx.blbl.model.StartPageEnum;
import com.xx.blbl.model.common.CheckGiveCoinModel;
import com.xx.blbl.model.live.LiveRoomWrapper;
import com.xx.blbl.model.player.DashMediaModel;
import com.xx.blbl.model.video.quality.VideoQuality;
import com.xx.blbl.ui.adapter.search.SearchLiveWatchedStat;
import java.util.Arrays;
import java.util.List;

/**
 * Behavioural regression checks for the de-obfuscated TV domain models.
 *
 * <p>This lives outside the application source set. It is compiled together with
 * the model sources by {@code test_model_regression.py}, so an R8 reference that
 * survives in a model shows up as a compile failure (RED) before any assertion
 * runs.</p>
 */
public final class ModelRegressionCheck {

    private static final Gson GSON = new Gson();

    private static int checks;

    private ModelRegressionCheck() {
    }

    public static void main(String[] args) {
        gsonUsesWireFieldNames();
        playableUrlsKeepFastHostsLast();
        hevcDetectionIsCaseInsensitive();
        toStringMatchesOriginalShape();
        enumEntriesMirrorValues();
        kotlinNullContractsStillThrow();
        System.out.println("OK " + checks + " checks");
    }

    /** a4.b was the R8-renamed Gson SerializedName annotation. */
    private static void gsonUsesWireFieldNames() {
        DashMediaModel dash = GSON.fromJson(dashJson(), DashMediaModel.class);
        check(dash.getId() == 7, "id mapped");
        check("https://base.example/a.m3u8".equals(dash.getBase_url()), "base_url mapped");
        check(dash.getBackup_url().size() == 3, "backup_url mapped");
        check(dash.getSegment_base() != null
                && "0-100".equals(dash.getSegment_base().getInitialization()), "segment_base mapped");
        check("hev1.1.6.L120".equals(dash.getCodecs()), "codecs mapped");
        check("AAA".equals(dash.getWidevine_pssh()), "widevine_pssh mapped");

        String json = GSON.toJson(dash);
        check(json.contains("\"base_url\":\"https://base.example/a.m3u8\""), "base_url serialized");
        check(json.contains("\"backup_url\":["), "backup_url serialized");
        check(json.contains("\"segment_base\":{\"initialization\":\"0-100\""), "segment_base serialized");
        check(!json.contains("baseUrl"), "no camelCase leakage");

        SearchLiveWatchedStat stat =
                GSON.fromJson("{\"num\":42,\"text_small\":\"12.3万\"}", SearchLiveWatchedStat.class);
        check(stat.getNum() == 42L, "num mapped");
        check("12.3万".equals(stat.getText_small()), "text_small mapped");
        check(GSON.toJson(stat).contains("\"text_small\":\"12.3万\""), "text_small serialized");
    }

    /** C5.j + kotlin.collections.q.H sorted CDN hosts to the end, stably. */
    private static void playableUrlsKeepFastHostsLast() {
        DashMediaModel dash = GSON.fromJson(dashJson(), DashMediaModel.class);
        List<String> urls = dash.playableURLs();
        List<String> expected = Arrays.asList(
                "https://base.example/a.m3u8",
                "https://other.example/b.m3u8",
                "https://szbdyd.com/1",
                "https://mcdn.bilivideo.xx/2");
        check(expected.equals(urls), "playableURLs order=" + urls);

        DashMediaModel single = new DashMediaModel();
        single.setBase_url("https://only.example/a.m3u8");
        check(single.playableURLs().size() == 1, "single URL untouched");

        DashMediaModel withNullBackup = new DashMediaModel();
        withNullBackup.setBase_url("https://only.example/a.m3u8");
        withNullBackup.setBackup_url(null);
        check(withNullBackup.playableURLs().equals(Arrays.asList("https://only.example/a.m3u8")),
                "null backup_url tolerated");
    }

    /** kotlin.text.x.u(codecs, prefix, ignoreCase = true). */
    private static void hevcDetectionIsCaseInsensitive() {
        DashMediaModel dash = new DashMediaModel();
        dash.setCodecs("hev1.1.6.L120");
        check(dash.isHevc(), "hev1");
        dash.setCodecs("HVC1.2.4");
        check(dash.isHevc(), "HVC1");
        dash.setCodecs("avc1.640028");
        check(!dash.isHevc(), "avc1");
    }

    /** The androidx...a.r/t/u helpers were StringBuilder append chains. */
    private static void toStringMatchesOriginalShape() {
        DashMediaModel dash = GSON.fromJson(dashJson(), DashMediaModel.class);
        String expected = "DashMediaModel(id=7, base_url='https://base.example/a.m3u8', "
                + "backup_url=[https://szbdyd.com/1, https://mcdn.bilivideo.xx/2, https://other.example/b.m3u8], "
                + "bandwidth=100, mime_type='video/mp4', codecs='hev1.1.6.L120', width=1920, height=1080, "
                + "frame_rate='60', sar='1:1', start_with_sap=1, "
                + "segment_base=DashSegmentBaseModel(initialization='0-100', index_range='101-200'), "
                + "codecid=12, widevine_pssh='AAA')";
        check(expected.equals(dash.toString()), "DashMediaModel.toString=" + dash);

        CheckGiveCoinModel coin = new CheckGiveCoinModel();
        coin.setMultiply(2);
        check("CheckGiveCoinModel(multiply=2)".equals(coin.toString()), "int concat");

        SearchLiveWatchedStat stat = new SearchLiveWatchedStat();
        stat.setNum(42L);
        stat.setText_small("12.3万");
        check("SearchLiveWatchedStat(num=42, text_small='12.3万')".equals(stat.toString()),
                "string concat=" + stat);

        LiveRoomWrapper wrapper = new LiveRoomWrapper();
        wrapper.setList(Arrays.asList());
        check("LiveRoomWrapper(module_info=null, room_list=[])".equals(wrapper.toString()),
                "list concat=" + wrapper);
    }

    /** S5.a / Z4.d were Kotlin's EnumEntries and its factory. */
    private static void enumEntriesMirrorValues() {
        List<VideoQuality> entries = VideoQuality.getEntries();
        check(entries.equals(Arrays.asList(VideoQuality.values())), "VideoQuality entries");
        check(entries.size() == VideoQuality.values().length, "VideoQuality size");
        check(entries.get(VideoQuality.Q8K.ordinal()) == VideoQuality.Q8K, "indexed access");
        check(entries.contains(VideoQuality.HDR) && entries.indexOf(VideoQuality.HDR) == VideoQuality.HDR.ordinal(),
                "contains/indexOf");
        check(VideoQuality.Q8K.getCode() == 127, "Q8K code was ModuleDescriptor.MODULE_VERSION");
        try {
            entries.add(VideoQuality.Q8K);
            fail("EnumEntries must be read-only");
        } catch (UnsupportedOperationException expected) {
            checks++;
        }

        List<StartPageEnum> pages = StartPageEnum.getEntries();
        check(pages.equals(Arrays.asList(StartPageEnum.values())), "StartPageEnum entries");
        check(StartPageEnum.Hot.getOrder() == 1 && "热门".equals(StartPageEnum.Hot.getShowName()),
                "StartPageEnum payload");
    }

    /** kotlin.jvm.internal.f.e was a fail-fast non-null parameter check. */
    private static void kotlinNullContractsStillThrow() {
        expectNpe(() -> new SettingModel(null, "info"), "constructor title");
        expectNpe(() -> new SettingModel("title", null), "constructor info");
        expectNpe(() -> new SettingModel().setTitle(null), "setter title");
        expectNpe(() -> new DashMediaModel().setBase_url(null), "DashMediaModel.setBase_url");
        expectNpe(() -> new DashMediaModel().setCodecs(null), "DashMediaModel.setCodecs");
        expectNpe(() -> new SearchLiveWatchedStat().setText_small(null), "setText_small");
    }

    private static String dashJson() {
        return "{"
                + "\"id\":7,"
                + "\"base_url\":\"https://base.example/a.m3u8\","
                + "\"backup_url\":[\"https://szbdyd.com/1\",\"https://mcdn.bilivideo.xx/2\","
                + "\"https://other.example/b.m3u8\"],"
                + "\"bandwidth\":100,"
                + "\"mime_type\":\"video/mp4\","
                + "\"codecs\":\"hev1.1.6.L120\","
                + "\"width\":1920,"
                + "\"height\":1080,"
                + "\"frame_rate\":\"60\","
                + "\"sar\":\"1:1\","
                + "\"start_with_sap\":1,"
                + "\"segment_base\":{\"initialization\":\"0-100\",\"index_range\":\"101-200\"},"
                + "\"codecid\":12,"
                + "\"widevine_pssh\":\"AAA\""
                + "}";
    }

    private static void expectNpe(Runnable action, String label) {
        try {
            action.run();
            fail("expected NullPointerException for " + label);
        } catch (NullPointerException expected) {
            checks++;
        }
    }

    private static void check(boolean condition, String label) {
        if (!condition) {
            fail(label);
        }
        checks++;
    }

    private static void fail(String message) {
        System.err.println("FAIL: " + message);
        System.exit(1);
    }
}
