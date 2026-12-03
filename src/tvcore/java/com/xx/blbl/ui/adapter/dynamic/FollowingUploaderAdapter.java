package com.xx.blbl.ui.adapter.dynamic;

import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.xx.blbl.R;
import com.xx.blbl.model.user.following.BaseUserModel;
import com.xx.blbl.model.user.following.FollowingProfileModel;
import com.xx.blbl.model.user.following.FollowingProfileModelWrapper;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.platform.Presentation;
import com.xx.blbl.ui.adapter.dynamic.FollowingHolder;
import com.xx.blbl.ui.adapter.video.ItemClick;
import com.xx.blbl.ui.adapter.video.VideoCardHolder;
import com.xx.blbl.ui.view.AccountAvatar;
import java.util.ArrayList;
import java.util.List;

/**
 * Adapter for the following-uploader list, in both of the shipped shapes.
 *
 * <p>Direct port of {@code p031e5.d}. Mode {@code 0} is the TV dynamic page's
 * uploader rail: a {@code cell_following} list whose first row is the
 * "all dynamic" header, with the selected row tracked by {@link #c}. Mode
 * {@code 1} is the uploader dialog's {@code cell_video} list used by the
 * player's following button.</p>
 *
 * <p>The shipped class held two different click trampolines:
 * {@code C0170l(this, 27)} for mode 0, which moves the selection and notifies
 * both affected rows before calling {@link #d}; and {@code i(this, 3)} for mode
 * 1, which resolved the clicked {@link VideoModel} against the dialog page,
 * copied the owner from the page's current video when missing, handed the model
 * to the player and dismissed the dialog.</p>
 *
 * <p>The shipped {@code l0.v.onClick} is <em>not</em> the mode-1 path:
 * {@code p031e5.i} case 3 read the bridge's page/dialog fields directly
 * instead of calling it. Mode 1 therefore keeps a plain seam: {@link #d}
 * receives the raw adapter position, and
 * {@code com.xx.blbl.ui.dialog.UploaderVideosDialog} resolves the clicked
 * model, reports it through its {@code OnVideoSelected} listener and dismisses.
 * The owner fallback and playback hand-off happen in that caller, which owns
 * the click-time player state. Both callers match this field type, since
 * {@code fragment/main/DynamicTabCallback} and the dialog's position handler
 * implement {@code a5.c}.</p>
 *
 * <p>{@link #b} stays a raw {@code ArrayList} because the canonical dynamic
 * pages append fetched profiles straight into it and then call
 * {@code notifyItemInserted}/{@code notifyItemRangeInserted} themselves
 * ({@code com.xx.blbl.ui.fragment.main.FollowingPageCallback}). {@link #b(List)} is the page-level
 * replace path and always re-creates the header row.</p>
 */
