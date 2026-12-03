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
import com.xx.blbl.ui.adapter.video.ItemClick;
import com.xx.blbl.ui.adapter.video.VideoThumbnail;
import java.util.ArrayList;
import java.util.List;

/**
 * Episode / part chooser for the player's episode button.
 *
 * <p>One dialog serves the three lists the player can show:</p>
 * <ul>
 *   <li>{@link #MODE_PGC}: PGC episodes ({@link EpisodeModel}), labelled
 *       {@code "n、long_title"} or {@code "n、(badge)long_title"};</li>
 *   <li>{@link #MODE_MULTIPART}: parts of a normal video
 *       ({@link VideoPvModel}), labelled with the part name and showing the
 *       video-info button;</li>
 *   <li>{@link #MODE_UGC}: episodes of a UGC series
 *       ({@link UgcEpisodeModel}), labelled with the episode title.</li>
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

    private EpisodeChooserDialog() {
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

    /** Three-mode row adapter; the selection state lives here. */
    static final class Adapter extends RecyclerView.Adapter<Holder> {

        final int mode;
        final ArrayList<Object> items = new ArrayList<>();

        int selected;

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

        @Override
        public int getItemCount() {
            return this.items.size();
        }

        @Override
        public Holder onCreateViewHolder(ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.cell_episode_list, parent, false);
            return new Holder(view, this.trampoline);
        }

        @Override
        public void onBindViewHolder(Holder holder, int position) {
            Presentation.bound(holder.itemView);
            Object item = this.items.get(position);
            boolean isSelected = this.selected == position;
            holder.iconPlaying.setVisibility(isSelected ? View.VISIBLE : View.GONE);
            if (this.mode == MODE_UGC) {
                holder.textTitle.setText(((UgcEpisodeModel) item).getTitle());
            } else if (this.mode == MODE_MULTIPART) {
                holder.textTitle.setText(((VideoPvModel) item).getPart());
            } else {
                EpisodeModel episode = (EpisodeModel) item;
                if (TextUtils.isEmpty(episode.getBadge())) {
                    holder.textTitle.setText(String.format("%d\u3001%s",
                            Integer.valueOf(holder.getBindingAdapterPosition() + 1),
                            episode.getLong_title()));
                } else {
                    holder.textTitle.setText(String.format("%d\u3001(%s)%s",
                            Integer.valueOf(holder.getBindingAdapterPosition() + 1),
                            episode.getBadge(), episode.getLong_title()));
                }
            }
            holder.clickView.setSelected(isSelected);
            if (isSelected) {
                this.focused = holder.clickView;
            }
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
