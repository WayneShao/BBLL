package com.xx.blbl.ui.view.interaction;

import com.xx.blbl.model.interaction.InteractionEdgeQuestionChoiceModel;

/**
 * Host contract for {@link InteractionVideoHandleView}.
 *
 * <p>The shipped build declared an empty marker interface and then downcast
 * the callback to its only implementation, {@code
 * com.xx.blbl.ui.fragment.q}, to reach the player fragment.  The overlay really
 * uses exactly two operations, so they are stated here and the view no longer
 * depends on the fragment type.</p>
 */
public interface InteractionVideoHandleCallback {

    /**
     * Pause playback for a question whose {@code pause_video} flag is set.
     * Implementations keep the "player view may not exist yet" check.
     */
    void pauseVideo();

    /**
     * Apply the selected choice to the playback session.  Called before the
     * overlay runs the choice's {@code native_action} expressions.
     */
    void onChoiceSelected(InteractionEdgeQuestionChoiceModel choice);
}
