package com.xx.blbl.network.response;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;

/**
 * One entry of {@code /x/polymer/web-dynamic/v1/feed/all}.
 *
 * <p>Kept separate from {@link AllDynamicResponse}: the all-dynamic endpoint
 * answers with a different payload, including string ids and a nested
 * {@code modules} tree.  Only the fields the playback feed needs are modelled.</p>
 */
public final class DynamicFeedItemModel implements Serializable {

    private static final long serialVersionUID = 1L;

    @SerializedName("id_str")
    private String id_str = "";

    @SerializedName("type")
    private String type = "";

    @SerializedName("modules")
    private Modules modules;

    public String getId_str() {
        return id_str;
    }

    public String getType() {
        return type;
    }

    public Modules getModules() {
        return modules;
    }

    public static final class Modules implements Serializable {

        private static final long serialVersionUID = 1L;

        @SerializedName("module_author")
        private ModuleAuthor module_author;

        @SerializedName("module_dynamic")
        private ModuleDynamic module_dynamic;

        public ModuleAuthor getModule_author() {
            return module_author;
        }

        public ModuleDynamic getModule_dynamic() {
            return module_dynamic;
        }
    }

    public static final class ModuleAuthor implements Serializable {

        private static final long serialVersionUID = 1L;

        @SerializedName("mid")
        private long mid;

        @SerializedName("name")
        private String name = "";

        @SerializedName("face")
        private String face = "";

        @SerializedName("pub_ts")
        private long pub_ts;

        public long getMid() {
            return mid;
        }

        public String getName() {
            return name;
        }

        public String getFace() {
            return face;
        }

        public long getPub_ts() {
            return pub_ts;
        }
    }

    public static final class ModuleDynamic implements Serializable {

        private static final long serialVersionUID = 1L;

        @SerializedName("major")
        private Major major;

        public Major getMajor() {
            return major;
        }
    }

    public static final class Major implements Serializable {

        private static final long serialVersionUID = 1L;

        @SerializedName("type")
        private String type = "";

        @SerializedName("archive")
        private Archive archive;

        @SerializedName("pgc")
        private Pgc pgc;

        public String getType() {
            return type;
        }

        public Archive getArchive() {
            return archive;
        }

        public Pgc getPgc() {
            return pgc;
        }
    }

    public static final class Archive implements Serializable {

        private static final long serialVersionUID = 1L;

        @SerializedName("aid")
        private String aid = "";

        @SerializedName("bvid")
        private String bvid = "";

        @SerializedName("title")
        private String title = "";

        @SerializedName("cover")
        private String cover = "";

        @SerializedName("desc")
        private String desc = "";

        @SerializedName("duration_text")
        private String duration_text = "";

        @SerializedName("stat")
        private ArchiveStat stat;

        public String getAid() {
            return aid;
        }

        public String getBvid() {
            return bvid;
        }

        public String getTitle() {
            return title;
        }

        public String getCover() {
            return cover;
        }

        public String getDesc() {
            return desc;
        }

        public String getDuration_text() {
            return duration_text;
        }

        public ArchiveStat getStat() {
            return stat;
        }
    }

    public static final class ArchiveStat implements Serializable {

        private static final long serialVersionUID = 1L;

        @SerializedName("play")
        private String play = "";

        @SerializedName("danmaku")
        private String danmaku = "";

        public String getPlay() {
            return play;
        }

        public String getDanmaku() {
            return danmaku;
        }
    }

    public static final class Pgc implements Serializable {

        private static final long serialVersionUID = 1L;

        @SerializedName("epid")
        private long epid;

        @SerializedName("season_id")
        private long season_id;

        @SerializedName("title")
        private String title = "";

        @SerializedName("cover")
        private String cover = "";

        @SerializedName("duration")
        private long duration;

        @SerializedName("duration_text")
        private String duration_text = "";

        public long getEpid() {
            return epid;
        }

        public long getSeason_id() {
            return season_id;
        }

        public String getTitle() {
            return title;
        }

        public String getCover() {
            return cover;
        }

        public long getDuration() {
            return duration;
        }

        public String getDuration_text() {
            return duration_text;
        }
    }
}
