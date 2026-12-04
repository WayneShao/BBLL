package com.xx.blbl.network.response;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * One comment from {@code /x/v2/reply/wbi/main} or {@code /x/v2/reply/reply}.
 *
 * <p>Both endpoints share the same item shape.  The numeric id fields are kept
 * together with their {@code *_str} counterparts because Bilibili emits either
 * form depending on the endpoint, and the string form must win when present:
 * a 64-bit id can lose precision in JavaScript-style clients and the server
 * uses the string to identify the exact reply.</p>
 */
public final class CommentItemModel implements Serializable {

    @SerializedName("rpid")
    private long rpid;

    @SerializedName("rpid_str")
    private String rpidStr;

    @SerializedName("root")
    private long root;

    @SerializedName("root_str")
    private String rootStr;

    @SerializedName("parent")
    private long parent;

    @SerializedName("parent_str")
    private String parentStr;

    @SerializedName("ctime")
    private long ctime;

    @SerializedName("like")
    private int like;

    @SerializedName("rcount")
    private int rcount;

    @SerializedName("count")
    private int count;

    @SerializedName("state")
    private int state;

    @SerializedName("invisible")
    private boolean invisible;

    @SerializedName("member")
    private Member member;

    @SerializedName("content")
    private Content content;

    @SerializedName("replies")
    private List<CommentItemModel> replies;

    @SerializedName("top_replies")
    private List<CommentItemModel> topReplies;

    @SerializedName("top")
    private Top top;

    @SerializedName("upper")
    private Upper upper;

    public long getRpid() {
        return rpid;
    }

    public void setRpid(long rpid) {
        this.rpid = rpid;
    }

    public String getRpidStr() {
        return rpidStr;
    }

    public void setRpidStr(String rpidStr) {
        this.rpidStr = rpidStr;
    }

    public long getRoot() {
        return root;
    }

    public void setRoot(long root) {
        this.root = root;
    }

    public String getRootStr() {
        return rootStr;
    }

    public void setRootStr(String rootStr) {
        this.rootStr = rootStr;
    }

    public long getParent() {
        return parent;
    }

    public void setParent(long parent) {
        this.parent = parent;
    }

    public String getParentStr() {
        return parentStr;
    }

    public void setParentStr(String parentStr) {
        this.parentStr = parentStr;
    }

    public long getCtime() {
        return ctime;
    }

    public void setCtime(long ctime) {
        this.ctime = ctime;
    }

    public int getLike() {
        return like;
    }

    public void setLike(int like) {
        this.like = like;
    }

    public int getRcount() {
        return rcount;
    }

    public void setRcount(int rcount) {
        this.rcount = rcount;
    }

    public int getCount() {
        return count;
    }

    public void setCount(int count) {
        this.count = count;
    }

    public int getState() {
        return state;
    }

    public void setState(int state) {
        this.state = state;
    }

    public boolean isInvisible() {
        return invisible;
    }

    public void setInvisible(boolean invisible) {
        this.invisible = invisible;
    }

    public Member getMember() {
        return member;
    }

    public void setMember(Member member) {
        this.member = member;
    }

    public Content getContent() {
        return content;
    }

    public void setContent(Content content) {
        this.content = content;
    }

    public List<CommentItemModel> getReplies() {
        return replies;
    }

    public void setReplies(List<CommentItemModel> replies) {
        this.replies = replies;
    }

    public List<CommentItemModel> getTopReplies() {
        return topReplies;
    }

    public void setTopReplies(List<CommentItemModel> topReplies) {
        this.topReplies = topReplies;
    }

    public Top getTop() {
        return top;
    }

    public void setTop(Top top) {
        this.top = top;
    }

    public Upper getUpper() {
        return upper;
    }

    public void setUpper(Upper upper) {
        this.upper = upper;
    }

    /**
     * Reply id as a string, preferring {@code rpid_str}.
     *
     * @return a non-null id, or an empty string when the item has no id
     */
    public String effectiveRpid() {
        if (rpidStr != null && !rpidStr.isEmpty()) {
            return rpidStr;
        }
        return rpid > 0 ? Long.toString(rpid) : "";
    }

    /**
     * Reply count for the root comment, preferring {@code rcount} and falling
     * back to {@code count}.
     */
    public int effectiveReplyCount() {
        return rcount != 0 ? rcount : count;
    }

    /** Author name, or an empty string when the member is missing. */
    public String effectiveAuthor() {
        return member == null || member.getUname() == null ? "" : member.getUname();
    }

    /** Comment body, or an empty string when the content is missing. */
    public String effectiveMessage() {
        return content == null || content.getMessage() == null ? "" : content.getMessage();
    }

    /**
     * Merges {@code top_replies} and {@code replies}, keeping the pinned
     * comments first and removing duplicate rpids.
     *
     * <p>Null lists and null entries are skipped.  Items without any id are
     * kept because they cannot be proven duplicates.</p>
     */
    public List<CommentItemModel> collectPinnedAndReplies() {
        List<CommentItemModel> merged = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        appendUnique(merged, seen, topReplies);
        appendUnique(merged, seen, replies);
        if (merged.isEmpty()) {
            return Collections.emptyList();
        }
        return Collections.unmodifiableList(merged);
    }

    private static void appendUnique(List<CommentItemModel> target, Set<String> seen,
            List<CommentItemModel> source) {
        if (source == null) {
            return;
        }
        for (CommentItemModel item : source) {
            if (item == null) {
                continue;
            }
            String id = item.effectiveRpid();
            if (id.isEmpty() || seen.add(id)) {
                target.add(item);
            }
        }
    }

    @Override
    public String toString() {
        return "CommentItemModel(rpid=" + effectiveRpid()
                + ", author='" + effectiveAuthor() + "'"
                + ", replies=" + effectiveReplyCount() + ')';
    }

    /** Comment author. */
    public static final class Member implements Serializable {
        @SerializedName("uname")
        private String uname;

        @SerializedName("avatar")
        private String avatar;

        @SerializedName("mid")
        private long mid;

        public String getUname() {
            return uname;
        }

        public void setUname(String uname) {
            this.uname = uname;
        }

        public String getAvatar() {
            return avatar;
        }

        public void setAvatar(String avatar) {
            this.avatar = avatar;
        }

        public long getMid() {
            return mid;
        }

        public void setMid(long mid) {
            this.mid = mid;
        }
    }

    /** Comment body. */
    public static final class Content implements Serializable {
        @SerializedName("message")
        private String message;

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }
    }

    /** Pinned-comment flags on the main reply page. */
    public static final class Top implements Serializable {
        @SerializedName("upper")
        private int upper;

        @SerializedName("admin")
        private int admin;

        @SerializedName("vote")
        private int vote;

        public int getUpper() {
            return upper;
        }

        public void setUpper(int upper) {
            this.upper = upper;
        }

        public int getAdmin() {
            return admin;
        }

        public void setAdmin(int admin) {
            this.admin = admin;
        }

        public int getVote() {
            return vote;
        }

        public void setVote(int vote) {
            this.vote = vote;
        }
    }

    /** Uploader flag on a comment. */
    public static final class Upper implements Serializable {
        @SerializedName("top")
        private int top;

        public int getTop() {
            return top;
        }

        public void setTop(int top) {
            this.top = top;
        }
    }
}
