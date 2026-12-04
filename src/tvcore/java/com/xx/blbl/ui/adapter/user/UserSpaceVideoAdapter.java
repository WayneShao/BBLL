package com.xx.blbl.ui.adapter.user;

import android.content.Context;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.appcompat.widget.AppCompatButton;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.xx.blbl.R;
import com.xx.blbl.model.ContinuationPlayEnum;
import com.xx.blbl.model.user.CheckRelationModel;
import com.xx.blbl.model.user.UserSpaceInfo;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.NetworkManager;
import com.xx.blbl.network.response.BaseBaseResponse;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.platform.Presentation;
import com.xx.blbl.ui.adapter.video.AvatarThumbnail;
import com.xx.blbl.ui.adapter.video.ItemClick;
import com.xx.blbl.ui.adapter.video.ItemFocus;
import com.xx.blbl.ui.adapter.video.VideoAdapterNavigator;
import com.xx.blbl.ui.adapter.video.VideoCardHolder;
import com.xx.blbl.ui.view.InAppToast;
import java.util.ArrayList;
import java.util.List;
import kotlin.Lazy;
import org.koin.java.KoinJavaComponent;

/**
 * Video grid of the user-space page: one header row followed by the user's
 * videos.
 *
 * <p>Direct port of the shipped {@code p068k5.a}. The shipped class implemented
 * {@code L6.a} (Koin) only to resolve the session state and the
 * {@code NetworkManager}; both lookups are performed with
 * {@link KoinJavaComponent#inject} instead. The two shipped trampolines
 * ({@code p031e5.i} case 21 for the card click and {@code p031e5.k} default for
 * the card focus) are reproduced as the {@link ItemClick}/{@link ItemFocus}
 * fields {@code v} and {@code w}; both store the focused view on {@code f} so
 * the fragment can restore focus.</p>
 *
 * <p>The header row keeps the shipped follow button state machine
 * ({@code A5.e} plus the {@code A5.c} request callbacks): the relation request
 * sets the label from the server {@code attribute}, the space request fills the
 * banner, avatar, name and signature.</p>
 */
