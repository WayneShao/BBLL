package com.xx.blbl.ui.dialog;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.DialogInterface;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.Window;
import android.widget.ProgressBar;
import androidx.appcompat.app.AppCompatDialog;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.appcompat.widget.LinearLayoutCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.user.CheckRelationModel;
import com.xx.blbl.model.user.OwnerModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.NetworkManager;
import com.xx.blbl.network.response.BaseBaseResponse;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.network.response.UserDynamicResponse;
import com.xx.blbl.platform.Presentation;
import com.xx.blbl.ui.adapter.video.AvatarThumbnail;
import com.xx.blbl.ui.view.InAppToast;
import com.xx.blbl.ui.adapter.dynamic.FollowingUploaderAdapter;
import java.util.ArrayList;
import java.util.List;

/**
 * Uploader video list opened from the player's "following" button.
 *
 * <p>Port of the shipped {@code m5.h} dialog. The shipped class extended the
 * obfuscated AppCompatDialog base (the public {@link AppCompatDialog}, not
 * {@code AlertDialog}), which is what keeps the inflated
 * {@code dialog_owner_detail} view installed after {@code show()}. The layout,
 * the {@code e5.d(1)} grid adapter, the 20-item pages, the 12-row prefetch
 * threshold, the follow button states and the first-page "scroll to the video
 * that is playing" step are all the shipped ones.</p>
 *
 * <h2>Public contract</h2>
 *
 * <p>Open the dialog through {@link #show(Context, OwnerModel, VideoModel,
 * NetworkManager, OnVideoSelected, DialogInterface.OnDismissListener)}. It is
 * the only place that calls {@link Presentation#show(android.app.Dialog)}, and
 * it follows the shipped order: show, bind the uploader (name and avatar), load
 * page 1, ask for the follow relation, attach the dismiss listener. Never
 * override {@link #show()}: the dialog would be shown twice.</p>
 *
 * <p>A card click resolves the {@link VideoModel} from the adapter list at the
 * clicked position, hands it to {@link OnVideoSelected} and dismisses. The
 * shipped handler ({@code p031e5.i} case 3) additionally copied the owner from
 * the player's current video when the clicked archive had none; that fallback
 * belongs to the caller now, which owns the click-time player state, so this
 * dialog never writes to the model it reports.</p>
 *
 * <p>Two small deviations from the shipped bytecode, both recorded here on
 * purpose:</p>
 * <ul>
 *   <li>later pages notify {@code archives.size()} inserted rows instead of the
 *       whole list size ({@code m5.g} passed the total, which over-reports the
 *       insert range);</li>
 *   <li>an uploader without a face keeps the layout's default avatar instead of
 *       calling the loader with an empty URL.</li>
 * </ul>
 */
public final class UploaderVideosDialog extends AppCompatDialog {

    /** Shipped page size ({@code m5.h.j()}). */
    private static final int PAGE_SIZE = 20;

    /** Shipped prefetch distance ({@code f12060N}). */
    private static final int LOAD_MORE_THRESHOLD = 12;

    /** Shipped span count: three cards per row. */
    private static final int SPAN_COUNT = 3;

    /** Shipped {@code f12062P}: follow state before the relation reply. */
    private static final int FOLLOW_UNKNOWN = -1;

    private static final int FOLLOW_NONE = 0;
    private static final int FOLLOW_DONE = 1;

    /** Receives the video the user picked. */
    public interface OnVideoSelected {
        void onSelected(VideoModel selected);
    }

    private final OwnerModel owner;
    private final VideoModel current;
    private final NetworkManager networkManager;
    private final OnVideoSelected onSelected;

    private final RecyclerView recyclerView;
    private final GridLayoutManager layoutManager;
    private final AppCompatImageView avatar;
    private final AppCompatTextView name;
    private final ProgressBar progressBar;
    private final AppCompatImageView followIcon;
    private final AppCompatTextView followText;
    private final FollowingUploaderAdapter adapter;

    /** Shipped {@code f12058K}. */
    private int page = 1;

    /** Shipped {@code f12059L}; the shipped dialog never cleared it. */
    private final boolean hasMore = true;

    /** Shipped {@code f12061O}. */
    private boolean loading;

    /** Shipped {@code f12062P}. */
    private int followState = FOLLOW_UNKNOWN;

