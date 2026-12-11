package com.xx.blbl.ui.dialog;

import android.content.Context;
import android.content.DialogInterface;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import androidx.appcompat.app.AppCompatDialog;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.appcompat.widget.LinearLayoutCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.episode.EpisodeModel;
import com.xx.blbl.model.series.UgcEpisodeModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.model.video.VideoPvModel;
import com.xx.blbl.platform.Presentation;
import com.xx.blbl.playback.UgcEpisodes;
import com.xx.blbl.ui.adapter.video.ItemClick;
import com.xx.blbl.ui.adapter.video.VideoThumbnail;
import java.util.ArrayList;
import java.util.List;

/**
 * Episode / part chooser for the player's episode button.
 *
 * <p>One dialog serves the lists the player can show:</p>
 * <ul>
 *   <li>{@link #MODE_PGC}: PGC episodes ({@link EpisodeModel}), labelled
 *       {@code "n、long_title"} or {@code "n、(badge)long_title"};</li>
 *   <li>{@link #MODE_MULTIPART}: parts of a normal video
 *       ({@link VideoPvModel}), labelled with the part name and showing the
 *       video-info button;</li>
 *   <li>{@link #MODE_UGC}: episodes of a UGC series
 *       ({@link UgcEpisodeModel}), labelled with the episode title;</li>
 *   <li>{@link #MODE_COMBINED}: the parts and the UGC series of the same video,
 *       each group under a non-focusable header, with separate pick
 *       callbacks.</li>
 * </ul>
 *
 * <p>The dialog is shown before its rows are filled, then the playing part is
 * selected, scrolled to and focused. A row click calls the caller first and
 * moves the selection afterwards, so the caller may dismiss the dialog.</p>
 */
public final class EpisodeChooserDialog {

    /** PGC episode list ({@link EpisodeModel}); adapter mode 0. */
    public static final int MODE_PGC = 0;

    /** Normal multi-part video list ({@link VideoPvModel}); adapter mode 1. */
    public static final int MODE_MULTIPART = 1;

    /** UGC series episode list ({@link UgcEpisodeModel}); adapter mode 2. */
    public static final int MODE_UGC = 2;

    /** Parts and a UGC series in one dialog; adapter mode 3. */
    public static final int MODE_COMBINED = 3;

    private EpisodeChooserDialog() {
    }

    /** Receives the picked row of the combined chooser, as a list position. */
    public interface PickListener {

        /** A part of the playing video was picked. */
        void onPart(int position);

        /** A collection entry was picked. */
        void onEpisode(int position);
    }

    /**
     * Shows the chooser.
     *
     * @param context      host context
     * @param mode         {@link #MODE_PGC}, {@link #MODE_MULTIPART} or
     *                     {@link #MODE_UGC}
     * @param data         the rows for the mode; never mutated
     * @param title        header for PGC / UGC; ignored for multipart
     * @param current      the playing video, used for the selected CID and the
     *                     multipart video-info button; may be null
     * @param onItemClick  forwarded click; the dialog dismisses after it returns
     * @param onDismiss    resumed playback listener; may be null
     */
    public static void show(Context context, int mode, List<?> data, String title,
                            VideoModel current, com.xx.blbl.ui.adapter.OnItemClickListener onItemClick,
                            DialogInterface.OnDismissListener onDismiss) {
        AppCompatDialog dialog = new AppCompatDialog(context, R.style.DialogTheme);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        View content = LayoutInflater.from(dialog.getContext())
                .inflate(R.layout.dialog_choose_episode, (ViewGroup) null);
        dialog.setContentView(content);

        RecyclerView recyclerView = (RecyclerView) content.findViewById(R.id.recyclerView);
        Adapter adapter = new Adapter(mode);
        recyclerView.setAdapter(adapter);
        recyclerView.setLayoutManager(new GridLayoutManager(dialog.getContext(), 2));

        if (mode == MODE_MULTIPART) {
            AppCompatTextView moreInfo = (AppCompatTextView) content.findViewById(R.id.button_more_info);
            moreInfo.setOnClickListener(view -> {
                if (current != null) {
                    VideoInfoDialog.show(view.getContext(), current, VideoThumbnail::load);
                }
            });
        }

        dialog.setCanceledOnTouchOutside(true);
        Presentation.show(dialog);

        if (mode == MODE_MULTIPART) {
            AppCompatTextView moreInfo = (AppCompatTextView) content.findViewById(R.id.button_more_info);
            moreInfo.setVisibility(current == null ? View.GONE : View.VISIBLE);
        } else if (title != null) {
            AppCompatTextView topTitle = (AppCompatTextView) content.findViewById(R.id.top_title);
            topTitle.setText(title);
        }

        adapter.focused = null;
        adapter.items.clear();
        adapter.items.addAll(data);
        adapter.notifyDataSetChanged();

        int size = data.size();
        for (int index = 0; index < size; index++) {
            if (current != null && cid(mode, data.get(index)) == current.getCid()) {
                int previous = adapter.selected;
                adapter.selected = index;
                adapter.notifyItemChanged(previous);
                adapter.notifyItemChanged(index);
                recyclerView.scrollToPosition(index);
                recyclerView.post(() -> {
                    if (adapter.focused != null) {
                        adapter.focused.requestFocus();
                    }
                });
            }
        }

        adapter.listener = (view, position) -> {
            if (onItemClick != null) {
                onItemClick.onClick(view, position);
            }
            dialog.dismiss();
        };
        dialog.setOnDismissListener(onDismiss);
    }

