package com.xx.blbl.ui.adapter.detail.series;

import android.view.View;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.episode.EpisodeModel;
import java.util.List;

/**
 * Flat episode rail of the series page.
 *
 * <p>Direct port of the shipped {@code p160z5.d}. The lane title sits on the
 * left and the order toggle on the right; the toggle reverses the bound list in
 * place and swaps the {@code text_order} label between {@code positive_sequence}
 * and {@code negative_sequence}. The button is hidden in the layout and forced
 * visible here, exactly as the shipped holder does.</p>
 */
final class SeriesEpisodeLaneHolder extends RecyclerView.ViewHolder {

    private final AppCompatTextView topTitle;
    private final View orderButton;
    private final AppCompatTextView orderText;
    private final SeriesEpisodeRailAdapter adapter;

    SeriesEpisodeLaneHolder(View view) {
        super(view);
        this.topTitle = view.findViewById(R.id.top_title);
        this.orderButton = view.findViewById(R.id.button_order);
        this.orderText = view.findViewById(R.id.text_order);
        RecyclerView recycler = view.findViewById(R.id.recyclerView);
        this.adapter = new SeriesEpisodeRailAdapter();
        recycler.setLayoutManager(new LinearLayoutManager(view.getContext(), 0, false));
        recycler.setAdapter(this.adapter);
        this.orderButton.setVisibility(View.VISIBLE);
        this.orderButton.setOnClickListener(v -> {
            this.adapter.reverseItems();
            this.orderText.setText(this.orderButton.getContext().getString(
                    this.adapter.isReversed()
                            ? R.string.positive_sequence : R.string.negative_sequence));
        });
    }

    void bind(String title, List<EpisodeModel> episodes) {
        this.topTitle.setText(title);
        this.adapter.submit(episodes);
    }
}