public final class UserSpaceVideoAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int TYPE_HEADER = 0;
    private static final int TYPE_VIDEO = 1;

    /** Shipped {@code f11502a}: the loaded videos, header excluded. */
    public final ArrayList<VideoModel> items = new ArrayList<>();

    /** Shipped {@code f11503b}: the session state used for the play-order check. */
    public final Lazy<com.xx.blbl.session.SessionState> session = KoinJavaComponent.inject(com.xx.blbl.session.SessionState.class, null, null);

    /** Shipped {@code f11504c}: the user id of the header. */
    public String userMid = "";

    /** Shipped {@code d}: the user name of the header. */
    public String userName = "";

    /** Shipped {@code e}: the avatar of the header. */
    public String userAvatar = "";

    /** Shipped {@code f11505f}: the view that currently owns the focus. */
    public View lastFocusedView;

    /** Shipped {@code f11506p}: forwarded focus events. */
    public ItemFocus itemFocusListener;

    /** Shipped {@code f11507v}: the card click trampoline. */
    private final ItemClick cardClickListener = new ItemClick() {
        @Override
        public void onClick(View view, int position) {
            openVideo(view, position);
        }
    };

    /** Shipped {@code f11508w}: the card focus trampoline. */
    private final ItemFocus cardFocusListener = new ItemFocus() {
        @Override
        public void onFocus(View view, int position) {
            UserSpaceVideoAdapter.this.lastFocusedView = view;
            if (UserSpaceVideoAdapter.this.itemFocusListener != null) {
                UserSpaceVideoAdapter.this.itemFocusListener.onFocus(view, position);
            }
        }
    };

    @Override
    public int getItemCount() {
        return this.items.size() + 1;
    }

    @Override
    public int getItemViewType(int position) {
        return position == 0 ? TYPE_HEADER : TYPE_VIDEO;
    }

    @Override
    public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
        Presentation.bound(holder.itemView);
        int index = position - 1;
        if (holder instanceof VideoCardHolder && index >= 0 && index < this.items.size()) {
            ((VideoCardHolder) holder).bindVideo(this.items.get(index));
            return;
        }
        if (holder instanceof HeaderHolder) {
            HeaderHolder headerHolder = (HeaderHolder) holder;
            headerHolder.title.setText(this.userName);
            if (TextUtils.isEmpty(this.userMid)) {
                return;
            }
            if (!TextUtils.isEmpty(this.userAvatar)) {
                AvatarThumbnail.load(this.userAvatar, headerHolder.avatar);
            }
            headerHolder.mid = this.userMid;
            headerHolder.checkRelation();
        }
    }

    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType != TYPE_HEADER) {
            return new VideoCardHolder(inflater.inflate(R.layout.cell_video, parent, false),
                    this.cardClickListener, false, this.cardFocusListener);
        }
        return new HeaderHolder(inflater.inflate(R.layout.cell_user_space_top, parent, false),
                this.cardFocusListener);
    }

    /** Shipped {@code p031e5.i} case 21. */
    private void openVideo(View view, int position) {
        int index = position - 1;
        if (index < 0 || index >= this.items.size()) {
            return;
        }
        Context context = view != null ? view.getContext() : null;
        int contType = this.session.getValue().continuationPlayType;
        boolean wantQueue = contType == ContinuationPlayEnum.CurrentList.getOrder()
                || contType == ContinuationPlayEnum.ListLoop.getOrder();
        if (!wantQueue) {
            VideoAdapterNavigator.openVideoDetailOrPlayer(context, this.items.get(index), true);
            return;
        }
        ArrayList<VideoModel> rest = new ArrayList<>(this.items.subList(position, this.items.size()));
        if (contType == ContinuationPlayEnum.ListLoop.getOrder()) {
            for (int i = 0; i < index; i++) {
                rest.add(this.items.get(i));
            }
        }
        VideoAdapterNavigator.openVideoDetailOrPlayer(context, this.items.get(index), rest, true);
    }

    /**
     * Header row of {@code cell_user_space_top}.
     *
     * <p>Direct port of the shipped {@code A5.e} holder, including the follow
     * button state ({@code -1} unknown, {@code 0} not following, {@code 1}
     * following) and the two shipped request callbacks.</p>
     */
    static final class HeaderHolder extends RecyclerView.ViewHolder {

        final View root;
        final AppCompatImageView top;
        final AppCompatImageView avatar;
        final AppCompatTextView title;
        final AppCompatTextView subtitle;
        final AppCompatButton follow;

        private final Lazy<NetworkManager> network =
                KoinJavaComponent.inject(NetworkManager.class, null, null);
        private final ItemFocus onFocusListener;

        /** Shipped {@code f359v}. */
        private int followState = -1;

        /** Shipped {@code f360w}. */
        private String mid = "";

        HeaderHolder(View view, ItemFocus onFocusListener) {
            super(view);
            this.onFocusListener = onFocusListener;
            this.root = view;
            this.top = view.findViewById(R.id.image_top);
            this.avatar = view.findViewById(R.id.image_avatar);
            this.title = view.findViewById(R.id.text_title);
            this.subtitle = view.findViewById(R.id.text_subtitle);
            AppCompatButton button = view.findViewById(R.id.button_follow);
            this.follow = button;
            button.setTag("follow");
            button.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    modifyRelation();
                }
            });
            button.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override
                public void onFocusChange(View v, boolean hasFocus) {
                    if (hasFocus && HeaderHolder.this.onFocusListener != null) {
                        HeaderHolder.this.onFocusListener.onFocus(v,
                                HeaderHolder.this.getBindingAdapterPosition());
                    }
                }
            });
        }

        /** Shipped {@code A5.e.a(Integer)}: apply a server relation attribute. */
        private void applyFollowState(Integer attribute) {
            if (attribute != null && attribute.intValue() == 2) {
                this.follow.setText(this.root.getContext().getString(R.string.followed));
                this.follow.setBackgroundResource(R.drawable.button_common_2);
                this.followState = 1;
            } else if (attribute != null && attribute.intValue() == 6) {
                this.follow.setText(this.root.getContext().getString(R.string.follow_as_friend));
                this.follow.setBackgroundResource(R.drawable.button_common_2);
                this.followState = 1;
            } else {
                this.follow.setText(this.root.getContext().getString(R.string.follow));
                this.follow.setBackgroundResource(R.drawable.button_common);
                this.followState = 0;
            }
        }

        /** Shipped header branch of {@code p068k5.a.onBindViewHolder}. */
        void checkRelation() {
            this.network.getValue().checkUserRelation(this.mid,
                    new NetResultCallback<BaseResponse<CheckRelationModel>>() {
                        @Override
                        public void onFailure(Throwable throwable) {
                        }

                        @Override
                        public void onResponse(BaseResponse<CheckRelationModel> response) {
                            CheckRelationModel relation =
                                    response != null ? response.getData() : null;
                            HeaderHolder.this.applyFollowState(
                                    relation != null ? Integer.valueOf(relation.getAttribute()) : null);
                        }
                    });
            this.network.getValue().getUserSpace(this.mid,
                    new NetResultCallback<BaseResponse<UserSpaceInfo>>() {
                        @Override
                        public void onFailure(Throwable throwable) {
                        }

                        @Override
                        public void onResponse(BaseResponse<UserSpaceInfo> response) {
                            UserSpaceInfo info = response != null ? response.getData() : null;
                            if (info == null) {
                                return;
                            }
                            String face = info.getFace();
                            if (face != null && !TextUtils.isEmpty(face)) {
                                AvatarThumbnail.load(face, HeaderHolder.this.avatar);
                            }
                            String topPhoto = info.getTop_photo();
                            if (topPhoto != null && !TextUtils.isEmpty(topPhoto)) {
                                Glide.with(HeaderHolder.this.root.getContext().getApplicationContext())
                                        .asDrawable()
                                        .load(topPhoto)
                                        .into(HeaderHolder.this.top);
                            }
                            String name = info.getName();
                            if (name != null && !TextUtils.isEmpty(name)) {
                                HeaderHolder.this.title.setText(name);
                            }
                            String sign = info.getSign();
                            if (sign != null && !TextUtils.isEmpty(sign)) {
                                HeaderHolder.this.subtitle.setText(sign);
                            }
                        }
                    });
        }

        /** Shipped {@code A5.a} case 0: toggle the relation. */
        private void modifyRelation() {
            if (this.followState == -1 || TextUtils.isEmpty(this.mid)) {
                return;
            }
            this.network.getValue().userRelationModify(this.mid,
                    this.followState != 1 ? 1 : 2,
                    new NetResultCallback<BaseBaseResponse>() {
                        @Override
                        public void onFailure(Throwable throwable) {
                            InAppToast.show(HeaderHolder.this.root.getContext(),
                                    String.valueOf(throwable != null ? throwable.getMessage() : null),
                                    0);
                        }

                        @Override
                        public void onResponse(BaseBaseResponse response) {
                            if (response != null && response.getCode() == 0) {
                                int next = HeaderHolder.this.followState == 1 ? 0 : 1;
                                HeaderHolder.this.followState = next;
                                HeaderHolder.this.applyFollowState(
                                        Integer.valueOf(next == 1 ? 2 : 0));
                                return;
                            }
                            InAppToast.show(HeaderHolder.this.root.getContext(),
                                    String.valueOf(response != null ? response.getMessage() : null),
                                    0);
                        }
                    });
        }
    }
}
