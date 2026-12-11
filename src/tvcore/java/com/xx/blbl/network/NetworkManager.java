package com.xx.blbl.network;

import android.text.TextUtils;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.kuaishou.akdanmaku.data.DanmakuItemData;
import com.xx.blbl.AppController;
import com.xx.blbl.danmaku.DanmakuItems;
import com.xx.blbl.model.WbiImage;
import com.xx.blbl.model.common.CheckFavoriteModel;
import com.xx.blbl.model.common.CheckGiveCoinModel;
import com.xx.blbl.model.common.CollectionResultModel;
import com.xx.blbl.model.common.GiveCoinResultModel;
import com.xx.blbl.model.common.TripleActionResultModel;
import com.xx.blbl.model.common.ZoneModel;
import com.xx.blbl.model.favorite.FolderDetailModel;
import com.xx.blbl.model.interaction.InteractionModel;
import com.xx.blbl.model.live.LiveAreaCategoryParent;
import com.xx.blbl.model.live.LivePlayUrlDataModel;
import com.xx.blbl.playback.PlaybackCdn;
import com.xx.blbl.model.player.PlayInfoModel;
import com.xx.blbl.model.player.WatchingTotalNumberModel;
import com.xx.blbl.model.proto.Dm;
import com.xx.blbl.model.search.SearchAllResponseData;
import com.xx.blbl.model.search.SearchType;
import com.xx.blbl.model.series.AllSeriesFilterModel;
import com.xx.blbl.model.series.AllSeriesFilterOption;
import com.xx.blbl.model.series.CheckUserSeriesResult;
import com.xx.blbl.model.series.EpisodesDetailModel;
import com.xx.blbl.model.series.FollowSeriesResult;
import com.xx.blbl.model.user.CheckRelationModel;
import com.xx.blbl.model.user.ScanQrModel;
import com.xx.blbl.model.user.SignInResultModel;
import com.xx.blbl.model.user.SignOutModel;
import com.xx.blbl.model.user.UserDetailInfoModel;
import com.xx.blbl.model.user.UserInfoModel;
import com.xx.blbl.model.user.UserSpaceInfo;
import com.xx.blbl.model.user.UserStatModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.model.video.VideoPvModel;
import com.xx.blbl.model.video.detail.VideoDetailModel;
import com.franmontiel.persistentcookiejar.PersistentCookieJar;
import com.franmontiel.persistentcookiejar.cache.SetCookieCache;
import com.franmontiel.persistentcookiejar.persistence.SharedPrefsCookiePersistor;
import com.xx.blbl.network.response.AiConclusionResponse;
import com.xx.blbl.network.response.AllDynamicResponse;
import com.xx.blbl.network.response.DynamicFeedAllResponse;
import com.xx.blbl.network.response.VideoCommentsResponse;
import com.xx.blbl.playback.WbiCanonicalSigner;
import com.xx.blbl.network.response.Base2Response;
import com.xx.blbl.network.response.BaseBaseResponse;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.network.response.ChatRoomWrapper;
import com.xx.blbl.network.response.FavoriteFolderDetailWrapper;
import com.xx.blbl.network.response.FavoriteFoldersWrapper;
import com.xx.blbl.network.response.FollowingResponse;
import com.xx.blbl.network.response.GetAllSeriesWrapper;
import com.xx.blbl.network.response.GetBiliTicketWrapper;
import com.xx.blbl.network.response.GetFollowUserWrapper;
import com.xx.blbl.network.response.GetLaneWrapper;
import com.xx.blbl.network.response.GetTimeLineWrapper;
import com.xx.blbl.network.response.GetVideoByChannelWrapper;
import com.xx.blbl.network.response.HistoryListResponse;
import com.xx.blbl.network.response.HotWordWrapper;
import com.xx.blbl.network.response.LaterWatchWrapper;
import com.xx.blbl.network.response.ListDataModel;
import com.xx.blbl.network.response.LiveCategoryDetailListWrapper;
import com.xx.blbl.network.response.LiveFollowingResponse;
import com.xx.blbl.network.response.LiveListWrapper;
import com.xx.blbl.network.response.LiveRoomPlayInfoV2Response;
import com.xx.blbl.network.response.MyFollowingResponseWrapper;
import com.xx.blbl.network.response.PlayerInfoDataWrapper;
import com.xx.blbl.network.response.RecommendListDataModel;
import com.xx.blbl.network.response.SearchResponseWrapper;
import com.xx.blbl.network.response.SearchSuggestWrapper;
import com.xx.blbl.network.response.SubtitleResponse;
import com.xx.blbl.network.response.UserDynamicResponse;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.TimeUnit;
import java.util.zip.Inflater;
import java.util.zip.InflaterInputStream;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import okhttp3.Cookie;
import okhttp3.FormBody;
import okhttp3.Headers;
import okhttp3.Interceptor;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.RequestBody;
import okhttp3.ResponseBody;
import okio.BufferedSource;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserFactory;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.HttpException;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import retrofit2.converter.protobuf.ProtoConverterFactory;
import retrofit2.converter.scalars.ScalarsConverterFactory;
import retrofit2.http.Query;

/* JADX INFO: loaded from: classes.dex */
public final class NetworkManager {
    private static final String API_BASE = "https://api.bilibili.com/";
    private static final String API_LIVE = "https://api.live.bilibili.com/";
    private static final String API_PASSPORT = "https://passport.bilibili.com/";
    private static final String API_SEARCH = "https://s.search.bilibili.com/";
    private static final String API_VC = "https://api.vc.bilibili.com/";
    public static final Companion Companion = new Companion();
    public static final String baseUrl = "https://api.bilibili.com/";
    private String biliTicket;
    private final SetCookieCache cookieCache;
    private final PersistentCookieJar cookieJar;
    private final SharedPrefsCookiePersistor cookiePersistor;
    private String currentUA;
    private final Gson gson;
    private final ApiService netService;
    private String serviceTime;
    private final WbiGenerator wbiGenerator;
    private final RiskControlCooldown riskControlCooldown = new RiskControlCooldown();
    private String wbiImageKey;
    private String wbiSubKey;

    public static final class Companion {
        private Companion() {
        }
    }

    public final class HeaderInterceptor implements Interceptor {
        public HeaderInterceptor() {
        }

        @Override // okhttp3.Interceptor
        public okhttp3.Response intercept(Interceptor.Chain chain) throws IOException {
            okhttp3.Request original = chain.request();
            okhttp3.Request.Builder builder = original.newBuilder()
                    .header("Origin", "https://www.bilibili.com")
                    .header("User-Agent", NetworkManager.this.currentUA);
            // A caller-supplied Referer (PGC episode pages, ranking, risk recovery)
            // must survive; only requests without one get the generic web referer.
            if (original.header("Referer") == null) {
                builder.header("Referer", "https://www.bilibili.com");
            }
            return chain.proceed(builder.build());
        }
    }

    public final class HttpCacheInterceptor implements Interceptor {
        public HttpCacheInterceptor() {
        }

        @Override // okhttp3.Interceptor
        public okhttp3.Response intercept(Interceptor.Chain chain) throws IOException {
            okhttp3.Response response = chain.proceed(chain.request());
            Headers headers = response.headers();
            if (!headers.names().isEmpty()) {
                HashSet<String> names = new HashSet<>();
                Iterator<String> iterator = headers.names().iterator();
                while (iterator.hasNext()) {
                    names.add(iterator.next());
                }
                // Shipped code built the editor and never applied or committed it.
                AppController.accessor.get().getSharedPreferences("BLBL", 0).edit().putStringSet("cookies", names);
            }
            ResponseBody body = response.body();
            if (response.code() != 200 || body == null) {
                return response;
            }
            MediaType contentType = body.contentType();
            long contentLength = body.contentLength();
            if (contentLength > Integer.MAX_VALUE) {
                throw new IOException("Cannot buffer entire body for content length: " + contentLength);
            }
            BufferedSource source = body.source();
            byte[] bytes;
            try (BufferedSource closeable = source) {
                bytes = closeable.readByteArray();
            }
            int length = bytes.length;
            if (contentLength != -1 && contentLength != length) {
                throw new IOException("Content-Length (" + contentLength + ") and stream length (" + length + ") disagree");
            }
            TreeSet<String> sortedNames = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
            int size = headers.size();
            for (int i = 0; i < size; i++) {
                sortedNames.add(headers.name(i));
            }
            boolean deflate = false;
            Iterator<String> nameIterator = sortedNames.iterator();
            while (true) {
                if (!nameIterator.hasNext()) {
                    break;
                }
                String name = nameIterator.next();
                if (name.equalsIgnoreCase("Accept-Encoding") && headers.get(name).contains("deflate")) {
                    deflate = true;
                    break;
                }
                if (name.equalsIgnoreCase("Content-Encoding") && headers.get(name).contains("deflate")) {
                    deflate = true;
                    break;
                }
            }
            if (deflate) {
                if (bytes.length == 0) {
                    // Shipped code set the payload to null here and failed in the body constructor.
                    bytes = null;
                } else {
                    ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                    try {
                        InflaterInputStream inflater = new InflaterInputStream(new ByteArrayInputStream(bytes), new Inflater(true));
                        byte[] chunk = new byte[256];
                        while (true) {
                            int read = inflater.read(chunk);
                            if (read < 0) {
                                break;
                            }
                            buffer.write(chunk, 0, read);
                        }
                    } catch (IOException e) {
                        e.printStackTrace();
                    }
                    bytes = buffer.toByteArray();
                }
            }
            return response.newBuilder().body(ResponseBody.create(contentType, bytes)).build();
        }
    }

    public NetworkManager() {
        SetCookieCache setCookieCache = new SetCookieCache();
        this.cookieCache = setCookieCache;
        this.serviceTime = "";
        this.wbiImageKey = "";
        this.wbiSubKey = "";
        this.biliTicket = "";
        this.wbiGenerator = new WbiGenerator();
        this.currentUA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/116.0.0.0 Safari/537.36";
        com.xx.blbl.ApplicationAccessor aVar = AppController.accessor;
        String value = aVar.get().getSharedPreferences("BLBL", 0).getString("currentUA", "");
        value = value == null ? "" : value;
        if (TextUtils.isEmpty(value)) {
            value = UserAgents.random();
            AppController appControllerA = aVar.get();
            appControllerA.getSharedPreferences("BLBL", 0).edit().putString("currentUA", value).apply();
        }
        this.currentUA = value;
        this.serviceTime = new SimpleDateFormat("yyyyMMdd", Locale.CHINA).format(new Date());
        SharedPrefsCookiePersistor persistor = new SharedPrefsCookiePersistor(aVar.get());
        this.cookiePersistor = persistor;
        PersistentCookieJar persistentCookieJar = new PersistentCookieJar();
        persistentCookieJar.cookieCache = setCookieCache;
        persistentCookieJar.cookiePersistor = persistor;
        setCookieCache.addAll(persistor.loadAll());
        this.cookieJar = persistentCookieJar;
        // Deliberate privacy-only difference from the shipped client: the shipped
        // build installed okhttp3.logging.HttpLoggingInterceptor at Level.BODY,
        // which writes request/response headers, URLs, cookies and login bodies to
        // logcat. Normal production builds must not log any of that (daily TV use,
        // no diagnostics), so no logging interceptor is installed at all rather
        // than redacting output. Networking behaviour, cookie handling, interceptor
        // order and timeouts are otherwise unchanged.
        OkHttpClient client = new OkHttpClient.Builder()
                .cookieJar(persistentCookieJar)
                .addInterceptor(new HeaderInterceptor())
                .addInterceptor(new RiskControlInterceptor(this.riskControlCooldown))
                .addNetworkInterceptor(new HttpCacheInterceptor())
                .retryOnConnectionFailure(true)
                .connectTimeout(30L, TimeUnit.SECONDS)
                .readTimeout(30L, TimeUnit.SECONDS)
                .writeTimeout(30L, TimeUnit.SECONDS)
                .build();
        // Shipped converter order: BuiltInConverters (added by Retrofit itself), scalars,
        // protobuf, gson. The shipped RxJava2 call adapter factory is not reproduced: every
        // ApiService method returns retrofit2.Call, so it could never be consulted.
        this.netService = new Retrofit.Builder()
                .client(client)
                .baseUrl(API_BASE)
                .addConverterFactory(ScalarsConverterFactory.create())
                .addConverterFactory(ProtoConverterFactory.create())
                .addConverterFactory(GsonConverterFactory.create(new Gson()))
                .build()
                .create(ApiService.class);
        this.gson = new Gson();
    }

