package com.xx.blbl.network.response;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;
import java.util.Collections;
import java.util.List;

/**
 * Envelope shared by {@code /x/v2/reply/wbi/main} and
 * {@code /x/v2/reply/reply}.
 *
 * <p>The main endpoint returns {@code data.cursor}, {@code data.top_replies}
 * and {@code data.replies}; the reply endpoint returns {@code data.page},
 * {@code data.replies} and {@code data.root}.  Both shapes are represented by
 * {@link CommentData}, so one Retrofit return type serves the two calls.</p>
 */
public final class VideoCommentsResponse implements Serializable {

    @SerializedName("code")
    private int code;

    @SerializedName("message")
    private String message = "";

    @SerializedName("ttl")
    private int ttl;

    @SerializedName("data")
    private CommentData data;

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public int getTtl() {
        return ttl;
    }

    public void setTtl(int ttl) {
        this.ttl = ttl;
    }

    public CommentData getData() {
        return data;
    }

    public void setData(CommentData data) {
        this.data = data;
    }

    public List<CommentItemModel> getReplies() {
        return data == null || data.getReplies() == null
                ? Collections.<CommentItemModel>emptyList()
                : data.getReplies();
    }

    public List<CommentItemModel> getTopReplies() {
        return data == null || data.getTopReplies() == null
                ? Collections.<CommentItemModel>emptyList()
                : data.getTopReplies();
    }

    public Cursor getCursor() {
        return data == null ? null : data.getCursor();
    }

    public Page getPage() {
        return data == null ? null : data.getPage();
    }

    public CommentItemModel getRoot() {
        return data == null ? null : data.getRoot();
    }

    public CommentItemModel.Top getTop() {
        return data == null ? null : data.getTop();
    }

    public CommentItemModel.Upper getUpper() {
        return data == null ? null : data.getUpper();
    }

    /** True when the main endpoint reports the last page. */
    public boolean isEnd() {
        Cursor cursor = getCursor();
        return cursor != null && cursor.isEnd();
    }

    /**
     * Opaque cursor value for the next main page, or {@code null} when there
     * is no next page.
     */
    public String nextOffset() {
        Cursor cursor = getCursor();
        if (cursor == null || cursor.getPaginationReply() == null) {
            return null;
        }
        String offset = cursor.getPaginationReply().getNextOffset();
        return offset == null || offset.isEmpty() ? null : offset;
    }

    /** Total root comments reported by either endpoint. */
    public int allCount() {
        Cursor cursor = getCursor();
        if (cursor != null && cursor.getAllCount() > 0) {
            return cursor.getAllCount();
        }
        Page page = getPage();
        return page == null ? 0 : page.getCount();
    }

    /** Merged pinned and ordinary comments, de-duplicated by rpid. */
    public List<CommentItemModel> collectPinnedAndReplies() {
        return data == null
                ? Collections.<CommentItemModel>emptyList()
                : data.collectPinnedAndReplies();
    }

    @Override
    public String toString() {
        return "VideoCommentsResponse(code=" + code
                + ", replies=" + getReplies().size()
                + ", pinned=" + getTopReplies().size()
                + ", end=" + isEnd() + ')';
    }

    /** Endpoint-specific payload. */
    public static final class CommentData implements Serializable {

        @SerializedName("replies")
        private List<CommentItemModel> replies;

        @SerializedName("top_replies")
        private List<CommentItemModel> topReplies;

        @SerializedName("cursor")
        private Cursor cursor;

        @SerializedName("page")
        private Page page;

        @SerializedName("root")
        private CommentItemModel root;

        @SerializedName("top")
        private CommentItemModel.Top top;

        @SerializedName("upper")
        private CommentItemModel.Upper upper;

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

        public Cursor getCursor() {
            return cursor;
        }

        public void setCursor(Cursor cursor) {
            this.cursor = cursor;
        }

        public Page getPage() {
            return page;
        }

        public void setPage(Page page) {
            this.page = page;
        }

        public CommentItemModel getRoot() {
            return root;
        }

        public void setRoot(CommentItemModel root) {
            this.root = root;
        }

        public CommentItemModel.Top getTop() {
            return top;
        }

        public void setTop(CommentItemModel.Top top) {
            this.top = top;
        }

        public CommentItemModel.Upper getUpper() {
            return upper;
        }

        public void setUpper(CommentItemModel.Upper upper) {
            this.upper = upper;
        }

        public List<CommentItemModel> collectPinnedAndReplies() {
            List<CommentItemModel> merged = new java.util.ArrayList<>();
            java.util.Set<String> seen = new java.util.HashSet<>();
            append(merged, seen, topReplies);
            append(merged, seen, replies);
            if (merged.isEmpty()) {
                return Collections.emptyList();
            }
            return Collections.unmodifiableList(merged);
        }

        private static void append(List<CommentItemModel> target, java.util.Set<String> seen,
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
    }

    /** Cursor for the main reply page. */
    public static final class Cursor implements Serializable {
        @SerializedName("is_end")
        private boolean end;

        @SerializedName("all_count")
        private int allCount;

        @SerializedName("pagination_reply")
        private PaginationReply paginationReply;

        public boolean isEnd() {
            return end;
        }

        public void setEnd(boolean end) {
            this.end = end;
        }

        public int getAllCount() {
            return allCount;
        }

        public void setAllCount(int allCount) {
            this.allCount = allCount;
        }

        public PaginationReply getPaginationReply() {
            return paginationReply;
        }

        public void setPaginationReply(PaginationReply paginationReply) {
            this.paginationReply = paginationReply;
        }
    }

    /** Opaque next-page token, passed back as {@code pagination_str}. */
    public static final class PaginationReply implements Serializable {
        @SerializedName("next_offset")
        private String nextOffset;

        public String getNextOffset() {
            return nextOffset;
        }

        public void setNextOffset(String nextOffset) {
            this.nextOffset = nextOffset;
        }
    }

    /** Page numbers used by {@code /x/v2/reply/reply}. */
    public static final class Page implements Serializable {
        @SerializedName("num")
        private int num;

        @SerializedName("size")
        private int size;

        @SerializedName("count")
        private int count;

        public int getNum() {
            return num;
        }

        public void setNum(int num) {
            this.num = num;
        }

        public int getSize() {
            return size;
        }

        public void setSize(int size) {
            this.size = size;
        }

        public int getCount() {
            return count;
        }

        public void setCount(int count) {
            this.count = count;
        }
    }
}
