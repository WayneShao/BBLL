package com.xx.blbl.network.response;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;
import java.util.Collections;
import java.util.List;

/**
 * {@code data} payload of {@code GET /xlive/web-room/v2/index/getRoomPlayInfo}.
 *
 * <p>The response is the FLV/HLS play-info document used by the live player.
 * Only fields the TV client reads are modelled; every getter is null-safe so a
 * truncated or offline answer can be consumed without extra guards.</p>
 */
public final class LiveRoomPlayInfoV2Response implements Serializable {

    @SerializedName("room_id")
    private long roomId;

    @SerializedName("short_id")
    private long shortId;

    @SerializedName("uid")
    private long uid;

    @SerializedName("live_status")
    private int liveStatus;

    @SerializedName("playurl_info")
    private PlayurlInfo playurlInfo;

    public long getRoomId() {
        return roomId;
    }

    public void setRoomId(long roomId) {
        this.roomId = roomId;
    }

    public long getShortId() {
        return shortId;
    }

    public void setShortId(long shortId) {
        this.shortId = shortId;
    }

    public long getUid() {
        return uid;
    }

    public void setUid(long uid) {
        this.uid = uid;
    }

    public int getLiveStatus() {
        return liveStatus;
    }

    public void setLiveStatus(int liveStatus) {
        this.liveStatus = liveStatus;
    }

    public PlayurlInfo getPlayurlInfo() {
        PlayurlInfo current = playurlInfo;
        return current == null ? new PlayurlInfo() : current;
    }

    public void setPlayurlInfo(PlayurlInfo playurlInfo) {
        this.playurlInfo = playurlInfo;
    }

    /** {@code playurl_info} container. */
    public static final class PlayurlInfo implements Serializable {

        @SerializedName("conf_json")
        private String confJson = "";

        @SerializedName("playurl")
        private Playurl playurl;

        public String getConfJson() {
            return confJson == null ? "" : confJson;
        }

        public void setConfJson(String confJson) {
            this.confJson = confJson;
        }

        public Playurl getPlayurl() {
            Playurl current = playurl;
            return current == null ? new Playurl() : current;
        }

        public void setPlayurl(Playurl playurl) {
            this.playurl = playurl;
        }
    }

    /** {@code playurl_info.playurl} container. */
    public static final class Playurl implements Serializable {

        @SerializedName("cid")
        private long cid;

        @SerializedName("g_qn_desc")
        private List<QualityDescription> gQnDesc;

        @SerializedName("stream")
        private List<Stream> streams;

        public long getCid() {
            return cid;
        }

        public void setCid(long cid) {
            this.cid = cid;
        }

        /** {@code g_qn_desc}: quality id to human readable label. */
        public List<QualityDescription> getQualityDescriptions() {
            List<QualityDescription> current = gQnDesc;
            return current == null ? Collections.<QualityDescription>emptyList() : current;
        }

        public List<QualityDescription> getGQnDesc() {
            return getQualityDescriptions();
        }

        public void setQualityDescriptions(List<QualityDescription> descriptions) {
            this.gQnDesc = descriptions;
        }

        public void setGQnDesc(List<QualityDescription> descriptions) {
            this.gQnDesc = descriptions;
        }

        public List<Stream> getStreams() {
            List<Stream> current = streams;
            return current == null ? Collections.<Stream>emptyList() : current;
        }

        public List<Stream> getStream() {
            return getStreams();
        }

        public void setStreams(List<Stream> streams) {
            this.streams = streams;
        }

        public void setStream(List<Stream> streams) {
            this.streams = streams;
        }
    }

    /** One {@code g_qn_desc} entry. */
    public static final class QualityDescription implements Serializable {

        @SerializedName("qn")
        private int qn;

        @SerializedName("desc")
        private String desc = "";

        @SerializedName("hdr_desc")
        private String hdrDesc = "";

        @SerializedName("attr_desc")
        private String attrDesc = "";

        public int getQn() {
            return qn;
        }

        public void setQn(int qn) {
            this.qn = qn;
        }

        public String getDesc() {
            return desc == null ? "" : desc;
        }