    /**
     * Shipped {@code okhttp3.b.d(input, FORM_ENCODE_SET, 0, 0, 91)}: percent-encodes
     * everything outside {@code A-Za-z0-9*_.-} as upper-case UTF-8 escapes. A space
     * becomes {@code %20} (not {@code +}) and {@code ~} is escaped.
     */
    static String formEncode(String input) {
        StringBuilder out = new StringBuilder(input.length());
        int index = 0;
        while (index < input.length()) {
            int codePoint = input.codePointAt(index);
            int charCount = Character.charCount(codePoint);
            if ((codePoint >= 'a' && codePoint <= 'z')
                    || (codePoint >= 'A' && codePoint <= 'Z')
                    || (codePoint >= '0' && codePoint <= '9')
                    || codePoint == '*'
                    || codePoint == '_'
                    || codePoint == '.'
                    || codePoint == '-') {
                out.append((char) codePoint);
            } else {
                byte[] encoded = input.substring(index, index + charCount).getBytes(StandardCharsets.UTF_8);
                for (byte b : encoded) {
                    out.append('%');
                    out.append(Character.toUpperCase(Character.forDigit((b >> 4) & 0xF, 16)));
                    out.append(Character.toUpperCase(Character.forDigit(b & 0xF, 16)));
                }
            }
            index += charCount;
        }
        return out.toString();
    }

    /** Shipped {@code new okhttp3.l(names, values)}: a form body of pre-encoded pairs. */
    static FormBody encodedFormBody(List<String> names, List<String> values) {
        if (names.size() != values.size()) {
            throw new IllegalArgumentException("namesAndValues must have an even size");
        }
        FormBody.Builder builder = new FormBody.Builder();
        for (int i = 0; i < names.size(); i++) {
            builder.addEncoded(names.get(i), values.get(i));
        }
        return builder.build();
    }