    private UploaderVideosDialog(Context context, OwnerModel owner, VideoModel current,
                                 NetworkManager networkManager, OnVideoSelected onSelected) {
        super(context, R.style.DialogTheme);
        this.owner = owner;
        this.current = current;
        this.networkManager = networkManager;
        this.onSelected = onSelected;

        requestWindowFeature(Window.FEATURE_NO_TITLE);
        View content = LayoutInflater.from(getContext())
                .inflate(R.layout.dialog_owner_detail, null);
        setContentView(content);

        this.recyclerView = (RecyclerView) content.findViewById(R.id.recyclerView);
        this.avatar = (AppCompatImageView) content.findViewById(R.id.image_avatar);
        this.name = (AppCompatTextView) content.findViewById(R.id.text_name);
        this.progressBar = (ProgressBar) content.findViewById(R.id.progressBar);
        this.followIcon = (AppCompatImageView) content.findViewById(R.id.icon_follow);
        this.followText = (AppCompatTextView) content.findViewById(R.id.text_follow);
        ((LinearLayoutCompat) content.findViewById(R.id.button_follow))
                .setOnClickListener(view -> toggleFollow());

        this.adapter = new FollowingUploaderAdapter(1);
        this.adapter.itemClickListener = (view, position) -> onCardClick(position);
        this.recyclerView.setAdapter(this.adapter);

        this.layoutManager = new GridLayoutManager(getContext(), SPAN_COUNT);
        this.recyclerView.setLayoutManager(this.layoutManager);
        this.recyclerView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(RecyclerView view, int dx, int dy) {
                int itemCount = layoutManager.getItemCount();
                int lastVisible = layoutManager.findLastVisibleItemPosition();
                if (loading || itemCount > lastVisible + LOAD_MORE_THRESHOLD || !hasMore) {
                    return;
                }
                load();
            }
        });

        setCanceledOnTouchOutside(true);
    }

    /**
     * Opens the dialog for {@code owner}'s uploads, highlighting {@code current}
     * once page 1 arrives. {@code networkManager} must be the live client; both
     * listeners may be null.
     */
    public static UploaderVideosDialog show(Context context, OwnerModel owner, VideoModel current,
                                            NetworkManager networkManager,
                                            OnVideoSelected onSelected,
                                            DialogInterface.OnDismissListener onDismiss) {
        UploaderVideosDialog dialog = new UploaderVideosDialog(context, owner, current,
                networkManager, onSelected);
        Presentation.show(dialog);
        dialog.bindOwner();
        dialog.load();
        dialog.checkRelation();
        dialog.setOnDismissListener(onDismiss);
        return dialog;
    }

    /** Shipped {@code u.W}: name plus avatar, before the first page is asked for. */
    private void bindOwner() {
        OwnerModel model = this.owner;
        if (model == null) {
            return;
        }
        this.name.setText(model.getName());
        String face = model.getFace();
        if (!TextUtils.isEmpty(face)) {
            AvatarThumbnail.load(face, this.avatar);
        }
    }

    /** Shipped {@code m5.h.j()}. */
    private void load() {
        this.loading = true;
        if (this.page == 1) {
            this.progressBar.setVisibility(View.VISIBLE);
        }
        OwnerModel model = this.owner;
        if (model == null) {
            return;
        }
        this.networkManager.getUserDynamic(model.getMid(), this.page, PAGE_SIZE,
                new DynamicCallback());
    }

    /** Shipped {@code u.W} relation read. */
    private void checkRelation() {
        OwnerModel model = this.owner;
        if (model == null) {
            return;
        }
        this.networkManager.checkUserRelation(model.getMid(), new RelationCheckCallback());
    }

    /**
     * Shipped {@code p031e5.i} case 3, minus the owner fallback: resolve the
     * clicked archive, report it, dismiss.
     */
    private void onCardClick(int position) {
        ArrayList items = this.adapter.items;
        if (position < 0 || position >= items.size()) {
            return;
        }
        Object item = items.get(position);
        if (!(item instanceof VideoModel)) {
            return;
        }
        OnVideoSelected listener = this.onSelected;
        if (listener != null) {
            listener.onSelected((VideoModel) item);
        }
        dismiss();
    }

    /** Shipped {@code A5.a} case 14: only a known state may be toggled. */
    private void toggleFollow() {
        OwnerModel model = this.owner;
        if (model == null || this.followState == FOLLOW_UNKNOWN) {
            return;
        }
        int action = this.followState != FOLLOW_DONE ? 1 : 2;
        this.networkManager.userRelationModify(model.getMid(), action,
                new RelationModifyCallback());
    }

    /**
     * Shipped {@code m5.h.i}: attribute 2 is "followed", 6 is "followed as
     * friend", anything else is "follow".
     */
    private void applyRelation(Integer attribute) {
        if (attribute != null && attribute.intValue() == 2) {
            setFollowed(R.string.followed);
            return;
        }
        if (attribute != null && attribute.intValue() == 6) {
            setFollowed(R.string.follow_as_friend);
            return;
        }
        this.followText.setText(getContext().getString(R.string.follow));
        this.followText.setTextColor(color(R.color.colorAccent));
        this.followIcon.setImageResource(R.drawable.icon_plus);
        this.followIcon.setColorFilter(color(R.color.colorAccent));
        this.followState = FOLLOW_NONE;
    }

    private void setFollowed(int label) {
        this.followText.setText(getContext().getString(label));
        this.followText.setTextColor(color(R.color.grey));
        this.followIcon.setImageResource(R.drawable.icon_check);
        this.followIcon.setColorFilter(color(R.color.grey));
        this.followState = FOLLOW_DONE;
    }

    /** Shipped {@code m5.g} page-1 branch: replace, then reveal the playing row. */
    private void applyFirstPage(List<VideoModel> archives) {
        ArrayList items = this.adapter.items;
        int size = items.size();
        items.clear();
        this.adapter.notifyItemRangeRemoved(0, size);
        items.addAll(archives);
        this.adapter.notifyItemRangeChanged(0, items.size());

        int found = items.size() - 1;
        for (int index = 0; index < items.size(); index++) {
            VideoModel item = (VideoModel) items.get(index);
            VideoModel playing = this.current;
            if (playing == null || playing.getAid() != item.getAid()) {
                if (TextUtils.equals(playing != null ? playing.getBvid() : null,
                        item.getBvid())) {
                    found = index;
                }
            } else {
                found = index;
            }
        }
        if (found < 0 || found >= items.size()) {
            return;
        }
        final int target = found;
        this.recyclerView.post(() -> {
            layoutManager.scrollToPosition(target);
            adapter.selectedPosition = target;
        });
    }

    /** Shipped {@code m5.g} later-page branch: append. */
    private void appendPage(List<VideoModel> archives) {
        ArrayList items = this.adapter.items;
        int start = items.size();
        items.addAll(archives);
        if (archives.size() == 1) {
            this.adapter.notifyItemInserted(start);
        } else {
            this.adapter.notifyItemRangeInserted(start, archives.size());
        }
    }

    private int color(int colorId) {
        return ContextCompat.getColor(getContext(), colorId);
    }

    /** Walks out of the dialog's theme wrapper to the hosting activity. */
    private static Context hostOf(Context context) {
        Context current = context;
        while (current instanceof ContextWrapper) {
            if (current instanceof Activity) {
                return current;
            }
            current = ((ContextWrapper) current).getBaseContext();
        }
        return current;
    }

    private void toast(Throwable throwable) {
        InAppToast.show(hostOf(getContext()),
                String.valueOf(throwable != null ? throwable.getMessage() : null), 0);
    }

    /** Shipped {@code m5.g} case 1: page fetch. */
    private final class DynamicCallback
            implements NetResultCallback<BaseResponse<UserDynamicResponse>> {
        @Override
        public void onFailure(Throwable throwable) {
            toast(throwable);
            loading = false;
            progressBar.setVisibility(View.GONE);
        }

        @Override
        public void onResponse(BaseResponse<UserDynamicResponse> response) {
            UserDynamicResponse data = response != null ? response.getData() : null;
            List<VideoModel> archives = data != null ? data.getArchives() : null;
            if (archives != null) {
                if (page == 1) {
                    applyFirstPage(archives);
                } else {
                    appendPage(archives);
                }
                page++;
            }
            loading = false;
            progressBar.setVisibility(View.GONE);
        }
    }

    /** Shipped {@code m5.g} case 0: relation read, failures stay silent. */
    private final class RelationCheckCallback
            implements NetResultCallback<BaseResponse<CheckRelationModel>> {
        @Override
        public void onFailure(Throwable throwable) {
        }

        @Override
        public void onResponse(BaseResponse<CheckRelationModel> response) {
            CheckRelationModel relation = response != null ? response.getData() : null;
            applyRelation(relation != null ? Integer.valueOf(relation.getAttribute()) : null);
        }
    }

    /** Shipped {@code p031e5.i} case 24: toggle and re-render the button. */
    private final class RelationModifyCallback
            implements NetResultCallback<BaseBaseResponse> {
        @Override
        public void onFailure(Throwable throwable) {
            toast(throwable);
        }

        @Override
        public void onResponse(BaseBaseResponse response) {
            if (response == null || response.getCode() != 0) {
                InAppToast.show(hostOf(getContext()),
                        String.valueOf(response != null ? response.getMessage() : null), 0);
                return;
            }
            int state = followState == FOLLOW_DONE ? FOLLOW_NONE : FOLLOW_DONE;
            followState = state;
            applyRelation(Integer.valueOf(state == FOLLOW_DONE ? 2 : 0));
        }
    }
}
