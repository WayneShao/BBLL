package com.xx.blbl.network.response;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;
import java.util.Collections;
import java.util.List;

/**
 * Payload of the AI conclusion endpoint ({@code x/web-interface/view/conclusion/get}).
 *
 * <p>The endpoint answers {@code code == 0} with a finished summary,
 * {@code code == 1} while the model is still working, and any other code as an
 * unavailable result. Every nested accessor is null tolerant so a partial or
 * empty object can be rendered without crashing.</p>
 */
public final class AiConclusionResponse implements Serializable {

    /** The model is still generating the conclusion. */
    public static final int CODE_PROCESSING = 1;
    /** The conclusion was generated successfully. */
    public static final int CODE_OK = 0;

    @SerializedName("code")
    private int code;

    @SerializedName("model_result")
    private ModelResult modelResult;

    public int getCode() {
        return this.code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public ModelResult getModelResult() {
        return this.modelResult == null ? ModelResult.EMPTY : this.modelResult;
    }

    public void setModelResult(ModelResult modelResult) {
        this.modelResult = modelResult;
    }

    public boolean isProcessing() {
        return this.code == CODE_PROCESSING;
    }

    public boolean isSuccessful() {
        return this.code == CODE_OK;
    }

    /** Summary text, or an empty string when the payload has none. */
    public String getSummary() {
        return getModelResult().getSummary();
    }

    /** Outline sections, or an empty list when the payload has none. */
    public List<Outline> getOutline() {
        return getModelResult().getOutline();
    }

    /** True when this object carries something worth showing. */
    public boolean hasContent() {
        if (!getSummary().trim().isEmpty()) {
            return true;
        }
        for (Outline outline : getOutline()) {
            if (outline.hasContent()) {
                return true;
            }
        }
        return false;
    }

    @Override
    public String toString() {
        return "AiConclusionResponse(code=" + this.code
                + ", summaryLength=" + getSummary().length()
                + ", outlines=" + getOutline().size() + ')';
    }

    /** {@code model_result} object. */
    public static final class ModelResult implements Serializable {

        static final ModelResult EMPTY = new ModelResult();

        @SerializedName("summary")
        private String summary = "";

        @SerializedName("outline")
        private List<Outline> outline;

        public String getSummary() {
            return this.summary == null ? "" : this.summary;
        }

        public void setSummary(String summary) {
            this.summary = summary == null ? "" : summary;
        }

        public List<Outline> getOutline() {
            return this.outline == null ? Collections.<Outline>emptyList() : this.outline;
        }

        public void setOutline(List<Outline> outline) {
            this.outline = outline;
        }
    }

    /** One titled section of {@code model_result.outline}. */
    public static final class Outline implements Serializable {

        @SerializedName("title")
        private String title = "";

        @SerializedName("part_outline")
        private List<Part> partOutline;

        public String getTitle() {
            return this.title == null ? "" : this.title;
        }

        public void setTitle(String title) {
            this.title = title == null ? "" : title;
        }

        public List<Part> getPartOutline() {
            return this.partOutline == null ? Collections.<Part>emptyList() : this.partOutline;
        }

        public void setPartOutline(List<Part> partOutline) {
            this.partOutline = partOutline;
        }

        public boolean hasContent() {
            if (!getTitle().trim().isEmpty()) {
                return true;
            }
            for (Part part : getPartOutline()) {
                if (!part.getContent().trim().isEmpty()) {
                    return true;
                }
            }
            return false;
        }
    }

    /** One timestamped sentence of {@code outline[].part_outline}. */
    public static final class Part implements Serializable {

        /** Seconds from the start of the video, as sent by the endpoint. */
        @SerializedName("timestamp")
        private double timestamp;

        @SerializedName("content")
        private String content = "";

        public double getTimestamp() {
            return this.timestamp;
        }

        public long getTimestampMs() {
            return Math.max(0L, Math.round(this.timestamp * 1000.0));
        }

        public void setTimestamp(double timestamp) {
            this.timestamp = timestamp;
        }

        public String getContent() {
            return this.content == null ? "" : this.content;
        }

        public void setContent(String content) {
            this.content = content == null ? "" : content;
        }
    }
}
