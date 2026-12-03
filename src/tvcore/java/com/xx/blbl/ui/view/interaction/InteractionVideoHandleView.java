package com.xx.blbl.ui.view.interaction;

import android.content.Context;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import androidx.appcompat.widget.AppCompatButton;
import androidx.appcompat.widget.AppCompatTextView;
import com.xx.blbl.session.SessionState;
import com.xx.blbl.model.interaction.InteractionEdgeDimensionModel;
import com.xx.blbl.model.interaction.InteractionEdgeModel;
import com.xx.blbl.model.interaction.InteractionEdgeQuestionChoiceModel;
import com.xx.blbl.model.interaction.InteractionEdgeQuestionModel;
import com.xx.blbl.model.interaction.InteractionModel;
import com.xx.blbl.model.interaction.InteractionStoryModel;
import com.xx.blbl.model.interaction.InteractionVariableModel;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import kotlin.jvm.internal.Intrinsics;
import org.koin.java.KoinJavaComponent;

/**
 * Overlay for an interactive (branching) video.
 *
 * <p>Restored from the shipped {@code com.xx.blbl.ui.view.interaction
 * .InteractionVideoHandleView}.  It renders the choices of the current edge
 * question, evaluates their numeric conditions against the hidden variables,
 * and applies the selected choice's native actions.</p>
 *
 * <p>The shipped class declared an empty marker callback interface and then
 * downcast the callback to its only implementation, the player fragment.  It
 * also resolved the Koin component through removed shim classes and used
 * synthetic lambda holders for its two focus posts.  The canonical build
 * states the two callback operations in {@link InteractionVideoHandleCallback},
 * resolves the device metrics through {@link KoinJavaComponent}, and replaces
 * the two {@code requestFocus} posts with explicit {@link Runnable}s.</p>
 */
public final class InteractionVideoHandleView extends FrameLayout implements View.OnClickListener {

    /** Device/video size holder also used by the settings and player views. */
    private final SessionState device;

    /** Debug readout of the visible interaction variables. */
    private final AppCompatTextView textView;

    /** Hidden variables, in server order; the first definition wins. */
    private final ArrayList<InteractionVariableModel> variables = new ArrayList<>();

    private InteractionModel model;

    /** {@code VideoModel.cid} of the video the interaction data belongs to. */
    private long currentCid;

    /** Story cid that produced the currently displayed question set. */
    private long questionCid;

    private InteractionVideoHandleCallback callback;

    public InteractionVideoHandleView(Context context, AttributeSet attributeSet) {
        super(context, attributeSet);
        Intrinsics.checkNotNullParameter(context, "context");
        this.device = KoinJavaComponent.get(SessionState.class);
        this.textView = new AppCompatTextView(getContext(), null);
        FrameLayout.LayoutParams layoutParams = new FrameLayout.LayoutParams(-2, -2);
        layoutParams.setMargins(20, 20, 20, 20);
        this.textView.setLayoutParams(layoutParams);
        this.textView.setPadding(20, 20, 20, 20);
        this.textView.setBackgroundResource(com.xx.blbl.R.drawable.transparent_black_bg);
        this.textView.setTypeface(null, 1);
    }

    /** Renders every question of {@code edge} and refreshes the readout. */
    private void setupView(InteractionEdgeModel edge) {
        List<InteractionEdgeQuestionModel> questions = edge.getQuestions();
        if (questions == null) {
            return;
        }
        removeAllViews();
        for (InteractionEdgeQuestionModel question : questions) {
            if (question.getPause_video() == 1 && this.callback != null) {
                this.callback.pauseVideo();
            }
            List<InteractionEdgeQuestionChoiceModel> choices = question.getChoices();
            if (choices == null) {
                continue;
            }
            if (question.getType() == 2) {
                // Free-positioned buttons, one per satisfied choice.
                showPositionedChoices(choices);
            } else {
                // One full-width row pinned to the bottom of the overlay.
                showBottomChoices(choices);
            }
        }
        updateVariableReadout();
    }

    private void showPositionedChoices(List<InteractionEdgeQuestionChoiceModel> choices) {
        for (InteractionEdgeQuestionChoiceModel choice : choices) {
            if (!isChoiceVisible(choice)) {
                continue;
            }
            AppCompatButton button = new AppCompatButton(getContext(), null);
            button.setText(choice.getOption());
            button.setBackgroundResource(com.xx.blbl.R.drawable.button_common);
            FrameLayout.LayoutParams layoutParams = new FrameLayout.LayoutParams(-2, -2);
            int[] position = {choice.getX(), choice.getY()};
            InteractionEdgeDimensionModel dimension = dimension();
            if (dimension != null) {
                position = InteractionEvaluator.position(choice.getX(), choice.getY(),
                        dimension.getWidth(), dimension.getHeight(), this.device.videoWidth, this.device.videoHeight);
            }
            layoutParams.setMargins(position[0], position[1], 0, 0);
            button.setLayoutParams(layoutParams);
            button.setTag(choice);
            button.setClickable(true);
            button.setFocusable(true);
            button.setOnClickListener(this);
            addView(button);
        }
        if (getChildCount() > 0) {
            post(new Runnable() {
                @Override
                public void run() {
                    InteractionVideoHandleView.this.getChildAt(0).requestFocus();
                }
            });
        }
    }

