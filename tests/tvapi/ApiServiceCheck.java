import com.xx.blbl.network.ApiService;
import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Converter;
import retrofit2.Retrofit;
import retrofit2.http.Body;
import retrofit2.http.Url;

/**
 * Offline contract check for the ported ApiService.
 *
 * Every method is resolved through a real Retrofit instance and a real OkHttp
 * client, but the resulting Call is never executed: only the Request that
 * Retrofit builds (method, URL, query names, body) is inspected. Nothing is sent.
 */
public final class ApiServiceCheck {
    private static final String BASE = "https://api.bilibili.com/";
    private static final String PROBE_URL = "https://probe.invalid/url-target";
    private static final String BODY_TEXT = "probe-body";
    private static int checks;

    public static void main(String[] args) throws Exception {
        OkHttpClient client = new OkHttpClient();
        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(BASE)
                .client(client)
                .addConverterFactory(new Converter.Factory() {
                    @Override
                    public Converter<okhttp3.ResponseBody, ?> responseBodyConverter(
                            java.lang.reflect.Type type, Annotation[] annotations, Retrofit r) {
                        return new Converter<okhttp3.ResponseBody, Object>() {
                            @Override
                            public Object convert(okhttp3.ResponseBody value) {
                                return null;
                            }
                        };
                    }
                })
                .build();
        ApiService api = retrofit.create(ApiService.class);

        Set<String> declared = new HashSet<>();
        for (Method m : ApiService.class.getDeclaredMethods()) {
            if (!declared.add(m.getName())) throw new AssertionError("duplicate method " + m.getName());
        }
        eq(81, declared.size(), "declared method count");
        Set<String> covered = new HashSet<>();

        covered.add("cancelFollowSeries");
        check(api, "cancelFollowSeries", "POST", "pgc/web/follow/del", null, true);
        covered.add("checkSeriesUserStat");
        check(api, "checkSeriesUserStat", "GET", "pgc/view/web/season/user/status", new String[]{"season_id=7", "ep_id=7", "ts=7"}, false);
        covered.add("checkSignInResult");
        check(api, "checkSignInResult", "GET", "", new String[]{"qrcode_key=probe"}, false);
        covered.add("checkUserRelation");
        check(api, "checkUserRelation", "GET", "x/relation", new String[]{"fid=probe"}, false);
        covered.add("collection");
        check(api, "collection", "POST", "x/v3/fav/resource/deal", null, true);
        covered.add("followSeries");
        check(api, "followSeries", "POST", "pgc/web/follow/add", null, true);
        covered.add("getAllDynamic");
        check(api, "getAllDynamic", "GET", "x/polymer/web-dynamic/desktop/v1/feed/video", new String[]{"offset=7", "page=7"}, false);
        covered.add("getDynamicFeedAll");
        check(api, "getDynamicFeedAll", "GET", "x/polymer/web-dynamic/v1/feed/all?features=itemOpusStyle", new String[]{"type=probe", "offset=probe", "page=7"}, false);
        covered.add("getVideoCommentsWbi");
        check(api, "getVideoCommentsWbi", "GET", "x/v2/reply/wbi/main", new String[]{"probe=1"}, false);
        covered.add("getVideoCommentReplies");
        check(api, "getVideoCommentReplies", "GET", "x/v2/reply/reply", new String[]{"type=7", "oid=7", "root=probe", "pn=7", "ps=7"}, false);
        covered.add("getAiConclusionWbi");
        check(api, "getAiConclusionWbi", "GET", "x/web-interface/view/conclusion/get", new String[]{"probe=1"}, false);
        covered.add("getAllSeries");
        check(api, "getAllSeries", "GET", "pgc/season/index/result", new String[]{"probe=1"}, false);
        covered.add("getAnimations");
        check(api, "getAnimations", "GET", "pgc/page/pc/bangumi/tab", new String[]{"is_refresh=7", "cursor=7"}, false);
        covered.add("getBiliTicket");
        check(api, "getBiliTicket", "POST", "bapis/bilibili.api.ticket.v1.Ticket/GenWebTicket", new String[]{"key_id=probe", "hexsign=probe", "context[ts]=7", "csrf=probe"}, false);
        covered.add("getCaptcha");
        check(api, "getCaptcha", "GET", "", new String[]{"source=probe"}, false);
        covered.add("getCinema");
        check(api, "getCinema", "GET", "pgc/page/pc/cinema/tab", new String[]{"is_refresh=7", "cursor=7"}, false);
        covered.add("getDanmaku");
        check(api, "getDanmaku", "GET", "x/v1/dm/list.so", new String[]{"oid=7"}, false);
        covered.add("getFavoriteDetail");
        check(api, "getFavoriteDetail", "GET", "x/v3/fav/folder/info", new String[]{"media_id=7"}, false);
        covered.add("getFavoriteFolderDetail");
        check(api, "getFavoriteFolderDetail", "GET", "x/v3/fav/resource/list", new String[]{"media_id=7", "pn=7", "ps=7", "order=probe", "type=7", "platform=probe", "jsonp=probe"}, false);
        covered.add("getFavoritesFolder");
        check(api, "getFavoritesFolder", "GET", "x/v3/fav/folder/created/list-all", new String[]{"up_mid=7", "type=7"}, false);
        covered.add("getFollower");
        check(api, "getFollower", "GET", "x/relation/followers", new String[]{"vmid=probe", "pn=7", "ps=7"}, false);
        covered.add("getFollowing");
        check(api, "getFollowing", "GET", "x/relation/followings", new String[]{"vmid=probe", "pn=7", "ps=7"}, false);
        covered.add("getHistory");
        check(api, "getHistory", "GET", "x/web-interface/history/cursor", new String[]{"view_at=7", "ps=7"}, false);
        covered.add("getHotList");
        check(api, "getHotList", "GET", "x/web-interface/popular", new String[]{"pn=7", "ps=7"}, false);
        covered.add("getInteractionVideoInfo");
        check(api, "getInteractionVideoInfo", "GET", "x/stein/edgeinfo_v2", new String[]{"aid=7", "bvid=probe", "graph_version=probe", "edge_id=7"}, false);
        covered.add("getLaterWatch");
        check(api, "getLaterWatch", "GET", "x/v2/history/toview", null, false);
        covered.add("getLiveArea");
        check(api, "getLiveArea", "GET", "", null, false);
        covered.add("getLiveCategoryDetailList");
        check(api, "getLiveCategoryDetailList", "GET", "", new String[]{"platform=probe", "parent_area_id=7", "area_id=7", "page=7"}, false);
        covered.add("getLiveChatRoomUrlWithWbi");
        check(api, "getLiveChatRoomUrlWithWbi", "GET", "https://api.live.bilibili.com/xlive/web-room/v1/index/getDanmuInfo", new String[]{"probe=1"}, false);
        covered.add("getLiveList");
        check(api, "getLiveList", "GET", "", new String[]{"platform=probe"}, false);
        covered.add("getLivePlayInfo");
        check(api, "getLivePlayInfo", "GET", "", new String[]{"cid=7", "platform=probe", "quality=7"}, false);
        covered.add("getLiveRoomPlayInfoV2");
        check(api, "getLiveRoomPlayInfoV2", "GET", "", new String[]{"room_id=7", "qn=7", "platform=probe", "protocol=probe", "format=probe", "codec=probe", "ptype=7"}, false);
        covered.add("getLiveFollowing");
        check(api, "getLiveFollowing", "GET", "", new String[]{"page=7", "page_size=7", "ignoreRecord=7", "hit_ab=true"}, false);
        covered.add("getMainPage");
        check(api, "getMainPage", "GET", "", null, false);
        covered.add("getMyFollowingSeries");
        check(api, "getMyFollowingSeries", "GET", "x/space/bangumi/follow/list", new String[]{"type=7", "follow_status=7", "pn=7", "ps=7", "vmid=7", "ts=7"}, false);
        covered.add("getPlayerInfo");
        check(api, "getPlayerInfo", "GET", "x/player/v2", new String[]{"aid=7", "bvid=probe", "cid=7"}, false);
        covered.add("getPlayerInfoWbi");
        check(api, "getPlayerInfoWbi", "GET", "x/player/wbi/v2", new String[]{"probe=1"}, false);
        covered.add("getRanking");
        check(api, "getRanking", "GET", "x/web-interface/ranking/v2", new String[]{"rid=7", "type=probe"}, false);
        covered.add("getRecommendList");
        check(api, "getRecommendList", "GET", "x/web-interface/index/top/feed/rcmd", new String[]{"fresh_idx=7", "ps=7", "feed_version=probe", "fresh_type=7", "plat=7"}, false);
        covered.add("getRelated");
        check(api, "getRelated", "GET", "x/web-interface/archive/related", new String[]{"avid=7", "bvid=probe"}, false);
        covered.add("getSearchSuggest");
        check(api, "getSearchSuggest", "GET", "", new String[]{"term=probe", "main_ver=probe"}, false);
        covered.add("getSeriesTimeLine");
        check(api, "getSeriesTimeLine", "GET", "pgc/web/timeline", new String[]{"types=7", "before=7", "after=7"}, false);
        covered.add("getSignInQrCode");
        check(api, "getSignInQrCode", "GET", "", null, false);
        covered.add("getSubtitle");
        check(api, "getSubtitle", "GET", "", null, false);
        covered.add("getUserDetailInfo");
        check(api, "getUserDetailInfo", "GET", "x/web-interface/nav", null, false);
        covered.add("getUserDynamic");
        check(api, "getUserDynamic", "GET", "x/space/arc/list", new String[]{"mid=probe", "pn=7", "ps=7"}, false);
        covered.add("getUserFollowing");
        check(api, "getUserFollowing", "GET", "", new String[]{"teenagers_mode=7"}, false);
        covered.add("getUserInfo");
        check(api, "getUserInfo", "GET", "x/member/web/account", null, false);
        covered.add("getUserSpace");
        check(api, "getUserSpace", "GET", "x/space/wbi/acc/info", new String[]{"probe=1"}, false);
        covered.add("getUserStat");
        check(api, "getUserStat", "GET", "x/web-interface/nav/stat", null, false);
        covered.add("getVideoByNewChannel");
        check(api, "getVideoByNewChannel", "GET", "x/web-interface/web/channel/featured/list", new String[]{"channel_id=7", "filter_type=7", "offset=probe", "page_size=7"}, false);
        covered.add("getVideoComment");
        check(api, "getVideoComment", "GET", "x/v2/dm/web/seg.so", new String[]{"type=7", "oid=7", "pid=7", "segment_index=7"}, false);
        covered.add("getVideoCommentWbi");
        check(api, "getVideoCommentWbi", "GET", "x/v2/dm/web/seg.so", new String[]{"probe=1"}, false);
        covered.add("getVideoDetail");
        check(api, "getVideoDetail", "GET", "x/web-interface/view/detail", new String[]{"avid=7", "bvid=probe"}, false);
        covered.add("getVideoEpisodes");
        check(api, "getVideoEpisodes", "GET", "pgc/view/web/season", new String[]{"season_id=7", "ep_id=7"}, false);
        covered.add("getVideoPlayInfo");
        check(api, "getVideoPlayInfo", "GET", "x/player/playurl", new String[]{"avid=7", "bvid=probe", "cid=7", "qn=7", "fnval=7", "fourk=7", "fnver=7", "=probe"}, false);
        covered.add("getVideoPlayInfoWbi");
        check(api, "getVideoPlayInfoWbi", "GET", "x/player/wbi/playurl?voice_balance=1&gaia_source=pre-load&isGaiaAvoided=true", new String[]{"probe=1"}, false);
        covered.add("getVideoPlayPgcInfo");
        check(api, "getVideoPlayPgcInfo", "GET", "pgc/player/web/playurl", new String[]{"avid=7", "bvid=probe", "ep_id=7", "cid=7", "qn=7", "fnval=7", "fourk=7", "fnver=7", "=probe", "from_client=probe", "drm_tech_type=7"}, false);
        covered.add("getVideoPv");
        check(api, "getVideoPv", "GET", "x/player/pagelist", new String[]{"avid=7", "bvid=probe"}, false);
        covered.add("getVideoShot");
        check(api, "getVideoShot", "GET", "x/player/videoshot", new String[]{"aid=7", "bvid=probe", "cid=7", "index=7"}, false);
        covered.add("getZoneInfo");
        check(api, "getZoneInfo", "GET", "x/web-interface/zone", null, false);
        covered.add("giveCoin");
        check(api, "giveCoin", "POST", "x/web-interface/coin/add", new String[]{"avid=7", "bvid=probe", "multiply=7", "select_like=7", "csrf=probe"}, false);
        covered.add("hasCollection");
        check(api, "hasCollection", "GET", "x/v2/fav/video/favoured", new String[]{"aid=probe"}, false);
        covered.add("hasGiveCoin");
        check(api, "hasGiveCoin", "GET", "x/web-interface/archive/coins", new String[]{"avid=7", "bvid=probe"}, false);
        covered.add("hasLike");
        check(api, "hasLike", "GET", "x/web-interface/archive/has/like", new String[]{"avid=7", "bvid=probe"}, false);
        covered.add("like");
        check(api, "like", "POST", "x/web-interface/archive/like", new String[]{"avid=7", "bvid=probe", "like=7", "csrf=probe"}, false);
        covered.add("playVideoHeartbeat");
        check(api, "playVideoHeartbeat", "POST", "x/click-interface/web/heartbeat", null, true);
        covered.add("retrieveHotWordForSearch");
        check(api, "retrieveHotWordForSearch", "GET", "", null, false);
        covered.add("searchAll");
        check(api, "searchAll", "GET", "x/web-interface/search/all/v2", new String[]{"keyword=probe", "platform=probe", "highlight=7", "page_size=7", "page=7"}, false);
        covered.add("searchAllWbi");
        check(api, "searchAllWbi", "GET", "x/web-interface/wbi/search/all/v2", new String[]{"probe=1"}, false);
        covered.add("searchByType");
        check(api, "searchByType", "GET", "x/web-interface/search/type", new String[]{"search_type=probe", "keyword=probe", "order=probe", "duration=7", "tids=7", "page=7", "page_size=7", "platform=probe", "highlight=7"}, false);
        covered.add("searchByTypeWbi");
        check(api, "searchByTypeWbi", "GET", "x/web-interface/wbi/search/type", new String[]{"probe=1"}, false);
        covered.add("signOut");
        check(api, "signOut", "POST", "", null, true);
        covered.add("tripleAction");
        check(api, "tripleAction", "POST", "x/web-interface/archive/like/triple", new String[]{"avid=7", "bvid=probe", "csrf=probe"}, false);
        covered.add("userRelationModify");
        check(api, "userRelationModify", "POST", "x/relation/modify", null, true);
        covered.add("watchingTotalNumber");
        check(api, "watchingTotalNumber", "GET", "x/player/online/total", new String[]{"avid=7", "bvid=probe", "cid=7"}, false);
        covered.add("addLaterWatch");
        check(api, "addLaterWatch", "POST", "x/v2/history/toview/add", null, true);
        covered.add("deleteLaterWatch");
        check(api, "deleteLaterWatch", "POST", "x/v2/history/toview/del", null, true);
        covered.add("clearLaterWatch");
        check(api, "clearLaterWatch", "POST", "x/v2/history/toview/clear", null, true);
        covered.add("deleteHistoryItem");
        check(api, "deleteHistoryItem", "POST", "x/v2/history/delete", null, true);
        covered.add("clearHistory");
        check(api, "clearHistory", "POST", "x/v2/history/clear", null, true);

        eq(declared, covered, "method table covers every declared method");
        System.out.println("OK " + checks + " checks, " + declared.size() + " endpoints");
    }