public final class FollowingUploaderAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    /** Shipped {@code f10341a}: {@code 0} following rail, {@code 1} dialog list. */
    public final int mode;

    /** Shipped {@code f10342b}: header plus profiles, or the dialog's videos. */
    public final ArrayList items;

    /** Shipped {@code f10343c}: selected row, {@code 0} meaning the header. */
    public int selectedPosition;

    /** Shipped {@code d}: row click callback, swapped in by the owning page. */
    public com.xx.blbl.ui.adapter.OnItemClickListener itemClickListener;

    /** Shipped {@code e}: holder trampoline, one shape per mode. */
    public final ItemClick cardClickListener;

    public FollowingUploaderAdapter(int mode) {
        this.mode = mode;
        if (mode == 1) {
            this.items = new ArrayList();
            this.cardClickListener = (view, position) -> {
                com.xx.blbl.ui.adapter.OnItemClickListener listener = FollowingUploaderAdapter.this.itemClickListener;
                if (listener != null) {
                    listener.onClick(view, position);
                }
            };
        } else {
            ArrayList items = new ArrayList();
            FollowingProfileModelWrapper header = new FollowingProfileModelWrapper();
            header.setDefaultItem(1);
            items.add(header);
            this.items = items;
            this.cardClickListener = (view, position) -> select(view, position);
        }
    }

    /**
     * Shipped {@code C0170l} case 27: move the selection, refresh both rows,
     * then hand the click to the page callback.
     */
    private void select(View view, int position) {
        int previous = this.selectedPosition;
        this.selectedPosition = position;
        notifyItemChanged(previous);
        notifyItemChanged(this.selectedPosition);
        com.xx.blbl.ui.adapter.OnItemClickListener listener = this.itemClickListener;
        if (listener != null) {
            listener.onClick(view, position);
        }
    }

    /** Shipped {@code a()}: the selected uploader uid, or {@code ""}. */
    public String getSelectedUid() {
        ArrayList items = this.items;
        if (items.isEmpty() || this.selectedPosition >= items.size() || this.selectedPosition <= 0) {
            return "";
        }
        Object item = items.get(this.selectedPosition);
        if (!(item instanceof FollowingProfileModelWrapper)) {
            return "";
        }
        FollowingProfileModel profile = ((FollowingProfileModelWrapper) item).getUser_profile();
        if (profile == null) {
            return "";
        }
        BaseUserModel info = profile.getInfo();
        if (info == null) {
            return "";
        }
        String uid = info.getUid();
        return uid == null ? "" : uid;
    }

    /** Shipped {@code b(List)}: replace every profile, keeping the header row. */
    public void submitUploaders(List list) {
        if (list == null) {
            throw new NullPointerException("list");
        }
        int size = this.items.size();
        this.items.clear();
        notifyItemRangeRemoved(0, size);
        FollowingProfileModelWrapper header = new FollowingProfileModelWrapper();
        header.setDefaultItem(1);
        this.items.add(header);
        this.items.addAll(list);
        notifyItemRangeChanged(0, this.items.size());
    }

    @Override
    public int getItemCount() {
        return this.items.size();
    }

    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        if (this.mode == 0) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.cell_following, parent, false);
            return new FollowingHolder(view, this.cardClickListener);
        }
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.cell_video, parent, false);
        return new VideoCardHolder(view, this.cardClickListener, true, null);
    }

    @Override
    public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
        Presentation.bound(holder.itemView);
        if (this.mode == 0) {
            FollowingHolder row = (FollowingHolder) holder;
            FollowingProfileModelWrapper wrapper =
                    (FollowingProfileModelWrapper) this.items.get(position);
            boolean selected = this.selectedPosition == position;
            if (wrapper.getDefaultItem() == 1) {
                row.name.setText(row.name.getContext().getString(R.string.all_dynamic));
                Glide.with(row.avatar.getContext().getApplicationContext())
                        .load(Integer.valueOf(R.mipmap.icon_dynamic))
                        .into(row.avatar);
            } else {
                FollowingProfileModel profile = wrapper.getUser_profile();
                if (profile != null) {
                    BaseUserModel info = profile.getInfo();
                    if (info != null) {
                        row.name.setText(info.getUname());
                        AccountAvatar.load(info.getFace(), row.avatar, AccountAvatar.SIZE_DIALOG);
                    }
                }
            }
            row.indicator.setVisibility(selected ? View.VISIBLE : View.INVISIBLE);
            row.clickView.setSelected(selected);
            return;
        }
        if (holder instanceof VideoCardHolder) {
            ((VideoCardHolder) holder).bindVideo((VideoModel) this.items.get(position));
        }
    }

    /**
     * Shipped {@code E3.c} case 8: after a mode-1 layout pass, hand the focus
     * back to the card that matches the current selection.
     */
    @Override
    public void onViewAttachedToWindow(RecyclerView.ViewHolder holder) {
        super.onViewAttachedToWindow(holder);
        if (this.mode != 1) {
            return;
        }
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (holder.getBindingAdapterPosition() == FollowingUploaderAdapter.this.selectedPosition
                    && holder instanceof VideoCardHolder) {
                ((VideoCardHolder) holder).clickView.requestFocus();
            }
        }, 200L);
    }
}