        public void setDesc(String desc) {
            this.desc = desc;
        }

        public String getHdrDesc() {
            return hdrDesc == null ? "" : hdrDesc;
        }

        public void setHdrDesc(String hdrDesc) {
            this.hdrDesc = hdrDesc;
        }

        public String getAttrDesc() {
            return attrDesc == null ? "" : attrDesc;
        }

        public void setAttrDesc(String attrDesc) {
            this.attrDesc = attrDesc;
        }

        @Override
        public String toString() {
            return "QualityDescription(qn=" + qn + ", desc='" + getDesc() + "')";
        }
    }

    /** A delivery protocol, e.g. {@code http_stream} or {@code http_hls}. */
    public static final class Stream implements Serializable {

        @SerializedName("protocol_name")
        private String protocolName = "";

        @SerializedName("format")
        private List<Format> formats;

        public String getProtocolName() {
            return protocolName == null ? "" : protocolName;
        }

        public void setProtocolName(String protocolName) {
            this.protocolName = protocolName;
        }

        public List<Format> getFormats() {
            List<Format> current = formats;
            return current == null ? Collections.<Format>emptyList() : current;
        }

        public List<Format> getFormat() {
            return getFormats();
        }

        public void setFormats(List<Format> formats) {
            this.formats = formats;
        }

        public void setFormat(List<Format> formats) {
            this.formats = formats;
        }
    }

    /** A container format, e.g. {@code flv} or {@code ts}. */
    public static final class Format implements Serializable {

        @SerializedName("format_name")
        private String formatName = "";

        @SerializedName("codec")
        private List<Codec> codecs;

        public String getFormatName() {
            return formatName == null ? "" : formatName;
        }

        public void setFormatName(String formatName) {
            this.formatName = formatName;
        }

        public List<Codec> getCodecs() {
            List<Codec> current = codecs;
            return current == null ? Collections.<Codec>emptyList() : current;
        }

        public List<Codec> getCodec() {
            return getCodecs();
        }

        public void setCodecs(List<Codec> codecs) {
            this.codecs = codecs;
        }

        public void setCodec(List<Codec> codecs) {
            this.codecs = codecs;
        }
    }

    /** One codec entry inside a format. */
    public static final class Codec implements Serializable {

        @SerializedName("codec_name")
        private String codecName = "";

        @SerializedName("current_qn")
        private int currentQn;

        @SerializedName("accept_qn")
        private List<Integer> acceptQn;

        @SerializedName("base_url")
        private String baseUrl = "";

        @SerializedName("url_info")
        private List<UrlInfo> urlInfo;

        public String getCodecName() {
            return codecName == null ? "" : codecName;
        }

        public void setCodecName(String codecName) {
            this.codecName = codecName;
        }

        public int getCurrentQn() {
            return currentQn;
        }

        public void setCurrentQn(int currentQn) {
            this.currentQn = currentQn;
        }

        public List<Integer> getAcceptQn() {
            List<Integer> current = acceptQn;
            return current == null ? Collections.<Integer>emptyList() : current;
        }

        public void setAcceptQn(List<Integer> acceptQn) {
            this.acceptQn = acceptQn;
        }

        public String getBaseUrl() {
            return baseUrl == null ? "" : baseUrl;
        }

        public void setBaseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
        }

        public List<UrlInfo> getUrlInfo() {
            List<UrlInfo> current = urlInfo;
            return current == null ? Collections.<UrlInfo>emptyList() : current;
        }

        public void setUrlInfo(List<UrlInfo> urlInfo) {
            this.urlInfo = urlInfo;
        }
    }

    /** One CDN line: {@code host + base_url + extra}. */
    public static final class UrlInfo implements Serializable {

        @SerializedName("host")
        private String host = "";

        @SerializedName("extra")
        private String extra = "";

        public String getHost() {
            return host == null ? "" : host;
        }

        public void setHost(String host) {
            this.host = host;
        }

        public String getExtra() {
            return extra == null ? "" : extra;
        }

        public void setExtra(String extra) {
            this.extra = extra;
        }
    }
}