    private static void check(ApiService api, String name, String http, String path,
                              String[] queries, boolean hasBodyAnnotation) throws Exception {
        Method method = null;
        for (Method m : ApiService.class.getDeclaredMethods()) {
            if (m.getName().equals(name)) method = m;
        }
        if (method == null) throw new AssertionError("missing method " + name);

        Class<?>[] types = method.getParameterTypes();
        Annotation[][] anns = method.getParameterAnnotations();
        Object[] args = new Object[types.length];
        for (int i = 0; i < types.length; i++) {
            if (has(anns[i], Url.class)) args[i] = PROBE_URL;
            else if (has(anns[i], Body.class)) args[i] = RequestBody.create(BODY_TEXT, (okhttp3.MediaType) null);
            else if (Map.class.isAssignableFrom(types[i])) args[i] = Collections.singletonMap("probe", "1");
            else if (types[i] == String.class) args[i] = "probe";
            else if (types[i] == Long.class || types[i] == long.class) args[i] = Long.valueOf(7L);
            else if (types[i] == Integer.class || types[i] == int.class) args[i] = Integer.valueOf(7);
            else if (types[i] == Boolean.class || types[i] == boolean.class) args[i] = Boolean.TRUE;
            else throw new AssertionError("unsupported parameter type " + types[i] + " in " + name);
        }

        Call<?> call = (Call<?>) method.invoke(api, args);
        Request request = call.request();

        HttpUrl base = path.isEmpty() ? HttpUrl.get(PROBE_URL) : HttpUrl.get(BASE).resolve(path);
        if (base == null) throw new AssertionError(name + ": cannot resolve " + path);
        HttpUrl.Builder expected = base.newBuilder();
        if (queries != null) {
            for (String q : queries) {
                int at = q.indexOf('=');
                expected.addQueryParameter(q.substring(0, at), q.substring(at + 1));
            }
        }

        eq(http, request.method(), name + ".method");
        eq(expected.build().toString(), request.url().toString(), name + ".url");
        if (http.equals("POST")) {
            if (request.body() == null) throw new AssertionError(name + ": POST without a body");
            long length = request.body().contentLength();
            eq(hasBodyAnnotation ? (long) BODY_TEXT.length() : 0L, length,
                    name + ".bodyLength (explicit @Body=" + hasBodyAnnotation + ")");
        } else {
            if (request.body() != null) throw new AssertionError(name + ": GET with a body");
        }
        checks++;
    }

    private static boolean has(Annotation[] anns, Class<?> type) {
        for (Annotation a : anns) {
            if (type.isInstance(a)) return true;
        }
        return false;
    }

    private static void eq(Object expected, Object actual, String what) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(what + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }
}