    private final void getAnimation(int i4, long j7, final NetResultCallback<BaseResponse<GetLaneWrapper>> netResultCallback) {
        this.netService.getAnimations(i4, j7).enqueue(new Callback<BaseResponse<GetLaneWrapper>>() { // from class: com.xx.blbl.network.NetworkManager.getAnimation.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<GetLaneWrapper>> call, Throwable t7) {
                netResultCallback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<GetLaneWrapper>> call, Response<BaseResponse<GetLaneWrapper>> response) {
                netResultCallback.onResponse((BaseResponse<GetLaneWrapper>) response.body());
            }
        });
    }

    private final void getCinema(int i4, long j7, final NetResultCallback<BaseResponse<GetLaneWrapper>> netResultCallback) {
        this.netService.getCinema(i4, j7).enqueue(new Callback<BaseResponse<GetLaneWrapper>>() { // from class: com.xx.blbl.network.NetworkManager.getCinema.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<GetLaneWrapper>> call, Throwable t7) {
                netResultCallback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<GetLaneWrapper>> call, Response<BaseResponse<GetLaneWrapper>> response) {
                netResultCallback.onResponse((BaseResponse<GetLaneWrapper>) response.body());
            }
        });
    }

    public static void modifyCDNInPlayInfo(PlayInfoModel playInfoModel) {
        boolean legacy = com.xx.blbl.playback.media3.PlaybackRuntimeConfig.useLegacyMirrorHwCdn();
        if (com.xx.blbl.playback.diagnostics.AppFileLog.isEnabled(com.xx.blbl.playback.diagnostics.AppFileLog.LEVEL_DEBUG)) {
            com.xx.blbl.playback.diagnostics.AppFileLog.debug("CDN",
                    "BEFORE legacy=" + legacy + " " + summarizePlayInfoHosts(playInfoModel));
        }
        if (legacy) {
            PlaybackCdn.applyLegacyMirrorHw(playInfoModel);
        } else {
            PlaybackCdn.apply(playInfoModel);
        }
        if (com.xx.blbl.playback.diagnostics.AppFileLog.isEnabled(com.xx.blbl.playback.diagnostics.AppFileLog.LEVEL_INFO)) {
            com.xx.blbl.playback.diagnostics.AppFileLog.info("CDN",
                    "AFTER profile=" + com.xx.blbl.playback.media3.PlaybackRuntimeConfig.getProfile()
                            + " " + summarizePlayInfoHosts(playInfoModel));
        }
    }

    private static String summarizePlayInfoHosts(PlayInfoModel info) {
        if (info == null) return "info=null";
        StringBuilder sb = new StringBuilder();
        com.xx.blbl.model.player.DashInfoModel dash = info.getDash();
        if (dash != null && dash.getVideo() != null && !dash.getVideo().isEmpty()) {
            com.xx.blbl.model.player.DashMediaModel v = dash.getVideo().get(0);
            sb.append("v0(qn=").append(v.getId()).append(")=")
                    .append(com.xx.blbl.playback.diagnostics.AppFileLog.hostOf(v.getBase_url()));
            if (v.getBackup_url() != null && !v.getBackup_url().isEmpty()) {
                sb.append(" bak=[");
                for (int i = 0; i < Math.min(2, v.getBackup_url().size()); i++) {
                    if (i > 0) sb.append(',');
                    sb.append(com.xx.blbl.playback.diagnostics.AppFileLog.hostOf(v.getBackup_url().get(i)));
                }
                sb.append(']');
            }
        }
        if (dash != null && dash.getAudio() != null && !dash.getAudio().isEmpty()) {
            com.xx.blbl.model.player.DashMediaModel a = dash.getAudio().get(0);
            sb.append(" a0=").append(com.xx.blbl.playback.diagnostics.AppFileLog.hostOf(a.getBase_url()));
        }
        return sb.toString();
    }

    public final void cancelFollowSeries(long j7, final NetResultCallback<Base2Response<FollowSeriesResult>> callback) {
        ArrayList<Cookie> arrayList = new ArrayList<Cookie>(this.cookiePersistor.loadAll());
        if (arrayList.isEmpty()) {
            callback.onFailure(new Throwable("No cookies"));
            return;
        }
        String value = "";
        for (Cookie c0939j : arrayList) {
            if ("bili_jct".equals(c0939j.name())) {
                value = c0939j.value();
            }
        }
        ArrayList arrayList2 = new ArrayList();
        ArrayList arrayList3 = new ArrayList();
        String value2 = String.valueOf(j7);
        arrayList2.add(formEncode("season_id"));
        arrayList3.add(formEncode(value2));
        arrayList2.add(formEncode("csrf"));
        arrayList3.add(formEncode(value));
        this.netService.cancelFollowSeries(encodedFormBody(arrayList2, arrayList3)).enqueue(new Callback<Base2Response<FollowSeriesResult>>() { // from class: com.xx.blbl.network.NetworkManager.cancelFollowSeries.1
            @Override // retrofit2.Callback
            public void onFailure(Call<Base2Response<FollowSeriesResult>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<Base2Response<FollowSeriesResult>> call, Response<Base2Response<FollowSeriesResult>> response) {
                callback.onResponse((Base2Response<FollowSeriesResult>) response.body());
            }
        });
    }

    public final void checkSeriesUserState(@Query("season_id") Long l7, @Query("ep_id") Long l8, final NetResultCallback<Base2Response<CheckUserSeriesResult>> callback) {
        this.netService.checkSeriesUserStat(l7, l8, System.currentTimeMillis()).enqueue(new Callback<Base2Response<CheckUserSeriesResult>>() { // from class: com.xx.blbl.network.NetworkManager.checkSeriesUserState.1
            @Override // retrofit2.Callback
            public void onFailure(Call<Base2Response<CheckUserSeriesResult>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<Base2Response<CheckUserSeriesResult>> call, Response<Base2Response<CheckUserSeriesResult>> response) {
                callback.onResponse((Base2Response<CheckUserSeriesResult>) response.body());
            }
        });
    }

    public final void checkSignInResult(String key, final NetResultCallback<BaseResponse<SignInResultModel>> callback) {
        this.netService.checkSignInResult("https://passport.bilibili.com/x/passport-login/web/qrcode/poll", key).enqueue(new Callback<BaseResponse<SignInResultModel>>() { // from class: com.xx.blbl.network.NetworkManager.checkSignInResult.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<SignInResultModel>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<SignInResultModel>> call, Response<BaseResponse<SignInResultModel>> response) {
                callback.onResponse((BaseResponse<SignInResultModel>) response.body());
            }
        });
    }

    public final void checkUserRelation(String targetMid, final NetResultCallback<BaseResponse<CheckRelationModel>> callback) {
        this.netService.checkUserRelation(targetMid).enqueue(new Callback<BaseResponse<CheckRelationModel>>() { // from class: com.xx.blbl.network.NetworkManager.checkUserRelation.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<CheckRelationModel>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<CheckRelationModel>> call, Response<BaseResponse<CheckRelationModel>> response) {
                callback.onResponse((BaseResponse<CheckRelationModel>) response.body());
            }
        });
    }

    public final void collection(long j7, boolean z7, String fid, final NetResultCallback<BaseResponse<CollectionResultModel>> callback) {
        ArrayList<Cookie> arrayList = new ArrayList<Cookie>(this.cookiePersistor.loadAll());
        if (arrayList.isEmpty()) {
            callback.onFailure(new Throwable("No cookies"));
            return;
        }
        String str = "";
        for (Cookie c0939j : arrayList) {
            if ("bili_jct".equals(c0939j.name())) {
                str = c0939j.value();
            }
        }
        FormBody.Builder vVar = new FormBody.Builder();
        vVar.addEncoded(formEncode("rid"), formEncode(String.valueOf(j7)));
        vVar.addEncoded(formEncode("type"), formEncode("2"));
        vVar.addEncoded(formEncode("csrf"), formEncode(str));
        vVar.addEncoded(formEncode("platform"), formEncode("web"));
        vVar.addEncoded(formEncode("eab_x"), formEncode("1"));
        vVar.addEncoded(formEncode("gaia_source"), formEncode("web_normal"));
        vVar.addEncoded(formEncode("ga"), formEncode("1"));
        if (z7) {
            vVar.addEncoded(formEncode("add_media_ids"), formEncode(fid));
        } else {
            vVar.addEncoded(formEncode("del_media_ids"), formEncode(fid));
        }
        this.netService.collection(vVar.build()).enqueue(new Callback<BaseResponse<CollectionResultModel>>() { // from class: com.xx.blbl.network.NetworkManager.collection.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<CollectionResultModel>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<CollectionResultModel>> call, Response<BaseResponse<CollectionResultModel>> response) {
                callback.onResponse((BaseResponse<CollectionResultModel>) response.body());
            }
        });
    }

    public final void followSeries(long j7, final NetResultCallback<Base2Response<FollowSeriesResult>> callback) {
        ArrayList<Cookie> arrayList = new ArrayList<Cookie>(this.cookiePersistor.loadAll());
        if (arrayList.isEmpty()) {
            callback.onFailure(new Throwable("No cookies"));
            return;
        }
        String value = "";
        for (Cookie c0939j : arrayList) {
            if ("bili_jct".equals(c0939j.name())) {
                value = c0939j.value();
            }
        }
        ArrayList arrayList2 = new ArrayList();
        ArrayList arrayList3 = new ArrayList();
        String value2 = String.valueOf(j7);
        arrayList2.add(formEncode("season_id"));
        arrayList3.add(formEncode(value2));
        arrayList2.add(formEncode("csrf"));
        arrayList3.add(formEncode(value));
        this.netService.followSeries(encodedFormBody(arrayList2, arrayList3)).enqueue(new Callback<Base2Response<FollowSeriesResult>>() { // from class: com.xx.blbl.network.NetworkManager.followSeries.1
            @Override // retrofit2.Callback
            public void onFailure(Call<Base2Response<FollowSeriesResult>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<Base2Response<FollowSeriesResult>> call, Response<Base2Response<FollowSeriesResult>> response) {
                callback.onResponse((Base2Response<FollowSeriesResult>) response.body());
            }
        });
    }

    public final RiskControlCooldown getRiskControlCooldown() {
        return this.riskControlCooldown;
    }

    public final void getDynamicFeedAll(String type, String offset, int page, final NetResultCallback<BaseResponse<DynamicFeedAllResponse>> callback) {
        String safeType = TextUtils.isEmpty(type) ? "video" : type;
        String safeOffset = TextUtils.isEmpty(offset) ? null : offset;
        this.netService.getDynamicFeedAll(safeType, safeOffset, page).enqueue(new Callback<BaseResponse<DynamicFeedAllResponse>>() {
            @Override
            public void onFailure(Call<BaseResponse<DynamicFeedAllResponse>> call, Throwable t) {
                callback.onFailure(t);
            }

            @Override
            public void onResponse(Call<BaseResponse<DynamicFeedAllResponse>> call, Response<BaseResponse<DynamicFeedAllResponse>> response) {
                callback.onResponse(response.body());
            }
        });
    }

    private void withWbiKeys(final Runnable action) {
        if (!TextUtils.isEmpty(this.wbiImageKey) && !TextUtils.isEmpty(this.wbiSubKey)) {
            action.run();
            return;
        }
        getUserDetailInfo(new NetResultCallback<BaseResponse<UserDetailInfoModel>>() {
            @Override
            public void onFailure(Throwable th) {
                action.run();
            }

            @Override
            public void onResponse(BaseResponse<UserDetailInfoModel> response) {
                if (response != null && response.getData() != null && response.getData().getWbi_img() != null) {
                    setWbiInfo(response.getData().getWbi_img());
                }
                action.run();
            }
        });
    }

    public final void getVideoCommentsWbi(final long aid, final int mode, final String cursorOffset, final NetResultCallback<VideoCommentsResponse> callback) {
        withWbiKeys(new Runnable() {
            @Override
            public void run() {
                java.util.LinkedHashMap<String, String> params = new java.util.LinkedHashMap<>();
                params.put("type", "1");
                params.put("oid", String.valueOf(aid));
                params.put("mode", String.valueOf(mode));
                params.put("ps", "20");
                params.put("plat", "1");
                params.put("web_location", "1315875");
                java.util.HashMap<String, String> pagination = new java.util.HashMap<>();
                pagination.put("offset", cursorOffset == null ? "" : cursorOffset);
                params.put("pagination_str", gson.toJson(pagination));
                java.util.Map<String, String> signed = WbiCanonicalSigner.sign(params, wbiImageKey, wbiSubKey, System.currentTimeMillis() / 1000L);
                netService.getVideoCommentsWbi(signed).enqueue(new Callback<VideoCommentsResponse>() {
                    @Override
                    public void onFailure(Call<VideoCommentsResponse> call, Throwable t) {
                        callback.onFailure(t);
                    }

                    @Override
                    public void onResponse(Call<VideoCommentsResponse> call, Response<VideoCommentsResponse> response) {
                        callback.onResponse(response.body());
                    }
                });
            }
        });
    }

    public final void getVideoCommentReplies(long aid, String rootRpid, int page, final NetResultCallback<VideoCommentsResponse> callback) {
        this.netService.getVideoCommentReplies(1, aid, rootRpid, Math.max(1, page), 20).enqueue(new Callback<VideoCommentsResponse>() {
            @Override
            public void onFailure(Call<VideoCommentsResponse> call, Throwable t) {
                callback.onFailure(t);
            }

            @Override
            public void onResponse(Call<VideoCommentsResponse> call, Response<VideoCommentsResponse> response) {
                callback.onResponse(response.body());
            }
        });
    }

    public final void getAiConclusionWbi(final String bvid, final long cid, final long upMid, final NetResultCallback<BaseResponse<AiConclusionResponse>> callback) {
        withWbiKeys(new Runnable() {
            @Override
            public void run() {
                java.util.LinkedHashMap<String, String> params = new java.util.LinkedHashMap<>();
                if (!TextUtils.isEmpty(bvid)) {
                    params.put("bvid", bvid);
                }
                params.put("cid", String.valueOf(cid));
                if (upMid > 0L) {
                    params.put("up_mid", String.valueOf(upMid));
                }
                java.util.Map<String, String> signed = WbiCanonicalSigner.sign(params, wbiImageKey, wbiSubKey, System.currentTimeMillis() / 1000L);
                netService.getAiConclusionWbi(signed).enqueue(new Callback<BaseResponse<AiConclusionResponse>>() {
                    @Override
                    public void onFailure(Call<BaseResponse<AiConclusionResponse>> call, Throwable t) {
                        callback.onFailure(t);
                    }

                    @Override
                    public void onResponse(Call<BaseResponse<AiConclusionResponse>> call, Response<BaseResponse<AiConclusionResponse>> response) {
                        callback.onResponse(response.body());
                    }
                });
            }
        });
    }

    public final void getAllDynamic(int i4, Long l7, final NetResultCallback<BaseResponse<AllDynamicResponse>> callback) {
        this.netService.getAllDynamic(l7, i4).enqueue(new Callback<BaseResponse<AllDynamicResponse>>() { // from class: com.xx.blbl.network.NetworkManager.getAllDynamic.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<AllDynamicResponse>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<AllDynamicResponse>> call, Response<BaseResponse<AllDynamicResponse>> response) {
                callback.onResponse((BaseResponse<AllDynamicResponse>) response.body());
            }
        });
    }

    public final void getAllSeries(int i4, int i7, List<AllSeriesFilterModel> filters, final NetResultCallback<BaseResponse<GetAllSeriesWrapper>> callback) {
        HashMap map = new HashMap();
        map.put("st", String.valueOf(i7));
        map.put("season_type", String.valueOf(i7));
        map.put("page", String.valueOf(i4));
        map.put("pagesize", "24");
        map.put("type", "1");
        map.put("sort", "0");
        for (AllSeriesFilterModel allSeriesFilterModel : filters) {
            List<AllSeriesFilterOption> options = allSeriesFilterModel.getOptions();
            if (options != null && allSeriesFilterModel.getCurrentSelect() >= 0 && allSeriesFilterModel.getCurrentSelect() < options.size()) {
                map.put(allSeriesFilterModel.getKey(), options.get(allSeriesFilterModel.getCurrentSelect()).getValue());
            }
        }
        this.netService.getAllSeries(map).enqueue(new Callback<BaseResponse<GetAllSeriesWrapper>>() { // from class: com.xx.blbl.network.NetworkManager.getAllSeries.2
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<GetAllSeriesWrapper>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<GetAllSeriesWrapper>> call, Response<BaseResponse<GetAllSeriesWrapper>> response) {
                callback.onResponse((BaseResponse<GetAllSeriesWrapper>) response.body());
            }
        });
    }

    public final void getBiliTicket(final NetResultCallback<BaseResponse<GetBiliTicketWrapper>> callback) throws NoSuchAlgorithmException, InvalidKeyException {
        ArrayList<Cookie> arrayList = new ArrayList<Cookie>(this.cookiePersistor.loadAll());
        if (arrayList.isEmpty()) {
            callback.onFailure(new Throwable("No cookies"));
            return;
        }
        String str = "";
        for (Cookie c0939j : arrayList) {
            if ("bili_jct".equals(c0939j.name())) {
                str = c0939j.value();
            }
        }
        long jCurrentTimeMillis = System.currentTimeMillis() / ((long) 1000);
        String strO = "ts" + jCurrentTimeMillis;
        Mac mac = Mac.getInstance("HmacSHA256");
        Charset charset = StandardCharsets.UTF_8;
        mac.init(new SecretKeySpec("XgwSnGZ1p".getBytes(charset), "HmacSHA256"));
        byte[] bArrDoFinal = mac.doFinal(strO.getBytes(charset));
        StringBuilder sb = new StringBuilder();
        for (byte b5 : bArrDoFinal) {
            String hexString = Integer.toHexString(b5 & 255);
            if (hexString.length() == 1) {
                sb.append('0');
            }
            sb.append(hexString);
        }
        String string = sb.toString();
        ApiService apiService = this.netService;
        apiService.getBiliTicket("ec02", string, jCurrentTimeMillis, str).enqueue(new Callback<BaseResponse<GetBiliTicketWrapper>>() { // from class: com.xx.blbl.network.NetworkManager.getBiliTicket.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<GetBiliTicketWrapper>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<GetBiliTicketWrapper>> call, Response<BaseResponse<GetBiliTicketWrapper>> response) {
                callback.onResponse((BaseResponse<GetBiliTicketWrapper>) response.body());
            }
        });
    }

    public final void getCaptcha(final NetResultCallback<String> callback) {
        this.netService.getCaptcha("http://passport.bilibili.com/x/passport-login/captcha", "main_web").enqueue(new Callback<String>() { // from class: com.xx.blbl.network.NetworkManager.getCaptcha.1
            @Override // retrofit2.Callback
            public void onFailure(Call<String> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<String> call, Response<String> response) {
                callback.onResponse((String) response.body());
            }
        });
    }

    public final SharedPrefsCookiePersistor getCookiePersistor() {
        return this.cookiePersistor;
    }

    public final String getCurrentUA() {
        return this.currentUA;
    }

    public final void getDm(long j7, final NetResultCallback<List<DanmakuItemData>> callback) {
        this.netService.getDanmaku(j7).enqueue(new Callback<String>() { // from class: com.xx.blbl.network.NetworkManager.getDm.1
            @Override // retrofit2.Callback
            public void onFailure(Call<String> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<String> call, Response<String> response) {
                try {
                    XmlPullParserFactory xmlPullParserFactoryNewInstance = XmlPullParserFactory.newInstance();
                    xmlPullParserFactoryNewInstance.setNamespaceAware(true);
                    XmlPullParser xmlPullParserNewPullParser = xmlPullParserFactoryNewInstance.newPullParser();
                    xmlPullParserNewPullParser.setInput(new StringReader((String) response.body()));
                    int eventType = xmlPullParserNewPullParser.getEventType();
                    ArrayList<DanmakuItemData> arrayList = new ArrayList<>();
                    int i7 = 0;
                    String attributeValue = "";
                    String str = attributeValue;
                    boolean zA = false;
                    long j8 = 1;
                    while (eventType != 1) {
                        if (eventType == 2) {
                            zA = "d".equals(xmlPullParserNewPullParser.getName());
                            if (zA) {
                                attributeValue = xmlPullParserNewPullParser.getAttributeValue(null, "p");
                                str = "";
                            } else {
                                attributeValue = "";
                                str = attributeValue;
                            }
                        } else if (eventType == 3) {
                            List<String> listL = java.util.Arrays.asList(attributeValue.split(","));
                            if (zA && listL.size() > 8) {
                                double d = Double.parseDouble((String) listL.get(i7)) * ((double) 1000);
                                int i8 = Integer.parseInt((String) listL.get(1));
                                int i9 = Integer.parseInt((String) listL.get(2));
                                int i10 = Integer.parseInt((String) listL.get(3));
                                if (Double.isNaN(d)) {
                                    throw new IllegalArgumentException("Cannot round NaN value.");
                                }
                                long jRound = Math.round(d);
                                DanmakuItemData item = DanmakuItems.create(j8, jRound, str, i8, i9, i10, 0);
                                if (item != null) {
                                    arrayList.add(item);
                                }
                            }
                        } else if (eventType == 4) {
                            String text = xmlPullParserNewPullParser.getText();
                            str = text;
                        }
                        j8++;
                        eventType = xmlPullParserNewPullParser.next();
                        i7 = 0;
                    }
                    callback.onResponse(arrayList);
                } catch (Exception e) {
                    e.printStackTrace();
                    callback.onFailure(e);
                }
            }
        });
    }

    public final void getFavoriteDetail(long j7, final NetResultCallback<BaseResponse<FolderDetailModel>> callback) {
        this.netService.getFavoriteDetail(j7).enqueue(new Callback<BaseResponse<FolderDetailModel>>() { // from class: com.xx.blbl.network.NetworkManager.getFavoriteDetail.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<FolderDetailModel>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<FolderDetailModel>> call, Response<BaseResponse<FolderDetailModel>> response) {
                callback.onResponse((BaseResponse<FolderDetailModel>) response.body());
            }
        });
    }

    public final void getFavoriteFolderDetail(long j7, int i4, int i7, final NetResultCallback<BaseResponse<FavoriteFolderDetailWrapper>> callback) {
        this.netService.getFavoriteFolderDetail(j7, i4, i7, "mtime", 0, "web", "jsonp").enqueue(new Callback<BaseResponse<FavoriteFolderDetailWrapper>>() { // from class: com.xx.blbl.network.NetworkManager.getFavoriteFolderDetail.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<FavoriteFolderDetailWrapper>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<FavoriteFolderDetailWrapper>> call, Response<BaseResponse<FavoriteFolderDetailWrapper>> response) {
                callback.onResponse((BaseResponse<FavoriteFolderDetailWrapper>) response.body());
            }
        });
    }

    public final void getFavoriteFolders(long j7, final NetResultCallback<BaseResponse<FavoriteFoldersWrapper>> callback) {
        this.netService.getFavoritesFolder(j7, 2).enqueue(new Callback<BaseResponse<FavoriteFoldersWrapper>>() { // from class: com.xx.blbl.network.NetworkManager.getFavoriteFolders.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<FavoriteFoldersWrapper>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<FavoriteFoldersWrapper>> call, Response<BaseResponse<FavoriteFoldersWrapper>> response) {
                callback.onResponse((BaseResponse<FavoriteFoldersWrapper>) response.body());
            }
        });
    }

    public final void getFollower(String userId, int i4, final NetResultCallback<BaseResponse<GetFollowUserWrapper>> callback) {
        this.netService.getFollower(userId, i4, 50).enqueue(new Callback<BaseResponse<GetFollowUserWrapper>>() { // from class: com.xx.blbl.network.NetworkManager.getFollower.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<GetFollowUserWrapper>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<GetFollowUserWrapper>> call, Response<BaseResponse<GetFollowUserWrapper>> response) {
                callback.onResponse((BaseResponse<GetFollowUserWrapper>) response.body());
            }
        });
    }

    public final void getFollowing(final NetResultCallback<BaseResponse<FollowingResponse>> callback) {
        this.netService.getUserFollowing("https://api.vc.bilibili.com/dynamic_svr/v1/dynamic_svr/w_dyn_uplist", 0).enqueue(new Callback<BaseResponse<FollowingResponse>>() { // from class: com.xx.blbl.network.NetworkManager.getFollowing.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<FollowingResponse>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<FollowingResponse>> call, Response<BaseResponse<FollowingResponse>> response) {
                callback.onResponse((BaseResponse<FollowingResponse>) response.body());
            }
        });
    }

    public final void getFollowing(String userId, int i4, final NetResultCallback<BaseResponse<GetFollowUserWrapper>> callback) {
        this.netService.getFollowing(userId, i4, 50).enqueue(new Callback<BaseResponse<GetFollowUserWrapper>>() { // from class: com.xx.blbl.network.NetworkManager.getFollowing.2
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<GetFollowUserWrapper>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<GetFollowUserWrapper>> call, Response<BaseResponse<GetFollowUserWrapper>> response) {
                callback.onResponse((BaseResponse<GetFollowUserWrapper>) response.body());
            }
        });
    }

    public final void getHistory(long j7, int i4, final NetResultCallback<BaseResponse<HistoryListResponse>> callback) {
        this.netService.getHistory(j7, i4).enqueue(new Callback<BaseResponse<HistoryListResponse>>() { // from class: com.xx.blbl.network.NetworkManager.getHistory.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<HistoryListResponse>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<HistoryListResponse>> call, Response<BaseResponse<HistoryListResponse>> response) {
                callback.onResponse((BaseResponse<HistoryListResponse>) response.body());
            }
        });
    }

    public final void getHotVideos(int i4, int i7, final NetResultCallback<BaseResponse<ListDataModel<VideoModel>>> callback) {
        this.netService.getHotList(i4, i7).enqueue(new Callback<BaseResponse<ListDataModel<VideoModel>>>() { // from class: com.xx.blbl.network.NetworkManager.getHotVideos.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<ListDataModel<VideoModel>>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<ListDataModel<VideoModel>>> call, Response<BaseResponse<ListDataModel<VideoModel>>> response) {
                callback.onResponse((BaseResponse<ListDataModel<VideoModel>>) response.body());
            }
        });
    }

    public final void getInteractionVideoInfo(Long l7, String str, String graph_version, long j7, final NetResultCallback<BaseResponse<InteractionModel>> callback) {
        this.netService.getInteractionVideoInfo(l7, str, graph_version, j7).enqueue(new Callback<BaseResponse<InteractionModel>>() { // from class: com.xx.blbl.network.NetworkManager.getInteractionVideoInfo.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<InteractionModel>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<InteractionModel>> call, Response<BaseResponse<InteractionModel>> response) {
                callback.onResponse((BaseResponse<InteractionModel>) response.body());
            }
        });
    }

    public final void getLane(int i4, int i7, long j7, NetResultCallback<BaseResponse<GetLaneWrapper>> callback) {
        if (i4 == 2) {
            getCinema(i7, j7, callback);
        } else {
            getAnimation(i7, j7, callback);
        }
    }

    public final void getLaterWatch(final NetResultCallback<BaseResponse<LaterWatchWrapper>> callback) {
        this.netService.getLaterWatch().enqueue(new Callback<BaseResponse<LaterWatchWrapper>>() { // from class: com.xx.blbl.network.NetworkManager.getLaterWatch.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<LaterWatchWrapper>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<LaterWatchWrapper>> call, Response<BaseResponse<LaterWatchWrapper>> response) {
                callback.onResponse((BaseResponse<LaterWatchWrapper>) response.body());
            }
        });
    }

    public final void getLiveArea(final NetResultCallback<BaseResponse<List<LiveAreaCategoryParent>>> callback) {
        this.netService.getLiveArea("https://api.live.bilibili.com/room/v1/Area/getList").enqueue(new Callback<BaseResponse<List<LiveAreaCategoryParent>>>() { // from class: com.xx.blbl.network.NetworkManager.getLiveArea.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<List<LiveAreaCategoryParent>>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<List<LiveAreaCategoryParent>>> call, Response<BaseResponse<List<LiveAreaCategoryParent>>> response) {
                callback.onResponse((BaseResponse<List<LiveAreaCategoryParent>>) response.body());
            }
        });
    }

    public final void getLiveCategoryDetailList(long j7, long j8, int i4, final NetResultCallback<BaseResponse<LiveCategoryDetailListWrapper>> callback) {
        this.netService.getLiveCategoryDetailList("https://api.live.bilibili.com/room/v3/Area/getRoomList?sort_type=online", "web", j8, j7, i4).enqueue(new Callback<BaseResponse<LiveCategoryDetailListWrapper>>() { // from class: com.xx.blbl.network.NetworkManager.getLiveCategoryDetailList.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<LiveCategoryDetailListWrapper>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<LiveCategoryDetailListWrapper>> call, Response<BaseResponse<LiveCategoryDetailListWrapper>> response) {
                callback.onResponse((BaseResponse<LiveCategoryDetailListWrapper>) response.body());
            }
        });
    }

    public final void getLiveChatRoomUrl(long j7, final NetResultCallback<BaseResponse<ChatRoomWrapper>> callback) {
        HashMap<String, String> map = new HashMap<>();
        map.put("id", String.valueOf(j7));
        this.netService.getLiveChatRoomUrlWithWbi(this.wbiGenerator.generatorWbi(map, this.wbiImageKey, this.wbiSubKey)).enqueue(new Callback<BaseResponse<ChatRoomWrapper>>() { // from class: com.xx.blbl.network.NetworkManager.getLiveChatRoomUrl.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<ChatRoomWrapper>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<ChatRoomWrapper>> call, Response<BaseResponse<ChatRoomWrapper>> response) {
                callback.onResponse((BaseResponse<ChatRoomWrapper>) response.body());
            }
        });
    }

    public final void getLiveList(final NetResultCallback<BaseResponse<LiveListWrapper>> callback) {
        this.netService.getLiveList("https://api.live.bilibili.com/xlive/web-interface/v1/index/getList", "web").enqueue(new Callback<BaseResponse<LiveListWrapper>>() { // from class: com.xx.blbl.network.NetworkManager.getLiveList.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<LiveListWrapper>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<LiveListWrapper>> call, Response<BaseResponse<LiveListWrapper>> response) {
                callback.onResponse((BaseResponse<LiveListWrapper>) response.body());
            }
        });
    }

    public final void getLiveUrl(long j7, int i4, final NetResultCallback<BaseResponse<LivePlayUrlDataModel>> callback) {
        this.netService.getLivePlayInfo("https://api.live.bilibili.com/room/v1/Room/playUrl", j7, "web", i4).enqueue(new Callback<BaseResponse<LivePlayUrlDataModel>>() { // from class: com.xx.blbl.network.NetworkManager.getLiveUrl.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<LivePlayUrlDataModel>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<LivePlayUrlDataModel>> call, Response<BaseResponse<LivePlayUrlDataModel>> response) {
                callback.onResponse((BaseResponse<LivePlayUrlDataModel>) response.body());
            }
        });
    }

    public final void getLiveRoomPlayInfoV2(long roomId, int qn, final NetResultCallback<BaseResponse<LiveRoomPlayInfoV2Response>> callback) {
        int queryQn = qn > 0 ? qn : 10000;
        this.netService.getLiveRoomPlayInfoV2(
                "https://api.live.bilibili.com/xlive/web-room/v2/index/getRoomPlayInfo",
                roomId, queryQn, "web", "0,1", "0,1,2", "0,1,2", 8
        ).enqueue(new Callback<BaseResponse<LiveRoomPlayInfoV2Response>>() {
            @Override
            public void onFailure(Call<BaseResponse<LiveRoomPlayInfoV2Response>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override
            public void onResponse(Call<BaseResponse<LiveRoomPlayInfoV2Response>> call, Response<BaseResponse<LiveRoomPlayInfoV2Response>> response) {
                callback.onResponse(response.body());
            }
        });
    }

    public final void getLiveFollowing(int page, int pageSize, final NetResultCallback<BaseResponse<LiveFollowingResponse>> callback) {
        this.netService.getLiveFollowing(
                "https://api.live.bilibili.com/xlive/web-ucenter/user/following",
                page, pageSize, 1, true
        ).enqueue(new Callback<BaseResponse<LiveFollowingResponse>>() {
            @Override
            public void onFailure(Call<BaseResponse<LiveFollowingResponse>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override
            public void onResponse(Call<BaseResponse<LiveFollowingResponse>> call, Response<BaseResponse<LiveFollowingResponse>> response) {
                callback.onResponse(response.body());
            }
        });
    }

    public final void getMainPage() {
        this.netService.getMainPage("https://www.bilibili.com/").enqueue(new Callback<String>() { // from class: com.xx.blbl.network.NetworkManager.getMainPage.1
            @Override // retrofit2.Callback
            public void onFailure(Call<String> call, Throwable t7) {
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<String> call, Response<String> response) {
            }
        });
    }

    public final void getMyFollowingSeries(int i4, int i7, int i8, long j7, final NetResultCallback<BaseResponse<MyFollowingResponseWrapper>> callback) {
        getMyFollowingSeries(i4, 0, i7, i8, j7, callback);
    }

    public final void getMyFollowingSeries(int i4, int followStatus, int i7, int i8, long j7, final NetResultCallback<BaseResponse<MyFollowingResponseWrapper>> callback) {
        this.netService.getMyFollowingSeries(i4, followStatus, i7, i8, j7, System.currentTimeMillis()).enqueue(new Callback<BaseResponse<MyFollowingResponseWrapper>>() { // from class: com.xx.blbl.network.NetworkManager.getMyFollowingSeries.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<MyFollowingResponseWrapper>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<MyFollowingResponseWrapper>> call, Response<BaseResponse<MyFollowingResponseWrapper>> response) {
                callback.onResponse((BaseResponse<MyFollowingResponseWrapper>) response.body());
            }
        });
    }

    public final void getPlayerInfo(Long l7, String str, long j7, final NetResultCallback<BaseResponse<PlayerInfoDataWrapper>> callback) {
        this.netService.getPlayerInfo(l7, str, j7).enqueue(new Callback<BaseResponse<PlayerInfoDataWrapper>>() { // from class: com.xx.blbl.network.NetworkManager.getPlayerInfo.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<PlayerInfoDataWrapper>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<PlayerInfoDataWrapper>> call, Response<BaseResponse<PlayerInfoDataWrapper>> response) {
                callback.onResponse((BaseResponse<PlayerInfoDataWrapper>) response.body());
            }
        });
    }

    public final void getPlayerInfoWbi(Long l7, String str, long j7, final NetResultCallback<BaseResponse<PlayerInfoDataWrapper>> callback) {
        HashMap<String, String> map = new HashMap<>();
        if (l7 != null) {
            map.put("avid", String.valueOf(l7.longValue()));
        }
        if (str != null) {
            map.put("bvid", str);
        }
        map.put("cid", String.valueOf(j7));
        this.netService.getPlayerInfoWbi(this.wbiGenerator.generatorWbi(map, this.wbiImageKey, this.wbiSubKey)).enqueue(new Callback<BaseResponse<PlayerInfoDataWrapper>>() { // from class: com.xx.blbl.network.NetworkManager.getPlayerInfoWbi.3
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<PlayerInfoDataWrapper>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<PlayerInfoDataWrapper>> call, Response<BaseResponse<PlayerInfoDataWrapper>> response) {
                callback.onResponse((BaseResponse<PlayerInfoDataWrapper>) response.body());
            }
        });
    }

    public final void getQRLoginInfo(final NetResultCallback<BaseResponse<ScanQrModel>> callback) {
        this.netService.getSignInQrCode("https://passport.bilibili.com/x/passport-login/web/qrcode/generate").enqueue(new Callback<BaseResponse<ScanQrModel>>() { // from class: com.xx.blbl.network.NetworkManager.getQRLoginInfo.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<ScanQrModel>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<ScanQrModel>> call, Response<BaseResponse<ScanQrModel>> response) {
                callback.onResponse((BaseResponse<ScanQrModel>) response.body());
            }
        });
    }

    public final void getRanking(final int i4, final NetResultCallback<BaseResponse<ListDataModel<VideoModel>>> callback) {
        java.util.LinkedHashMap<String, String> params = new java.util.LinkedHashMap<>();
        params.put("rid", String.valueOf(i4));
        params.put("type", "all");
        enqueueSignedGet(params, new SignedCallFactory<BaseResponse<ListDataModel<VideoModel>>>() {
            @Override
            public Call<BaseResponse<ListDataModel<VideoModel>>> create(Map<String, String> signed) {
                return netService.getRanking(signed);
            }
        }, callback);
    }

    /**
     * Legacy page-based entry point, kept for callers compiled against it. New
     * callers pass the desktop feed's independent {@code fresh_type}.
     */
    public final void getRecommendVideos(int i4, int i7, final NetResultCallback<BaseResponse<RecommendListDataModel<VideoModel>>> callback) {
        getRecommendVideos(i4, i7, i4 <= 0 ? 0 : (i4 == 1 ? 3 : 4), callback);
    }

    public final void getRecommendVideos(int freshIdx, int ps, int freshType,
            final NetResultCallback<BaseResponse<RecommendListDataModel<VideoModel>>> callback) {
        java.util.LinkedHashMap<String, String> params = new java.util.LinkedHashMap<>();
        params.put("plat", "1");
        params.put("feed_version", "V1");
        params.put("ps", String.valueOf(Math.max(1, ps)));
        params.put("fresh_idx", String.valueOf(Math.max(0, freshIdx)));
        params.put("fresh_type", String.valueOf(freshType));
        params.put("x_num", "3");
        params.put("y_num", "4");
        enqueueSignedGet(params, new SignedCallFactory<BaseResponse<RecommendListDataModel<VideoModel>>>() {
            @Override
            public Call<BaseResponse<RecommendListDataModel<VideoModel>>> create(Map<String, String> signed) {
                return netService.getRecommendList(signed);
            }
        }, new NetResultCallback<BaseResponse<RecommendListDataModel<VideoModel>>>() {
            @Override
            public void onFailure(Throwable th) {
                callback.onFailure(th);
            }

            @Override
            public void onResponse(BaseResponse<RecommendListDataModel<VideoModel>> response) {
                normalizeRecommendedItems(response);
                callback.onResponse(response);
            }
        });
    }

    /**
     * Desktop feed cards carry the archive id as {@code id} (not {@code aid}),
     * and may carry non-video destinations. Fold {@code id} into {@code aid} so
     * playback, comments and the action dialog keep working, and drop cards
     * that expose neither an id nor a BV id.
     */
    private static void normalizeRecommendedItems(BaseResponse<RecommendListDataModel<VideoModel>> response) {
        if (response == null || response.getData() == null
                || response.getData().getItem() == null) {
            return;
        }
        ArrayList<VideoModel> items = response.getData().getItem();
        for (int i = items.size() - 1; i >= 0; i--) {
            VideoModel video = items.get(i);
            if (video == null) {
                items.remove(i);
                continue;
            }
            if (video.getAid() <= 0L && video.getId() > 0L) {
                video.setAid(video.getId());
            }
            if (video.getAid() <= 0L && TextUtils.isEmpty(video.getBvid())) {
                items.remove(i);
            }
        }
    }

    private interface SignedCallFactory<T> {
        Call<T> create(Map<String, String> signed);
    }

    private <T> void enqueueSignedGet(final Map<String, String> params,
            final SignedCallFactory<T> factory,
            final NetResultCallback<T> callback) {
        enqueueSignedGet(params, factory, callback, true);
    }

    /**
     * Runs one WBI-signed GET. Only a business {@code -403} (stale key) is
     * retried, exactly once, after refreshing the nav keys and re-signing.
     * Rate-limit and risk-control answers are never retried.
     */
    private <T> void enqueueSignedGet(final Map<String, String> params,
            final SignedCallFactory<T> factory,
            final NetResultCallback<T> callback,
            final boolean allowKeyRefresh) {
        withWbiKeys(new Runnable() {
            @Override
            public void run() {
                Map<String, String> signed = WbiCanonicalSigner.sign(
                        params, wbiImageKey, wbiSubKey, System.currentTimeMillis() / 1000L);
                factory.create(signed).enqueue(new Callback<T>() {
                    @Override
                    public void onFailure(Call<T> call, Throwable t) {
                        callback.onFailure(t);
                    }

                    @Override
                    public void onResponse(Call<T> call, Response<T> response) {
                        if (!response.isSuccessful()) {
                            callback.onFailure(new HttpException(response));
                            return;
                        }
                        T body = response.body();
                        if (allowKeyRefresh && businessCode(body) == -403) {
                            refreshWbiKeys(new Runnable() {
                                @Override
                                public void run() {
                                    enqueueSignedGet(params, factory, callback, false);
                                }
                            });
                            return;
                        }
                        callback.onResponse(body);
                    }
                });
            }
        });
    }

    private static int businessCode(Object body) {
        if (body instanceof BaseResponse) {
            return ((BaseResponse<?>) body).getCode();
        }
        return 0;
    }

    private void refreshWbiKeys(final Runnable action) {
        getUserDetailInfo(new NetResultCallback<BaseResponse<UserDetailInfoModel>>() {
            @Override
            public void onFailure(Throwable th) {
                action.run();
            }

            @Override
            public void onResponse(BaseResponse<UserDetailInfoModel> response) {
                if (response != null && response.getData() != null
                        && response.getData().getWbi_img() != null) {
                    setWbiInfo(response.getData().getWbi_img());
                }
                action.run();
            }
        });
    }

    public final void getRelatedVideo(Long l7, String str, final NetResultCallback<BaseResponse<List<VideoModel>>> callback) {
        this.netService.getRelated(l7, str).enqueue(new Callback<BaseResponse<List<VideoModel>>>() { // from class: com.xx.blbl.network.NetworkManager.getRelatedVideo.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<List<VideoModel>>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<List<VideoModel>>> call, Response<BaseResponse<List<VideoModel>>> response) {
                callback.onResponse((BaseResponse<List<VideoModel>>) response.body());
            }
        });
    }

    public final void getSearchHotWord(final NetResultCallback<HotWordWrapper> callback) {
        this.netService.retrieveHotWordForSearch("https://s.search.bilibili.com/main/hotword").enqueue(new Callback<HotWordWrapper>() { // from class: com.xx.blbl.network.NetworkManager.getSearchHotWord.1
            @Override // retrofit2.Callback
            public void onFailure(Call<HotWordWrapper> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<HotWordWrapper> call, Response<HotWordWrapper> response) {
                callback.onResponse((HotWordWrapper) response.body());
            }
        });
    }

    public final void getSearchSuggest(String term, final NetResultCallback<Base2Response<SearchSuggestWrapper>> callback) {
        this.netService.getSearchSuggest("https://s.search.bilibili.com/main/suggest", term, "v1").enqueue(new Callback<Base2Response<SearchSuggestWrapper>>() { // from class: com.xx.blbl.network.NetworkManager.getSearchSuggest.1
            @Override // retrofit2.Callback
            public void onFailure(Call<Base2Response<SearchSuggestWrapper>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<Base2Response<SearchSuggestWrapper>> call, Response<Base2Response<SearchSuggestWrapper>> response) {
                callback.onResponse((Base2Response<SearchSuggestWrapper>) response.body());
            }
        });
    }

    public final void getSeriesTimeLine(final NetResultCallback<GetTimeLineWrapper> callback) {
        this.netService.getSeriesTimeLine(1, 6, 6).enqueue(new Callback<GetTimeLineWrapper>() { // from class: com.xx.blbl.network.NetworkManager.getSeriesTimeLine.1
            @Override // retrofit2.Callback
            public void onFailure(Call<GetTimeLineWrapper> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<GetTimeLineWrapper> call, Response<GetTimeLineWrapper> response) {
                callback.onResponse((GetTimeLineWrapper) response.body());
            }
        });
    }

    public final String getServiceTime() {
        return this.serviceTime;
    }

    public final void getSubtitle(String url, final NetResultCallback<SubtitleResponse> callback) {
        this.netService.getSubtitle(url).enqueue(new Callback<SubtitleResponse>() { // from class: com.xx.blbl.network.NetworkManager.getSubtitle.1
            @Override // retrofit2.Callback
            public void onFailure(Call<SubtitleResponse> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<SubtitleResponse> call, Response<SubtitleResponse> response) {
                callback.onResponse((SubtitleResponse) response.body());
            }
        });
    }

    public final void getUserDetailInfo(final NetResultCallback<BaseResponse<UserDetailInfoModel>> callback) {
        this.netService.getUserDetailInfo().enqueue(new Callback<BaseResponse<UserDetailInfoModel>>() { // from class: com.xx.blbl.network.NetworkManager.getUserDetailInfo.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<UserDetailInfoModel>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<UserDetailInfoModel>> call, Response<BaseResponse<UserDetailInfoModel>> response) {
                callback.onResponse((BaseResponse<UserDetailInfoModel>) response.body());
            }
        });
    }

    public final void getUserDynamic(String userId, int i4, int i7, final NetResultCallback<BaseResponse<UserDynamicResponse>> callback) {
        this.netService.getUserDynamic(userId, i4, i7).enqueue(new Callback<BaseResponse<UserDynamicResponse>>() { // from class: com.xx.blbl.network.NetworkManager.getUserDynamic.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<UserDynamicResponse>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<UserDynamicResponse>> call, Response<BaseResponse<UserDynamicResponse>> response) {
                callback.onResponse((BaseResponse<UserDynamicResponse>) response.body());
            }
        });
    }

    public final void getUserInfo(final NetResultCallback<BaseResponse<UserInfoModel>> callback) {
        this.netService.getUserInfo().enqueue(new Callback<BaseResponse<UserInfoModel>>() { // from class: com.xx.blbl.network.NetworkManager.getUserInfo.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<UserInfoModel>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<UserInfoModel>> call, Response<BaseResponse<UserInfoModel>> response) {
                callback.onResponse((BaseResponse<UserInfoModel>) response.body());
            }
        });
    }

    public final void getUserSpace(String mid, final NetResultCallback<BaseResponse<UserSpaceInfo>> callback) {
        HashMap<String, String> map = new HashMap<>();
        map.put("mid", mid);
        map.put("platform", "web");
        map.put("web_location", "1550101");
        map.put("token", "");
        this.netService.getUserSpace(this.wbiGenerator.generatorWbi(map, this.wbiImageKey, this.wbiSubKey)).enqueue(new Callback<BaseResponse<UserSpaceInfo>>() { // from class: com.xx.blbl.network.NetworkManager.getUserSpace.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<UserSpaceInfo>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<UserSpaceInfo>> call, Response<BaseResponse<UserSpaceInfo>> response) {
                callback.onResponse((BaseResponse<UserSpaceInfo>) response.body());
            }
        });
    }

    public final void getUserStat(final NetResultCallback<BaseResponse<UserStatModel>> callback) {
        this.netService.getUserStat().enqueue(new Callback<BaseResponse<UserStatModel>>() { // from class: com.xx.blbl.network.NetworkManager.getUserStat.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<UserStatModel>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<UserStatModel>> call, Response<BaseResponse<UserStatModel>> response) {
                callback.onResponse((BaseResponse<UserStatModel>) response.body());
            }
        });
    }

    public final void getVideoComment(long j7, long j8, int i4, final NetResultCallback<Dm.DmSegMobileReply> callback) {
        this.netService.getVideoComment(1, j7, j8, i4).enqueue(new Callback<Dm.DmSegMobileReply>() { // from class: com.xx.blbl.network.NetworkManager.getVideoComment.1
            @Override // retrofit2.Callback
            public void onFailure(Call<Dm.DmSegMobileReply> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<Dm.DmSegMobileReply> call, Response<Dm.DmSegMobileReply> response) {
                callback.onResponse((Dm.DmSegMobileReply) response.body());
            }
        });
    }

    public final void getVideoCommentWbi(long j7, long j8, int i4, final NetResultCallback<Dm.DmSegMobileReply> callback) {
        HashMap<String, String> map = new HashMap<>();
        map.put("type", "1");
        map.put("oid", String.valueOf(j7));
        map.put("pid", String.valueOf(j8));
        map.put("segment_index", String.valueOf(i4));
        this.netService.getVideoCommentWbi(this.wbiGenerator.generatorWbi(map, this.wbiImageKey, this.wbiSubKey)).enqueue(new Callback<Dm.DmSegMobileReply>() { // from class: com.xx.blbl.network.NetworkManager.getVideoCommentWbi.1
            @Override // retrofit2.Callback
            public void onFailure(Call<Dm.DmSegMobileReply> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<Dm.DmSegMobileReply> call, Response<Dm.DmSegMobileReply> response) {
                callback.onResponse((Dm.DmSegMobileReply) response.body());
            }
        });
    }

    public final void getVideoDetail(Long l7, String str, final NetResultCallback<BaseResponse<VideoDetailModel>> callback) {
        if (TextUtils.isEmpty(str)) {
            str = null;
        } else {
            l7 = null;
        }
        this.netService.getVideoDetail(l7, str).enqueue(new Callback<BaseResponse<VideoDetailModel>>() { // from class: com.xx.blbl.network.NetworkManager.getVideoDetail.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<VideoDetailModel>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<VideoDetailModel>> call, Response<BaseResponse<VideoDetailModel>> response) {
                callback.onResponse((BaseResponse<VideoDetailModel>) response.body());
            }
        });
    }

    public final void getVideoEpisodes(@Query("season_id") Long l7, @Query("ep_id") Long l8, final NetResultCallback<Base2Response<EpisodesDetailModel>> callback) {
        this.netService.getVideoEpisodes(l7, l8).enqueue(new Callback<Base2Response<EpisodesDetailModel>>() { // from class: com.xx.blbl.network.NetworkManager.getVideoEpisodes.1
            @Override // retrofit2.Callback
            public void onFailure(Call<Base2Response<EpisodesDetailModel>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<Base2Response<EpisodesDetailModel>> call, Response<Base2Response<EpisodesDetailModel>> response) {
                callback.onResponse((Base2Response<EpisodesDetailModel>) response.body());
            }
        });
    }

    public final void getVideoPlayInfo(Long l7, String str, long j7, int i4, int i7, int i8, final NetResultCallback<BaseResponse<PlayInfoModel>> callback) {
        ArrayList<Cookie> arrayList = new ArrayList<Cookie>(this.cookiePersistor.loadAll());
        String str2 = null;
        if (!arrayList.isEmpty()) {
            for (Cookie c0939j : arrayList) {
                if ("SESSDATA".equals(c0939j.name())) {
                    str2 = c0939j.value();
                }
            }
        }
        this.netService.getVideoPlayInfo(l7, str, j7, i4, i7, i8, 0, str2).enqueue(new Callback<BaseResponse<PlayInfoModel>>() { // from class: com.xx.blbl.network.NetworkManager.getVideoPlayInfo.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<PlayInfoModel>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<PlayInfoModel>> call, Response<BaseResponse<PlayInfoModel>> response) {
                if (!response.isSuccessful()) {
                    callback.onFailure(new retrofit2.HttpException(response));
                    return;
                }
                Object obj = response.body();
                if (obj instanceof BaseResponse) {
                    BaseResponse baseResponse = (BaseResponse) obj;
                    Object data = baseResponse.getData();
                    if (data instanceof PlayInfoModel) {
                        PlayInfoModel playInfoModel = (PlayInfoModel) data;
                        NetworkManager.modifyCDNInPlayInfo(playInfoModel);
                        baseResponse.setData(playInfoModel);
                    }
                }
                callback.onResponse((BaseResponse<PlayInfoModel>) obj);
            }
        });
    }

    public final void getVideoPlayInfoWbi(Long l7, String str, long j7, int i4, int i7, int i8, final NetResultCallback<BaseResponse<PlayInfoModel>> callback) {
        ArrayList<Cookie> arrayList = new ArrayList<Cookie>(this.cookiePersistor.loadAll());
        String str2 = null;
        if (!arrayList.isEmpty()) {
            for (Cookie c0939j : arrayList) {
                if ("SESSDATA".equals(c0939j.name())) {
                    str2 = c0939j.value();
                }
            }
        }
        HashMap<String, String> map = new HashMap<>();
        if (l7 != null) {
            map.put("avid", String.valueOf(l7.longValue()));
        }
        if (str != null) {
            map.put("bvid", str);
        }
        map.put("cid", String.valueOf(j7));
        map.put("qn", String.valueOf(i4));
        map.put("fnver", "0");
        map.put("fnval", String.valueOf(i7));
        map.put("fourk", String.valueOf(i8));
        this.netService.getVideoPlayInfoWbi(this.wbiGenerator.generatorWbi(map, this.wbiImageKey, this.wbiSubKey)).enqueue(new Callback<BaseResponse<PlayInfoModel>>() { // from class: com.xx.blbl.network.NetworkManager.getVideoPlayInfoWbi.4
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<PlayInfoModel>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<PlayInfoModel>> call, Response<BaseResponse<PlayInfoModel>> response) {
                if (!response.isSuccessful()) {
                    callback.onFailure(new retrofit2.HttpException(response));
                    return;
                }
                Object obj = response.body();
                if (obj instanceof BaseResponse) {
                    BaseResponse baseResponse = (BaseResponse) obj;
                    Object data = baseResponse.getData();
                    if (data instanceof PlayInfoModel) {
                        PlayInfoModel playInfoModel = (PlayInfoModel) data;
                        NetworkManager.modifyCDNInPlayInfo(playInfoModel);
                        baseResponse.setData(playInfoModel);
                    }
                }
                callback.onResponse((BaseResponse<PlayInfoModel>) obj);
            }
        });
    }

    public final void getVideoPlayPgcInfo(Long l7, String str, Long l8, Long l9, int i4, int i7, int i8, final NetResultCallback<Base2Response<PlayInfoModel>> callback) {
        java.util.LinkedHashMap<String, String> params = new java.util.LinkedHashMap<>();
        if (l7 != null && l7.longValue() > 0L) {
            params.put("avid", String.valueOf(l7.longValue()));
        }
        if (!TextUtils.isEmpty(str)) {
            params.put("bvid", str);
        }
        if (l8 != null && l8.longValue() > 0L) {
            params.put("ep_id", String.valueOf(l8.longValue()));
        }
        if (l9 != null && l9.longValue() > 0L) {
            params.put("cid", String.valueOf(l9.longValue()));
        }
        params.put("qn", String.valueOf(i4));
        params.put("fnval", String.valueOf(i7));
        params.put("fourk", String.valueOf(i8));
        params.put("fnver", "0");
        params.put("from_client", "BROWSER");
        params.put("drm_tech_type", "2");
        params.put("web_location", "1315873");
        String referer = l8 != null && l8.longValue() > 0L
                ? "https://www.bilibili.com/bangumi/play/ep" + l8.longValue()
                : "https://www.bilibili.com";
        requestPgcPlayV2(params, referer, callback, true);
    }

    private void requestPgcPlayV2(final Map<String, String> params, final String referer,
            final NetResultCallback<Base2Response<PlayInfoModel>> callback,
            final boolean allowKeyRefresh) {
        withWbiKeys(new Runnable() {
            @Override
            public void run() {
                Map<String, String> signed = WbiCanonicalSigner.sign(
                        params, wbiImageKey, wbiSubKey, System.currentTimeMillis() / 1000L);
                netService.getVideoPlayPgcInfo(signed, referer).enqueue(new Callback<JsonObject>() {
                    @Override
                    public void onFailure(Call<JsonObject> call, Throwable t) {
                        callback.onFailure(t);
                    }

                    @Override
                    public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                        if (!response.isSuccessful()) {
                            callback.onFailure(new HttpException(response));
                            return;
                        }
                        JsonObject body = response.body();
                        if (allowKeyRefresh && pgcEnvelopeCode(body) == -403) {
                            refreshWbiKeys(new Runnable() {
                                @Override
                                public void run() {
                                    requestPgcPlayV2(params, referer, callback, false);
                                }
                            });
                            return;
                        }
                        Base2Response<PlayInfoModel> decoded;
                        try {
                            decoded = decodePgcPlayResponse(body);
                        } catch (RuntimeException error) {
                            callback.onFailure(error);
                            return;
                        }
                        if (decoded != null && decoded.getResult() != null) {
                            PlayInfoModel playInfoModel = decoded.getResult();
                            NetworkManager.modifyCDNInPlayInfo(playInfoModel);
                            decoded.setResult(playInfoModel);
                        }
                        callback.onResponse(decoded);
                    }
                });
            }
        });
    }

    private static int pgcEnvelopeCode(JsonObject body) {
        return jsonInt(body, "code");
    }

    private static int jsonInt(JsonObject object, String key) {
        if (object == null || !object.has(key) || object.get(key).isJsonNull()) {
            return 0;
        }
        try {
            return object.get(key).getAsInt();
        } catch (RuntimeException ignored) {
            return 0;
        }
    }

    /**
     * Normalizes the current PGC v2 envelope: the playable stream lives in
     * {@code result.video_info}, while a challenge keeps its own
     * {@code v_voucher} in {@code result} (or legacy {@code data}).
     */
    private Base2Response<PlayInfoModel> decodePgcPlayResponse(JsonObject body) {
        return decodePgcPlayResponse(body, gson);
    }

    static Base2Response<PlayInfoModel> decodePgcPlayResponse(JsonObject body, Gson gson) {
        if (body == null) {
            return null;
        }
        Base2Response<PlayInfoModel> response = new Base2Response<>();
        response.setCode(pgcEnvelopeCode(body));
        response.setMessage(body.has("message") && !body.get("message").isJsonNull()
                ? body.get("message").getAsString() : "");
        JsonObject result = objectField(body, "result");
        JsonObject info = objectField(result, "video_info");
        PlayInfoModel challenge = gson.fromJson(result, PlayInfoModel.class);
        if (challenge == null || !challenge.requiresVerification()) {
            PlayInfoModel dataChallenge = gson.fromJson(objectField(body, "data"), PlayInfoModel.class);
            if (dataChallenge != null && dataChallenge.requiresVerification()) {
                challenge = dataChallenge;
            }
        }
        if (challenge != null && challenge.requiresVerification()) {
            response.setResult(challenge);
        } else if (info != null) {
            response.setResult(gson.fromJson(info, PlayInfoModel.class));
            int innerCode = jsonInt(info, "code");
            if (innerCode != 0) {
                response.setCode(innerCode);
                if (info.has("message") && !info.get("message").isJsonNull()) {
                    response.setMessage(info.get("message").getAsString());
                }
            }
        } else if (hasPlaybackPayload(result)) {
            // Defensive path for a legacy-shaped body (result holds the stream
            // directly). The v2 endpoint nests it in result.video_info, but the
            // old envelope is still accepted so cached/stubbed answers keep working.
            response.setResult(gson.fromJson(result, PlayInfoModel.class));
        }
        return response;
    }

    private static boolean hasPlaybackPayload(JsonObject result) {
        return result != null
                && (result.has("dash") || result.has("durl") || result.has("quality")
                        || result.has("accept_quality"));
    }

    private static JsonObject objectField(JsonObject parent, String key) {
        if (parent == null || !parent.has(key) || !parent.get(key).isJsonObject()) {
            return null;
        }
        return parent.getAsJsonObject(key);
    }

    public final void getVideoPv(Long l7, String str, final NetResultCallback<BaseResponse<List<VideoPvModel>>> callback) {
        ApiService apiService = this.netService;
        if (l7 != null && l7.longValue() == 0) {
            l7 = null;
        }
        if (TextUtils.isEmpty(str)) {
            str = null;
        }
        apiService.getVideoPv(l7, str).enqueue(new Callback<BaseResponse<List<VideoPvModel>>>() { // from class: com.xx.blbl.network.NetworkManager.getVideoPv.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<List<VideoPvModel>>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<List<VideoPvModel>>> call, Response<BaseResponse<List<VideoPvModel>>> response) {
                callback.onResponse((BaseResponse<List<VideoPvModel>>) response.body());
            }
        });
    }

    public final void getVideosByNewChannel(long j7, String offset, int i4, final NetResultCallback<BaseResponse<GetVideoByChannelWrapper>> callback) {
        this.netService.getVideoByNewChannel(j7, 0, offset, i4).enqueue(new Callback<BaseResponse<GetVideoByChannelWrapper>>() { // from class: com.xx.blbl.network.NetworkManager.getVideosByNewChannel.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<GetVideoByChannelWrapper>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<GetVideoByChannelWrapper>> call, Response<BaseResponse<GetVideoByChannelWrapper>> response) {
                callback.onResponse((BaseResponse<GetVideoByChannelWrapper>) response.body());
            }
        });
    }

    public final void getWatchingNumber(Long l7, String str, long j7, final NetResultCallback<BaseResponse<WatchingTotalNumberModel>> callback) {
        this.netService.watchingTotalNumber(l7, str, j7).enqueue(new Callback<BaseResponse<WatchingTotalNumberModel>>() { // from class: com.xx.blbl.network.NetworkManager.getWatchingNumber.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<WatchingTotalNumberModel>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<WatchingTotalNumberModel>> call, Response<BaseResponse<WatchingTotalNumberModel>> response) {
                callback.onResponse((BaseResponse<WatchingTotalNumberModel>) response.body());
            }
        });
    }

    public final void getZoneInfo(final NetResultCallback<BaseResponse<ZoneModel>> callback) {
        this.netService.getZoneInfo().enqueue(new Callback<BaseResponse<ZoneModel>>() { // from class: com.xx.blbl.network.NetworkManager.getZoneInfo.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<ZoneModel>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<ZoneModel>> call, Response<BaseResponse<ZoneModel>> response) {
                callback.onResponse((BaseResponse<ZoneModel>) response.body());
            }
        });
    }

    public final void giveCoin(Long l7, String str, int i4, final NetResultCallback<BaseResponse<GiveCoinResultModel>> callback) {
        ArrayList<Cookie> arrayList = new ArrayList<Cookie>(this.cookiePersistor.loadAll());
        if (arrayList.isEmpty()) {
            callback.onFailure(new Throwable("No cookies"));
            return;
        }
        String str2 = "";
        for (Cookie c0939j : arrayList) {
            if ("bili_jct".equals(c0939j.name())) {
                str2 = c0939j.value();
            }
        }
        this.netService.giveCoin(l7, str, i4, 1, str2).enqueue(new Callback<BaseResponse<GiveCoinResultModel>>() { // from class: com.xx.blbl.network.NetworkManager.giveCoin.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<GiveCoinResultModel>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<GiveCoinResultModel>> call, Response<BaseResponse<GiveCoinResultModel>> response) {
                callback.onResponse((BaseResponse<GiveCoinResultModel>) response.body());
            }
        });
    }

    public final void hasCollection(Long l7, String str, final NetResultCallback<BaseResponse<CheckFavoriteModel>> callback) {
        if (l7 != null && l7.longValue() > 0L) {
            requestHasCollection(String.valueOf(l7.longValue()), callback);
            return;
        }
        if (TextUtils.isEmpty(str)) {
            callback.onFailure(new IllegalArgumentException("hasCollection requires aid or bvid"));
            return;
        }
        // Only a BV id was supplied. Resolve the numeric aid first: the
        // favoured endpoint accepts aid only, and sending a BV id as "aid"
        // silently reports "not favourited" for every video.
        getVideoDetail(null, str, new NetResultCallback<BaseResponse<VideoDetailModel>>() {
            @Override
            public void onFailure(Throwable error) {
                callback.onFailure(error);
            }

            @Override
            public void onResponse(BaseResponse<VideoDetailModel> response) {
                VideoModel video = response == null || response.getData() == null
                        ? null : response.getData().getView();
                long aid = video == null ? 0L : video.getAid();
                if (aid <= 0L) {
                    callback.onFailure(new IllegalStateException("Unable to resolve aid from bvid"));
                    return;
                }
                requestHasCollection(String.valueOf(aid), callback);
            }
        });
    }

    private void requestHasCollection(String aid, final NetResultCallback<BaseResponse<CheckFavoriteModel>> callback) {
        this.netService.hasCollection(aid).enqueue(new Callback<BaseResponse<CheckFavoriteModel>>() {
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<CheckFavoriteModel>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<CheckFavoriteModel>> call, Response<BaseResponse<CheckFavoriteModel>> response) {
                callback.onResponse((BaseResponse<CheckFavoriteModel>) response.body());
            }
        });
    }

    public final void hasGiveCoin(Long l7, String str, final NetResultCallback<BaseResponse<CheckGiveCoinModel>> callback) {
        this.netService.hasGiveCoin(l7, str).enqueue(new Callback<BaseResponse<CheckGiveCoinModel>>() { // from class: com.xx.blbl.network.NetworkManager.hasGiveCoin.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<CheckGiveCoinModel>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<CheckGiveCoinModel>> call, Response<BaseResponse<CheckGiveCoinModel>> response) {
                callback.onResponse((BaseResponse<CheckGiveCoinModel>) response.body());
            }
        });
    }

    public final void hasLike(Long l7, String str, final NetResultCallback<BaseResponse<Integer>> callback) {
        this.netService.hasLike(l7, str).enqueue(new Callback<BaseResponse<Integer>>() { // from class: com.xx.blbl.network.NetworkManager.hasLike.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<Integer>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<Integer>> call, Response<BaseResponse<Integer>> response) {
                callback.onResponse((BaseResponse<Integer>) response.body());
            }
        });
    }

    public final void like(Long l7, String str, int i4, final NetResultCallback<BaseResponse<Integer>> callback) {
        ArrayList<Cookie> arrayList = new ArrayList<Cookie>(this.cookiePersistor.loadAll());
        if (arrayList.isEmpty()) {
            callback.onFailure(new Throwable("No cookies"));
            return;
        }
        String str2 = "";
        for (Cookie c0939j : arrayList) {
            if ("bili_jct".equals(c0939j.name())) {
                str2 = c0939j.value();
            }
        }
        this.netService.like(l7, str, i4, str2).enqueue(new Callback<BaseResponse<Integer>>() { // from class: com.xx.blbl.network.NetworkManager.like.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<Integer>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<Integer>> call, Response<BaseResponse<Integer>> response) {
                callback.onResponse((BaseResponse<Integer>) response.body());
            }
        });
    }

    public final void loadCookie() {
        this.cookieCache.addAll(this.cookiePersistor.loadAll());
    }

    public final void playHeartbeat(VideoModel model, long j7, long j8, int i4, long j9, int i7, final NetResultCallback<BaseResponse<String>> callback) {
        boolean z7;
        FormBody.Builder vVar = new FormBody.Builder();
        boolean z8 = true;
        if (TextUtils.isEmpty(model.getBvid())) {
            z7 = false;
        } else {
            vVar.addEncoded(formEncode("bvid"), formEncode(model.getBvid()));
            z7 = true;
        }
        if (model.getAid() != 0) {
            vVar.addEncoded(formEncode("aid"), formEncode(String.valueOf(model.getAid())));
        } else {
            z8 = z7;
        }
        if (!z8) {
            callback.onFailure(new Throwable("Missing id"));
            return;
        }
        if (model.getCid() <= 0) {
            callback.onFailure(new Throwable("Missing cid"));
            return;
        }
        vVar.addEncoded(formEncode("cid"), formEncode(String.valueOf(model.getCid())));
        if (model.getEpid() != 0) {
            vVar.addEncoded(formEncode("epid"), formEncode(String.valueOf(model.getEpid())));
        }
        if (model.getSid() != 0) {
            vVar.addEncoded(formEncode("sid"), formEncode(String.valueOf(model.getSid())));
        }
        if (j7 != 0) {
            vVar.addEncoded(formEncode("mid"), formEncode(String.valueOf(j7)));
        }
        vVar.addEncoded(formEncode("played_time"), formEncode(String.valueOf(j8)));
        long startTsSec = j9 > 10_000_000_000L ? (j9 / 1000L) : j9;
        if (startTsSec > 0) {
            vVar.addEncoded(formEncode("start_ts"), formEncode(String.valueOf(startTsSec)));
        }
        vVar.addEncoded(formEncode("type"), formEncode((model.getEpid() == 0 && model.getSid() == 0) ? "3" : "4"));
        if (i7 != 0) {
            vVar.addEncoded(formEncode("sub_type"), formEncode(String.valueOf(i7)));
        }
        vVar.addEncoded(formEncode("refer_url"), formEncode("https://www.bilibili.com/"));
        vVar.addEncoded(formEncode("play_type"), formEncode(String.valueOf(i4)));
        ArrayList<Cookie> arrayList = new ArrayList<Cookie>(this.cookiePersistor.loadAll());
        if (arrayList.isEmpty()) {
            callback.onFailure(new Throwable("No cookies"));
            return;
        }
        String csrf = "";
        String sessdata = "";
        for (Cookie c0939j : arrayList) {
            if ("bili_jct".equals(c0939j.name())) {
                csrf = c0939j.value();
            } else if ("SESSDATA".equals(c0939j.name())) {
                sessdata = c0939j.value();
            }
        }
        if (TextUtils.isEmpty(sessdata) || TextUtils.isEmpty(csrf)) {
            callback.onFailure(new Throwable("Missing auth cookies"));
            return;
        }
        vVar.addEncoded(formEncode("csrf"), formEncode(csrf));
        this.netService.playVideoHeartbeat(vVar.build()).enqueue(new Callback<BaseResponse<String>>() { // from class: com.xx.blbl.network.NetworkManager.playHeartbeat.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<String>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<String>> call, Response<BaseResponse<String>> response) {
                callback.onResponse((BaseResponse<String>) response.body());
            }
        });
    }

    public final void refreshUA() {
        this.currentUA = UserAgents.random();
        AppController appControllerA = AppController.accessor.get();
        String value = this.currentUA;
        appControllerA.getSharedPreferences("BLBL", 0).edit().putString("currentUA", value).apply();
    }

    public final void searchAll(String keyword, final NetResultCallback<BaseResponse<SearchAllResponseData>> callback) {
        this.netService.searchAll(keyword, "pc", 0, 20, 1).enqueue(new Callback<BaseResponse<SearchAllResponseData>>() { // from class: com.xx.blbl.network.NetworkManager.searchAll.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<SearchAllResponseData>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<SearchAllResponseData>> call, Response<BaseResponse<SearchAllResponseData>> response) {
                callback.onResponse((BaseResponse<SearchAllResponseData>) response.body());
            }
        });
    }

    public final void searchAllWbi(String keyword, final NetResultCallback<BaseResponse<SearchAllResponseData>> callback) {
        HashMap<String, String> map = new HashMap<>();
        map.put("keyword", keyword);
        map.put("platform", "pc");
        map.put("highlight", "0");
        map.put("page_size", "42");
        map.put("page", "1");
        map.put("__refresh__", "true");
        map.put("order", "click");
        map.put("web_location", "1430654");
        map.put("source_tag", "3");
        this.netService.searchAllWbi(this.wbiGenerator.generatorWbi(map, this.wbiImageKey, this.wbiSubKey)).enqueue(new Callback<BaseResponse<SearchAllResponseData>>() { // from class: com.xx.blbl.network.NetworkManager.searchAllWbi.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<SearchAllResponseData>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<SearchAllResponseData>> call, Response<BaseResponse<SearchAllResponseData>> response) {
                callback.onResponse((BaseResponse<SearchAllResponseData>) response.body());
            }
        });
    }

    public final void searchByType(SearchType searchType, String keyword, int i4, String order, final NetResultCallback<BaseResponse<SearchResponseWrapper>> callback) {
        searchByType(searchType, keyword, i4, order, 0, 0, callback);
    }

    public final void searchByType(SearchType searchType, String keyword, int i4, String order, int duration, int tids, final NetResultCallback<BaseResponse<SearchResponseWrapper>> callback) {
        this.netService.searchByType(searchType.getValue(), keyword, order, duration, tids, i4, 20, "pc", 0).enqueue(new Callback<BaseResponse<SearchResponseWrapper>>() { // from class: com.xx.blbl.network.NetworkManager.searchByType.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<SearchResponseWrapper>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<SearchResponseWrapper>> call, Response<BaseResponse<SearchResponseWrapper>> response) {
                callback.onResponse((BaseResponse<SearchResponseWrapper>) response.body());
            }
        });
    }

    public final void searchByTypeWbi(SearchType searchType, String keyword, int i4, String order, final NetResultCallback<BaseResponse<SearchResponseWrapper>> callback) {
        HashMap<String, String> map = new HashMap<>();
        map.put("search_type", searchType.getValue());
        map.put("keyword", keyword);
        map.put("order", order);
        map.put("web_location", "1430654");
        map.put("duration", "0");
        map.put("tids", "0");
        map.put("page", String.valueOf(i4));
        map.put("page_size", "42");
        map.put("platform", "pc");
        map.put("highlight", "0");
        this.netService.searchByTypeWbi(this.wbiGenerator.generatorWbi(map, this.wbiImageKey, this.wbiSubKey)).enqueue(new Callback<BaseResponse<SearchResponseWrapper>>() { // from class: com.xx.blbl.network.NetworkManager.searchByTypeWbi.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<SearchResponseWrapper>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<SearchResponseWrapper>> call, Response<BaseResponse<SearchResponseWrapper>> response) {
                callback.onResponse((BaseResponse<SearchResponseWrapper>) response.body());
            }
        });
    }

    public final void setServiceTime(String str) {
        this.serviceTime = str;
    }

    public final void setWbiInfo(WbiImage wbiImage) {
        if (wbiImage == null) {
            return;
        }
        if (!TextUtils.isEmpty(wbiImage.getImg_url())) {
            String key = WbiCanonicalSigner.keyFromUrl(wbiImage.getImg_url());
            if (!key.isEmpty()) {
                this.wbiImageKey = key;
            }
        }
        if (!TextUtils.isEmpty(wbiImage.getSub_url())) {
            String key = WbiCanonicalSigner.keyFromUrl(wbiImage.getSub_url());
            if (!key.isEmpty()) {
                this.wbiSubKey = key;
            }
        }
    }

    public final void signOut(final NetResultCallback<BaseResponse<SignOutModel>> callback) {
        MediaType uVarF;
        ArrayList<Cookie> arrayList = new ArrayList<Cookie>(this.cookiePersistor.loadAll());
        if (arrayList.isEmpty()) {
            callback.onFailure(new Throwable("No cookies"));
            return;
        }
        String str = "";
        for (Cookie c0939j : arrayList) {
            if ("bili_jct".equals(c0939j.name())) {
                str = c0939j.value();
            }
        }
        if (TextUtils.isEmpty(str)) {
            callback.onFailure(new Throwable("Missing bilibili csrf"));
            return;
        }
        String strN = "biliCSRF=" + str;
        try {
            uVarF = MediaType.get("application/x-www-form-urlencoded; charset=utf-8");
        } catch (IllegalArgumentException unused) {
            uVarF = null;
        }
        this.netService.signOut("https://passport.bilibili.com/login/exit/v2", RequestBody.create(strN, uVarF)).enqueue(new Callback<BaseResponse<SignOutModel>>() { // from class: com.xx.blbl.network.NetworkManager.signOut.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<SignOutModel>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<SignOutModel>> call, Response<BaseResponse<SignOutModel>> response) {
                callback.onResponse((BaseResponse<SignOutModel>) response.body());
            }
        });
    }

    public final void tripleAction(Long l7, String str, final NetResultCallback<BaseResponse<TripleActionResultModel>> callback) {
        ArrayList<Cookie> arrayList = new ArrayList<Cookie>(this.cookiePersistor.loadAll());
        if (arrayList.isEmpty()) {
            callback.onFailure(new Throwable("No cookies"));
            return;
        }
        String str2 = "";
        for (Cookie c0939j : arrayList) {
            if ("bili_jct".equals(c0939j.name())) {
                str2 = c0939j.value();
            }
        }
        this.netService.tripleAction(l7, str, str2).enqueue(new Callback<BaseResponse<TripleActionResultModel>>() { // from class: com.xx.blbl.network.NetworkManager.tripleAction.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseResponse<TripleActionResultModel>> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseResponse<TripleActionResultModel>> call, Response<BaseResponse<TripleActionResultModel>> response) {
                callback.onResponse((BaseResponse<TripleActionResultModel>) response.body());
            }
        });
    }

    public final void userRelationModify(String targetMid, int i4, final NetResultCallback<BaseBaseResponse> callback) {
        ArrayList<Cookie> arrayList = new ArrayList<Cookie>(this.cookiePersistor.loadAll());
        if (arrayList.isEmpty()) {
            callback.onFailure(new Throwable("No cookies"));
            return;
        }
        String str = "";
        for (Cookie c0939j : arrayList) {
            if ("bili_jct".equals(c0939j.name())) {
                str = c0939j.value();
            }
        }
        FormBody.Builder vVar = new FormBody.Builder();
        vVar.addEncoded(formEncode("fid"), formEncode(targetMid));
        vVar.addEncoded(formEncode("act"), formEncode(String.valueOf(i4)));
        vVar.addEncoded(formEncode("csrf"), formEncode(str));
        vVar.addEncoded(formEncode("re_src"), formEncode("14"));
        this.netService.userRelationModify(vVar.build()).enqueue(new Callback<BaseBaseResponse>() { // from class: com.xx.blbl.network.NetworkManager.userRelationModify.1
            @Override // retrofit2.Callback
            public void onFailure(Call<BaseBaseResponse> call, Throwable t7) {
                callback.onFailure(t7);
            }

            @Override // retrofit2.Callback
            public void onResponse(Call<BaseBaseResponse> call, Response<BaseBaseResponse> response) {
                callback.onResponse((BaseBaseResponse) response.body());
            }
        });
    }

    private String readCsrfToken() {
        ArrayList<Cookie> cookies = new ArrayList<Cookie>(this.cookiePersistor.loadAll());
        for (Cookie cookie : cookies) {
            if ("bili_jct".equals(cookie.name())) {
                String value = cookie.value();
                if (value != null && !value.trim().isEmpty()) {
                    return value.trim();
                }
            }
        }
        return null;
    }

    private void enqueueBaseMutation(Call<BaseBaseResponse> call, final NetResultCallback<BaseBaseResponse> callback) {
        call.enqueue(new Callback<BaseBaseResponse>() {
            @Override
            public void onFailure(Call<BaseBaseResponse> c, Throwable t) {
                if (callback != null) {
                    callback.onFailure(t);
                }
            }

            @Override
            public void onResponse(Call<BaseBaseResponse> c, Response<BaseBaseResponse> response) {
                if (callback != null) {
                    callback.onResponse(response != null ? response.body() : null);
                }
            }
        });
    }

    public final void addLaterWatch(long aid, String bvid, final NetResultCallback<BaseBaseResponse> callback) {
        String csrf = readCsrfToken();
        if (csrf == null) {
            if (callback != null) callback.onFailure(new IllegalStateException("Missing CSRF token"));
            return;
        }
        FormBody.Builder body = new FormBody.Builder();
        if (aid > 0L) {
            body.add("aid", String.valueOf(aid));
        } else if (bvid != null && !bvid.trim().isEmpty()) {
            body.add("bvid", bvid.trim());
        } else {
            if (callback != null) callback.onFailure(new IllegalArgumentException("Missing aid/bvid"));
            return;
        }
        body.add("csrf", csrf);
        enqueueBaseMutation(this.netService.addLaterWatch(body.build()), callback);
    }

    public final void deleteLaterWatch(long aid, final NetResultCallback<BaseBaseResponse> callback) {
        String csrf = readCsrfToken();
        if (csrf == null || aid <= 0L) {
            if (callback != null) callback.onFailure(new IllegalStateException("Missing CSRF or aid"));
            return;
        }
        FormBody.Builder body = new FormBody.Builder()
                .add("aid", String.valueOf(aid))
                .add("csrf", csrf);
        enqueueBaseMutation(this.netService.deleteLaterWatch(body.build()), callback);
    }

    public final void clearLaterWatch(final NetResultCallback<BaseBaseResponse> callback) {
        String csrf = readCsrfToken();
        if (csrf == null) {
            if (callback != null) callback.onFailure(new IllegalStateException("Missing CSRF token"));
            return;
        }
        FormBody.Builder body = new FormBody.Builder().add("csrf", csrf);
        enqueueBaseMutation(this.netService.clearLaterWatch(body.build()), callback);
    }

    public final void deleteHistoryItem(String kidKey, final NetResultCallback<BaseBaseResponse> callback) {
        String csrf = readCsrfToken();
        if (csrf == null || kidKey == null || kidKey.trim().isEmpty()) {
            if (callback != null) callback.onFailure(new IllegalStateException("Missing CSRF or kid"));
            return;
        }
        FormBody.Builder body = new FormBody.Builder()
                .add("kid", kidKey.trim())
                .add("jsonp", "jsonp")
                .add("csrf", csrf);
        enqueueBaseMutation(this.netService.deleteHistoryItem(body.build()), callback);
    }

    public final void clearHistory(final NetResultCallback<BaseBaseResponse> callback) {
        String csrf = readCsrfToken();
        if (csrf == null) {
            if (callback != null) callback.onFailure(new IllegalStateException("Missing CSRF token"));
            return;
        }
        FormBody.Builder body = new FormBody.Builder()
                .add("jsonp", "jsonp")
                .add("csrf", csrf);
        enqueueBaseMutation(this.netService.clearHistory(body.build()), callback);
    }
}