    private void showBottomChoices(List<InteractionEdgeQuestionChoiceModel> choices) {
        LinearLayout bottomLayout = new LinearLayout(getContext());
        bottomLayout.setOrientation(LinearLayout.HORIZONTAL);
        FrameLayout.LayoutParams layoutParams = new FrameLayout.LayoutParams(-1, -2);
        layoutParams.gravity = 80;
        bottomLayout.setPadding(20, 10, 20, 30);
        bottomLayout.setLayoutParams(layoutParams);
        addView(bottomLayout);
        for (InteractionEdgeQuestionChoiceModel choice : choices) {
            if (!isChoiceVisible(choice)) {
                continue;
            }
            AppCompatButton button = new AppCompatButton(getContext(), null);
            button.setText(choice.getOption());
            button.setBackgroundResource(com.xx.blbl.R.drawable.button_common);
            LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(0, -2);
            buttonParams.gravity = 17;
            buttonParams.weight = 1.0f;
            buttonParams.setMarginStart(5);
            buttonParams.setMarginEnd(5);
            button.setLayoutParams(buttonParams);
            button.setTag(choice);
            button.setOnClickListener(this);
            bottomLayout.addView(button);
        }
        if (bottomLayout.getChildCount() > 0) {
            bottomLayout.post(new Runnable() {
                @Override
                public void run() {
                    bottomLayout.getChildAt(0).requestFocus();
                }
            });
        }
    }

    private boolean isChoiceVisible(InteractionEdgeQuestionChoiceModel choice) {
        String condition = choice.getCondition();
        return TextUtils.isEmpty(condition) || InteractionEvaluator.matches(condition, this.variables);
    }

    private InteractionEdgeDimensionModel dimension() {
        InteractionModel current = this.model;
        if (current == null) {
            return null;
        }
        InteractionEdgeModel edge = current.getEdges();
        return edge != null ? edge.getDimension() : null;
    }

    /**
     * Re-renders the edge questions when the story reaches one of its
     * {@code story_list} entries.  Called from the player progress path.
     */
    public final void refreshEdgeQuestions() {
        InteractionModel current = this.model;
        if (current == null) {
            return;
        }
        List<InteractionStoryModel> stories = current.getStory_list();
        if (stories == null) {
            return;
        }
        for (InteractionStoryModel story : stories) {
            InteractionEdgeModel edge = current.getEdges();
            if (edge == null || edge.getQuestions() == null) {
                continue;
            }
            if (!edge.getQuestions().isEmpty() && this.questionCid != story.getCid()) {
                setupView(edge);
                this.questionCid = story.getCid();
            }
        }
    }

    /** Refreshes the visible-variable readout. */
    public final void updateVariableReadout() {
        if (this.variables.isEmpty()) {
            return;
        }
        String text = InteractionEvaluator.describe(this.variables);
        if (!this.textView.isInLayout() && !TextUtils.isEmpty(text)) {
            addView(this.textView);
        }
        this.textView.setText(text);
    }

    /**
     * Re-renders the edge questions when playback reaches a story position for
     * the current cid.
     */
    public final void onPlaybackPosition(long position) {
        InteractionModel current = this.model;
        if (current == null) {
            return;
        }
        List<InteractionStoryModel> stories = current.getStory_list();
        if (stories == null) {
            return;
        }
        for (InteractionStoryModel story : stories) {
            if (story.getCid() != this.currentCid || position < story.getStart_pos()) {
                continue;
            }
            InteractionEdgeModel edge = current.getEdges();
            if (edge == null || edge.getQuestions() == null) {
                continue;
            }
            if (!edge.getQuestions().isEmpty() && this.questionCid != story.getCid()) {
                setupView(edge);
                this.questionCid = story.getCid();
            }
        }
    }

    public final InteractionVideoHandleCallback getCallback() {
        return this.callback;
    }

    public final long getCurrentCid() {
        return this.currentCid;
    }

    @Override // android.view.View.OnClickListener
    public final void onClick(View view) {
        if (view == null) {
            return;
        }
        Object tag = view.getTag();
        if (!(tag instanceof InteractionEdgeQuestionChoiceModel)) {
            return;
        }
        InteractionEdgeQuestionChoiceModel choice = (InteractionEdgeQuestionChoiceModel) tag;
        if (this.callback != null) {
            this.callback.onChoiceSelected(choice);
        }
        removeAllViews();
        InteractionEvaluator.applyAll(choice.getNative_action(), this.variables);
    }

    public final void setCallback(InteractionVideoHandleCallback value) {
        this.callback = value;
    }

    public final void setCurrentCid(long value) {
        this.currentCid = value;
    }

    public final void setModel(InteractionModel model) {
        Intrinsics.checkNotNullParameter(model, "m");
        this.model = model;
        List<InteractionVariableModel> hidden = model.getHidden_vars();
        if (hidden == null) {
            return;
        }
        if (this.variables.isEmpty()) {
            this.variables.addAll(hidden);
        } else {
            for (InteractionVariableModel candidate : hidden) {
                boolean known = false;
                for (InteractionVariableModel existing : this.variables) {
                    if (Objects.equals(existing.getId_v2(), candidate.getId_v2())) {
                        known = true;
                    }
                }
                if (!known) {
                    this.variables.add(candidate);
                }
            }
        }
        updateVariableReadout();
    }
}
