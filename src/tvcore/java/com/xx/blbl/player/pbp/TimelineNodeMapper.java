package com.xx.blbl.player.pbp;

import com.xx.blbl.network.response.AiConclusionResponse;
import com.xx.blbl.playback.pbp.TimelineNode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Extracts {@link TimelineNode} entries from Bilibili's AI conclusion payload
 * so they can be merged onto the high-energy chapter rail.
 */
public final class TimelineNodeMapper {

    private TimelineNodeMapper() {
    }

    /**
     * Converts every valid timestamped {@code part_outline} item inside a
     * finished {@link AiConclusionResponse} into an AI timeline node.
     */
    public static List<TimelineNode> fromAiConclusion(AiConclusionResponse response) {
        if (response == null || !response.isSuccessful()) {
            return Collections.emptyList();
        }
        List<AiConclusionResponse.Outline> outlines = response.getOutline();
        if (outlines == null || outlines.isEmpty()) {
            return Collections.emptyList();
        }
        List<TimelineNode> nodes = new ArrayList<>();
        for (AiConclusionResponse.Outline outline : outlines) {
            if (outline == null) {
                continue;
            }
            String sectionTitle = outline.getTitle().trim();
            List<AiConclusionResponse.Part> parts = outline.getPartOutline();
            if (parts == null || parts.isEmpty()) {
                continue;
            }
            for (AiConclusionResponse.Part part : parts) {
                if (part == null) {
                    continue;
                }
                String content = part.getContent().trim();
                if (content.isEmpty()) {
                    continue;
                }
                String title = sectionTitle.isEmpty() ? content : sectionTitle;
                String summary = (!sectionTitle.isEmpty() && !sectionTitle.equals(content))
                        ? content : "";
                nodes.add(TimelineNode.ai(part.getTimestampMs(), title, summary));
            }
        }
        return nodes.isEmpty()
                ? Collections.<TimelineNode>emptyList()
                : Collections.unmodifiableList(nodes);
    }
}