    /**
     * Shows the combined chooser of a video that has both parts and a series.
     *
     * <p>One dialog lists the parts first and the collection after them, each
     * group under its own header. A part switch is not an episode switch, so the
     * two groups report through separate callbacks: the caller can keep the
     * playing video for a part and load the entry's pages for an episode. The
     * playing part and the playing collection entry are both marked, and focus
     * starts on the playing part or, without a matching part, on the playing
     * entry. Headers are not focusable, so D-pad navigation only visits rows
     * that can be picked.</p>
     */
    public static void showWithParts(Context context, List<VideoPvModel> parts,
                                     List<UgcEpisodeModel> episodes, String title,
                                     VideoModel current, PickListener onPick,
                                     DialogInterface.OnDismissListener onDismiss) {
        AppCompatDialog dialog = new AppCompatDialog(context, R.style.DialogTheme);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        View content = LayoutInflater.from(dialog.getContext())
                .inflate(R.layout.dialog_choose_episode, (ViewGroup) null);
        dialog.setContentView(content);

        RecyclerView recyclerView = (RecyclerView) content.findViewById(R.id.recyclerView);
        Adapter adapter = new Adapter(MODE_COMBINED);
        recyclerView.setAdapter(adapter);
        GridLayoutManager layoutManager = new GridLayoutManager(dialog.getContext(), 2);
        layoutManager.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override
            public int getSpanSize(int position) {
                return adapter.getItemViewType(position) == Adapter.TYPE_SECTION ? 2 : 1;
            }
        });
        recyclerView.setLayoutManager(layoutManager);

        if (title != null) {
            AppCompatTextView topTitle = (AppCompatTextView) content.findViewById(R.id.top_title);
            topTitle.setText(title);
        }

        dialog.setCanceledOnTouchOutside(true);
        Presentation.show(dialog);

        adapter.focused = null;
        adapter.items.clear();
        int partCount = parts == null ? 0 : parts.size();
        int episodeCount = episodes == null ? 0 : episodes.size();
        if (partCount > 0) {
            adapter.items.add(new Adapter.Section(context.getString(R.string.choose_video_parts)));
            adapter.items.addAll(parts);
        }
        if (episodeCount > 0) {
            adapter.items.add(new Adapter.Section(context.getString(R.string.choose_collection)));
            adapter.items.addAll(episodes);
        }

        int selectedPart = -1;
        int selectedEpisode = -1;
        int size = adapter.items.size();
        for (int position = 0; position < size; position++) {
            Object item = adapter.items.get(position);
            if (item instanceof VideoPvModel) {
                if (current != null && ((VideoPvModel) item).getCid() == current.getCid()) {
                    selectedPart = position;
                }
            } else if (item instanceof UgcEpisodeModel
                    && UgcEpisodes.isSameVideo(current, (UgcEpisodeModel) item)) {
                selectedEpisode = position;
            }
        }
        adapter.selectedPart = selectedPart;
        adapter.selectedEpisode = selectedEpisode;
        int focus = selectedPart >= 0 ? selectedPart : selectedEpisode;
        // Resolved before the first bind so the row that takes focus is known
        // when the layout pass runs.
        adapter.focusPosition = focus;
        adapter.notifyDataSetChanged();
        if (focus >= 0) {
            recyclerView.scrollToPosition(focus);
            recyclerView.post(() -> {
                if (adapter.focused != null) {
                    adapter.focused.requestFocus();
                }
            });
        }

        int partOffset = partCount > 0 ? 1 : 0;
        int episodeOffset = partOffset + partCount + (episodeCount > 0 ? 1 : 0);
        adapter.listener = (view, position) -> {
            Object item = adapter.items.get(position);
            if (onPick != null) {
                if (item instanceof VideoPvModel) {
                    onPick.onPart(position - partOffset);
                } else if (item instanceof UgcEpisodeModel) {
                    onPick.onEpisode(position - episodeOffset);
                }
            }
            dialog.dismiss();
        };
        dialog.setOnDismissListener(onDismiss);
    }

    /** CID of a row, read from the model for the given mode. */
    private static long cid(int mode, Object item) {
        if (mode == MODE_MULTIPART) {
            return ((VideoPvModel) item).getCid();
        }
        if (mode == MODE_UGC) {
            return ((UgcEpisodeModel) item).getCid();
        }
        return ((EpisodeModel) item).getCid();
    }

    /** Row/header adapter; the selection state lives here. */
    static final class Adapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

        static final int TYPE_ROW = 0;
        static final int TYPE_SECTION = 1;

        final int mode;
        final ArrayList<Object> items = new ArrayList<>();

        /** Single-list selection (all modes but {@link #MODE_COMBINED}). */
        int selected;

        /** Playing part row of the combined list, or {@code -1}. */
        int selectedPart = -1;

        /** Playing collection row of the combined list, or {@code -1}. */
        int selectedEpisode = -1;

        /** Row that takes focus when the combined list is bound, or {@code -1}. */
        int focusPosition = -1;

        /** Selected row container, kept as the focus target. */
        LinearLayoutCompat focused;

        com.xx.blbl.ui.adapter.OnItemClickListener listener;

        /** Forwards the click, then updates the selected rows. */
        final ItemClick trampoline = new ItemClick() {
            @Override
            public void onClick(View view, int position) {
                com.xx.blbl.ui.adapter.OnItemClickListener callback = Adapter.this.listener;
                if (callback != null) {
                    callback.onClick(view, position);
                }
                int previous = Adapter.this.selected;
                Adapter.this.selected = position;
                Adapter.this.notifyItemChanged(previous);
                Adapter.this.notifyItemChanged(position);
            }
        };

        Adapter(int mode) {
            this.mode = mode;
        }

        /** Non-focusable group header of the combined list. */
        static final class Section {
            final String title;

            Section(String title) {
                this.title = title;
            }
        }

        @Override
        public int getItemViewType(int position) {
            return this.mode == MODE_COMBINED && this.items.get(position) instanceof Section
                    ? TYPE_SECTION : TYPE_ROW;
        }

        @Override
        public int getItemCount() {
            return this.items.size();
        }

        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            LayoutInflater inflater = LayoutInflater.from(parent.getContext());
            if (viewType == TYPE_SECTION) {
                return new SectionHolder(
                        inflater.inflate(R.layout.cell_episode_header, parent, false));
            }
            return new Holder(inflater.inflate(R.layout.cell_episode_list, parent, false),
                    this.trampoline);
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            Presentation.bound(holder.itemView);
            Object item = this.items.get(position);
            if (holder instanceof SectionHolder) {
                ((SectionHolder) holder).textTitle.setText(((Section) item).title);
                return;
            }
            Holder row = (Holder) holder;
            boolean isSelected;
            if (this.mode == MODE_COMBINED) {
                isSelected = position == this.selectedPart || position == this.selectedEpisode;
                if (item instanceof VideoPvModel) {
                    row.textTitle.setText(((VideoPvModel) item).getPart());
                } else {
                    row.textTitle.setText(((UgcEpisodeModel) item).getTitle());
                }
            } else if (this.mode == MODE_UGC) {
                isSelected = this.selected == position;
                row.textTitle.setText(((UgcEpisodeModel) item).getTitle());
            } else if (this.mode == MODE_MULTIPART) {
                isSelected = this.selected == position;
                row.textTitle.setText(((VideoPvModel) item).getPart());
            } else {
                isSelected = this.selected == position;
                EpisodeModel episode = (EpisodeModel) item;
                if (TextUtils.isEmpty(episode.getBadge())) {
                    row.textTitle.setText(String.format("%d\u3001%s",
                            Integer.valueOf(row.getBindingAdapterPosition() + 1),
                            episode.getLong_title()));
                } else {
                    row.textTitle.setText(String.format("%d\u3001(%s)%s",
                            Integer.valueOf(row.getBindingAdapterPosition() + 1),
                            episode.getBadge(), episode.getLong_title()));
                }
            }
            row.iconPlaying.setVisibility(isSelected ? View.VISIBLE : View.GONE);
            row.clickView.setSelected(isSelected);
            if (this.mode == MODE_COMBINED) {
                // Two rows can be marked (the playing part and the playing
                // entry); only the resolved one becomes the focus target.
                if (position == this.focusPosition) {
                    this.focused = row.clickView;
                }
            } else if (isSelected) {
                this.focused = row.clickView;
            }
        }
    }

    /** One {@code cell_episode_header} group header. */
    static final class SectionHolder extends RecyclerView.ViewHolder {

        final AppCompatTextView textTitle;

        SectionHolder(View view) {
            super(view);
            this.textTitle = (AppCompatTextView) view.findViewById(R.id.text_section);
        }
    }

    /** One {@code cell_episode_list} row. */
    static final class Holder extends RecyclerView.ViewHolder {

        final AppCompatImageView iconPlaying;
        final AppCompatTextView textTitle;
        final LinearLayoutCompat clickView;

        Holder(View view, ItemClick onItemClick) {
            super(view);
            this.iconPlaying = (AppCompatImageView) view.findViewById(R.id.icon_playing);
            this.textTitle = (AppCompatTextView) view.findViewById(R.id.text_title);
            this.clickView = (LinearLayoutCompat) view.findViewById(R.id.click_view);
            this.clickView.setOnClickListener(clicked -> {
                int position = getBindingAdapterPosition();
                if (position != RecyclerView.NO_POSITION) {
                    onItemClick.onClick(clicked, position);
                }
            });
            this.clickView.setOnFocusChangeListener((focused, hasFocus) ->
                    this.textTitle.setSelected(hasFocus));
        }
    }
}
