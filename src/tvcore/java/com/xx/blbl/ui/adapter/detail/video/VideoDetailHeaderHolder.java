package com.xx.blbl.ui.adapter.detail.video;

import android.content.Context;
import android.content.DialogInterface;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.AppCompatButton;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.appcompat.widget.LinearLayoutCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.session.SessionState;
import com.google.android.flexbox.FlexboxLayout;
import com.xx.blbl.R;
import com.xx.blbl.model.common.CheckFavoriteModel;
import com.xx.blbl.model.common.CheckGiveCoinModel;
import com.xx.blbl.model.common.CollectionResultModel;
import com.xx.blbl.model.common.GiveCoinResultModel;
import com.xx.blbl.model.favorite.FavoriteFolderModel;
import com.xx.blbl.model.user.OwnerModel;
import com.xx.blbl.model.video.TagModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.model.video.VideoStatModel;
import com.xx.blbl.model.video.detail.VideoDetailModel;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.NetworkManager;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.network.response.FavoriteFoldersWrapper;
import com.xx.blbl.platform.Presentation;
import com.xx.blbl.playback.VideoId;
import com.xx.blbl.ui.MainActivity;
import com.xx.blbl.ui.adapter.video.AvatarThumbnail;
import com.xx.blbl.ui.adapter.video.CardNavigator;
import com.xx.blbl.ui.adapter.video.ItemFocus;
import com.xx.blbl.ui.adapter.video.VideoAdapterNavigator;
import com.xx.blbl.ui.adapter.video.VideoTextFormat;
import com.xx.blbl.ui.adapter.video.VideoThumbnail;
import com.xx.blbl.ui.view.InAppToast;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import kotlin.Lazy;
import org.koin.java.KoinJavaComponent;

/**
 * Header row of the video detail page.
 *
 * <p>Direct port of the shipped {@code B5.j} holder plus its mode-3 bind branch
 * in {@code p031e5.j} (the block that starts with {@code holder instanceof B5.j}).
 * The holder owns the cover, title, description, owner block, the stat line, the
 * tag chips and the five actions (play, like, coin, favorite, uploader).</p>
 *
 * <p>The shipped holder receives its three network state checks from the bind
 * branch, not from the constructor: like, favorite and coin are queried only
 * when the user is signed in and only for the adapter's current video. The three
 * callbacks recolor their icon and keep the local state the click handlers
 * toggle, exactly like {@code B5.f} and {@code B5.g}.</p>
 *
 * <p>The shipped long-press handlers open their own dialogs: favorite opens the
 * folder multi-choice list of {@code X4.c} case 2, coin opens the
 * {@code give_coin_number} single-choice list. Both confirm handlers repeat the
 * click logic with the dialog's selection.</p>
 */
final class VideoDetailHeaderHolder extends RecyclerView.ViewHolder {

    private static final Lazy<SessionState> CONFIG =
            KoinJavaComponent.inject(SessionState.class, null, null);

    private static final Lazy<NetworkManager> NETWORK =
            KoinJavaComponent.inject(NetworkManager.class, null, null);

    private final VideoDetailAdapter adapter;
    private final AppCompatImageView cover;
    private final AppCompatTextView title;
    private final AppCompatTextView statLine;
    private final AppCompatTextView description;
    private final FlexboxLayout tags;
    private final AppCompatTextView ownerName;
    private final AppCompatImageView avatar;
    private final AppCompatButton play;
    private final AppCompatImageView like;
    private final AppCompatImageView coin;
    private final AppCompatImageView favorite;
    private final LinearLayoutCompat uploader;

    private VideoModel video;
    private List<VideoModel> playlist;
    private boolean liked;
    private boolean collected;
    private boolean coined;

    VideoDetailHeaderHolder(View view, VideoDetailAdapter adapter) {
        super(view);
        this.adapter = adapter;
        this.cover = view.findViewById(R.id.image_cover);
        this.title = view.findViewById(R.id.text_title);
        this.statLine = view.findViewById(R.id.text_subtitle);
        this.description = view.findViewById(R.id.text_description);
        this.tags = view.findViewById(R.id.view_flex_layout);
        this.ownerName = view.findViewById(R.id.text_name);
        this.avatar = view.findViewById(R.id.image_avatar);
        this.play = view.findViewById(R.id.button_play);
        this.like = view.findViewById(R.id.button_like);
        this.coin = view.findViewById(R.id.button_coin);
        this.favorite = view.findViewById(R.id.button_favorite);
        this.uploader = view.findViewById(R.id.button_uploader);

        this.play.setTag("playVideo");
        this.like.setTag("like");
        this.coin.setTag("coin");
        this.favorite.setTag("favorite");
        this.uploader.setTag("uploader");

        this.uploader.setOnClickListener(v -> openUploader());
        this.play.setOnClickListener(v -> openPlay());
        this.like.setOnClickListener(v -> toggleLike());
        this.favorite.setOnClickListener(v -> toggleFavorite());
        this.coin.setOnClickListener(v -> giveCoin());

        this.favorite.setOnLongClickListener(v -> {
            showFavoriteFolders();
            return true;
        });
        this.coin.setOnLongClickListener(v -> {
            showCoinDialog();
            return true;
        });

        View.OnFocusChangeListener focus = (v, hasFocus) -> {
            if (!hasFocus) {
                return;
            }
            ItemFocus listener = this.adapter.currentFocus();
            if (listener != null) {
                listener.onFocus(v, getBindingAdapterPosition());
            }
        };
        this.uploader.setOnFocusChangeListener(focus);
        this.play.setOnFocusChangeListener(focus);
        this.like.setOnFocusChangeListener(focus);
        this.favorite.setOnFocusChangeListener(focus);
        this.coin.setOnFocusChangeListener(focus);
    }

    /** Shipped mode-3 header branch of {@code p031e5.j.onBindViewHolder}. */
    void bind(VideoDetailModel detail, VideoModel video, List<VideoModel> playlist) {
        this.video = video;
        this.playlist = playlist;
        VideoModel view = detail.getView();
        if (view != null) {
            this.title.setText(view.getTitle());
            VideoThumbnail.load(view.getPic(), this.cover);
            if (TextUtils.isEmpty(view.getDesc())) {
                this.description.setVisibility(View.GONE);
            } else {
                this.description.setVisibility(View.VISIBLE);
                this.description.setText(view.getDesc());
            }
            OwnerModel owner = view.getOwner();
            if (owner != null) {
                this.ownerName.setText(owner.getName());
                AvatarThumbnail.load(owner.getFace(), this.avatar);
            }
            VideoStatModel stat = view.getStat();
            if (stat != null) {
                this.statLine.setText(statLine(this.statLine.getContext(), view.getPubdate(), stat));
            }
            if (CONFIG.getValue().isSignedIn && this.video != null) {
                NETWORK.getValue().hasLike(Long.valueOf(this.video.getAid()), this.video.getBvid(),
                        new LikeStateCallback(this));
                NETWORK.getValue().hasCollection(Long.valueOf(this.video.getAid()), this.video.getBvid(),
                        new CollectionStateCallback(this));
                NETWORK.getValue().hasGiveCoin(Long.valueOf(this.video.getAid()), this.video.getBvid(),
                        new CoinStateCallback(this));
            }
        }
        List<TagModel> tagList = detail.getTag();
        if (tagList != null) {
            bindTags(tagList);
        }
    }

    /** Shipped stat line: publish time, views, danmaku, likes, coins, favorites. */
    private static String statLine(Context context, long pubdate, VideoStatModel stat) {
        Date date = new Date(pubdate * 1000L);
        String pattern = date.getYear() == new Date().getYear()
                ? "MM月dd日 HH:mm"
                : "yyyy年MM月dd日 HH:mm";
        String published = new SimpleDateFormat(pattern, Locale.CHINA).format(date);
        return String.format("%s · %s · %s · %s · %s · %s",
                context.getString(R.string.publish_at, published),
                context.getString(R.string.view_, VideoTextFormat.playCount(stat.getView())),
                context.getString(R.string.dm_, VideoTextFormat.playCount(stat.getDanmaku())),
                context.getString(R.string.like_, VideoTextFormat.playCount(stat.getLike())),
                context.getString(R.string.coin_, VideoTextFormat.playCount(stat.getCoin())),
                context.getString(R.string.favorite_, VideoTextFormat.playCount(stat.getFavorite())));
    }

    /** Shipped tag chips; {@code topic} and {@code bgm} tags are skipped. */
    private void bindTags(List<TagModel> tagList) {
        Context context = this.tags.getContext();
        this.tags.removeAllViews();
        for (TagModel tag : tagList) {
            if ("topic".equals(tag.getTag_type()) || "bgm".equals(tag.getTag_type())) {
                continue;
            }
            TextView chip = new TextView(context);
            chip.setText(tag.getTag_name());
            chip.setTag(Long.valueOf(tag.getTag_id()));
            chip.setFocusable(true);
            chip.setClickable(true);
            chip.setTextColor(themeColor(context));
            chip.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                    context.getResources().getDimension(R.dimen.px27));
            FlexboxLayout.LayoutParams params = new FlexboxLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.setMargins(0, 0, 20, 15);
            chip.setLayoutParams(params);
            chip.setPadding(20, 10, 20, 10);
            chip.setBackgroundResource(R.drawable.button_common);
            chip.setOnClickListener(v -> openTag(context, tag));
            this.tags.addView(chip);
        }
    }

    /** Shipped {@code p000a.a.k}: the resolved {@code textColorPrimary} value. */
    private static int themeColor(Context context) {
        TypedValue value = new TypedValue();
        context.getTheme().resolveAttribute(android.R.attr.textColorPrimary, value, true);
        return value.data;
    }

    private static int pink(Context context) {
        return ContextCompat.getColor(context, R.color.pink);
    }

    /** Shipped {@code A5.a} case 1: a tag chip opens search or the channel page. */
    private static void openTag(Context context, TagModel tag) {
        if (!(context instanceof MainActivity)) {
            return;
        }
        MainActivity activity = (MainActivity) context;
        String type = tag.getTag_type();
        String name = tag.getTag_name();
        if (!"new_channel".equals(type)) {
            com.xx.blbl.ui.fragment.main.LegacySearchFragment fragment =
                    new com.xx.blbl.ui.fragment.main.LegacySearchFragment();
            Bundle bundle = new Bundle();
            bundle.putString("keyword", name);
            fragment.setArguments(bundle);
            activity.pushFragment(fragment, "search");
            return;
        }
        com.xx.blbl.ui.fragment.detail.ChannelVideoListFragment fragment =
                new com.xx.blbl.ui.fragment.detail.ChannelVideoListFragment();
        Bundle bundle = new Bundle();
        bundle.putString("title", name);
        bundle.putLong("tagId", tag.getTag_id());
        fragment.setArguments(bundle);
        activity.pushFragment(fragment, "channelDetail");
    }

    /** Shipped play click: the playlist overload when the page carries a list. */
    private void openPlay() {
        VideoModel model = this.video;
        if (model == null) {
            return;
        }
        Context context = this.itemView.getContext();
        List<VideoModel> list = this.playlist;
        if (list != null) {
            VideoAdapterNavigator.openVideoDetailOrPlayer(context, model, list, false);
        } else {
            VideoAdapterNavigator.openVideoDetailOrPlayer(context, model, false);
        }
    }

    /** Shipped favorite click: aid fallback, then toggle the default folder. */
    private void toggleFavorite() {
        VideoModel model = this.video;
        if (model == null) {
            return;
        }
        if (model.getAid() == 0) {
            if (model.getId() != 0) {
                model.setAid(model.getId());
            } else if (!TextUtils.isEmpty(model.getBvid())) {
                model.setAid(VideoId.toAid(model.getBvid()));
            }
        }
        NETWORK.getValue().collection(model.getAid(), !this.collected,
                String.valueOf(CONFIG.getValue().defaultFavoriteId), new CollectionCallback(this));
    }

    /** Shipped like click: {@code 1} to like, {@code 2} to cancel. */
    private void toggleLike() {
        VideoModel model = this.video;
        if (model == null) {
            return;
        }
        NETWORK.getValue().like(Long.valueOf(model.getAid()), model.getBvid(),
                this.liked ? 2 : 1, new LikeCallback(this));
    }

    /** Shipped coin click: the stored count, gated by the already-coined flag. */
    private void giveCoin() {
        if (this.coined) {
            return;
        }
        VideoModel model = this.video;
        if (model == null) {
            return;
        }
        int count = this.itemView.getContext()
                .getSharedPreferences("BLBL", Context.MODE_PRIVATE)
                .getInt("giveCoinNumber", 2);
        NETWORK.getValue().giveCoin(Long.valueOf(model.getAid()), model.getBvid(), count,
                new CoinCallback(this));
    }

    /** Shipped uploader click: the owner's space page. */
    private void openUploader() {
        VideoModel model = this.video;
        if (model == null) {
            return;
        }
        OwnerModel owner = model.getOwner();
        if (owner == null) {
            return;
        }
        CardNavigator.openUserSpace(this.itemView.getContext(), owner.getMid(),
                owner.getName(), owner.getFace());
    }

    /** Shipped favorite long-press: {@code X4.c} case 2 folder multi-choice dialog. */
    private void showFavoriteFolders() {
        NETWORK.getValue().getFavoriteFolders(CONFIG.getValue().userMid,
                new FavoriteFoldersCallback(this));
    }

    /** Shipped coin long-press: the {@code give_coin_number} single-choice dialog. */
    private void showCoinDialog() {
        Context context = this.itemView.getContext();
        final int[] count = {2};
        String[] items = context.getResources().getStringArray(R.array.give_coin_number);
        AlertDialog.Builder builder = new AlertDialog.Builder(context)
                .setTitle(R.string.give_coin)
                .setSingleChoiceItems(items, 1,
                        (dialog, which) -> count[0] = which == 0 ? 1 : 2)
                .setPositiveButton(R.string.confirm,
                        (dialog, which) -> giveCoinFromDialog(count[0], dialog))
                .setNegativeButton(R.string.cancel,
                        (dialog, which) -> dialog.dismiss());
        Presentation.show(builder.create());
    }

    /** Shipped {@code B5.e} case 0: confirm the dialog's coin count. */
    private void giveCoinFromDialog(int count, DialogInterface dialog) {
        VideoModel model = this.video;
        if (model == null) {
            return;
        }
        NETWORK.getValue().giveCoin(Long.valueOf(model.getAid()), model.getBvid(), count,
                new CoinConfirmCallback(this, dialog));
    }

    /** Shipped {@code p076m3.b.r(0, context, message)}. */
    private void toast(CharSequence message) {
        InAppToast.show(this.itemView.getContext(), message, 0);
    }

    private static CharSequence failureMessage(Throwable throwable) {
        return String.valueOf(throwable != null ? throwable.getMessage() : null);
    }

    /** Shipped {@code B5.f} case 1: the initial like state. */
    private static final class LikeStateCallback
            implements NetResultCallback<BaseResponse<Integer>> {

        private final VideoDetailHeaderHolder holder;

        LikeStateCallback(VideoDetailHeaderHolder holder) {
            this.holder = holder;
        }

        @Override
        public void onFailure(Throwable throwable) {
        }

        @Override
        public void onResponse(BaseResponse<Integer> response) {
            Integer value = response != null ? response.getData() : null;
            if (value == null || value.intValue() != 1) {
                this.holder.liked = false;
                this.holder.like.setColorFilter(themeColor(this.holder.like.getContext()));
            } else {
                this.holder.liked = true;
                this.holder.like.setColorFilter(pink(this.holder.like.getContext()));
            }
        }
    }

    /** Shipped {@code B5.g} case 0: the initial favorite state. */
    private static final class CollectionStateCallback
            implements NetResultCallback<BaseResponse<CheckFavoriteModel>> {

        private final VideoDetailHeaderHolder holder;

        CollectionStateCallback(VideoDetailHeaderHolder holder) {
            this.holder = holder;
        }

        @Override
        public void onFailure(Throwable throwable) {
        }

        @Override
        public void onResponse(BaseResponse<CheckFavoriteModel> response) {
            CheckFavoriteModel model = response != null ? response.getData() : null;
            if (model == null || !model.getFavoured()) {
                this.holder.collected = false;
                this.holder.favorite.setColorFilter(
                        themeColor(this.holder.favorite.getContext()));
            } else {
                this.holder.collected = true;
                this.holder.favorite.setColorFilter(pink(this.holder.favorite.getContext()));
            }
        }
    }

    /** Shipped {@code B5.f} case 0: the initial coin state. */
    private static final class CoinStateCallback
            implements NetResultCallback<BaseResponse<CheckGiveCoinModel>> {

        private final VideoDetailHeaderHolder holder;

        CoinStateCallback(VideoDetailHeaderHolder holder) {
            this.holder = holder;
        }

        @Override
        public void onFailure(Throwable throwable) {
        }

        @Override
        public void onResponse(BaseResponse<CheckGiveCoinModel> response) {
            CheckGiveCoinModel model = response != null ? response.getData() : null;
            boolean given = model != null
                    && (model.getMultiply() == 1 || model.getMultiply() == 2);
            if (!given) {
                this.holder.coined = false;
                this.holder.coin.setColorFilter(themeColor(this.holder.coin.getContext()));
            } else {
                this.holder.coined = true;
                this.holder.coin.setColorFilter(pink(this.holder.coin.getContext()));
            }
        }
    }

    /** Shipped {@code B5.f} case 3/default: the like response toggles the icon. */
    private static final class LikeCallback
            implements NetResultCallback<BaseResponse<Integer>> {

        private final VideoDetailHeaderHolder holder;

        LikeCallback(VideoDetailHeaderHolder holder) {
            this.holder = holder;
        }

        @Override
        public void onFailure(Throwable throwable) {
            this.holder.toast(failureMessage(throwable));
        }

        @Override
        public void onResponse(BaseResponse<Integer> response) {
            if (response == null || response.getCode() != 0) {
                this.holder.toast(response != null ? response.getMessage() : null);
                return;
            }
            if (!this.holder.liked) {
                this.holder.liked = true;
                this.holder.like.setColorFilter(pink(this.holder.like.getContext()));
            } else {
                this.holder.liked = false;
                this.holder.like.setColorFilter(themeColor(this.holder.like.getContext()));
            }
        }
    }

    /** Shipped {@code B5.f} case 2: the favorite response toggles the icon. */
    private static final class CollectionCallback
            implements NetResultCallback<BaseResponse<CollectionResultModel>> {

        private final VideoDetailHeaderHolder holder;

        CollectionCallback(VideoDetailHeaderHolder holder) {
            this.holder = holder;
        }

        @Override
        public void onFailure(Throwable throwable) {
            this.holder.toast(failureMessage(throwable));
        }

        @Override
        public void onResponse(BaseResponse<CollectionResultModel> response) {
            if (response == null || response.getCode() != 0) {
                this.holder.toast(response != null ? response.getMessage() : null);
                return;
            }
            if (!this.holder.collected) {
                this.holder.collected = true;
                this.holder.favorite.setColorFilter(pink(this.holder.favorite.getContext()));
            } else {
                this.holder.collected = false;
                this.holder.favorite.setColorFilter(
                        themeColor(this.holder.favorite.getContext()));
            }
        }
    }

    /** Shipped {@code B5.g} case 1: the favorite response of the folder dialog. */
    private static final class CollectionResponseCallback
            implements NetResultCallback<BaseResponse<CollectionResultModel>> {

        private final VideoDetailHeaderHolder holder;

        CollectionResponseCallback(VideoDetailHeaderHolder holder) {
            this.holder = holder;
        }

        @Override
        public void onFailure(Throwable throwable) {
            this.holder.toast(failureMessage(throwable));
        }

        @Override
        public void onResponse(BaseResponse<CollectionResultModel> response) {
            if (response == null || response.getCode() != 0) {
                this.holder.toast(response != null ? response.getMessage() : null);
                return;
            }
            if (!this.holder.collected) {
                this.holder.collected = true;
                this.holder.favorite.setColorFilter(pink(this.holder.favorite.getContext()));
            } else {
                this.holder.collected = false;
                this.holder.favorite.setColorFilter(
                        themeColor(this.holder.favorite.getContext()));
            }
        }
    }

    /** Shipped {@code B5.g} case 2/default: a successful coin also likes. */
    private static final class CoinCallback
            implements NetResultCallback<BaseResponse<GiveCoinResultModel>> {

        private final VideoDetailHeaderHolder holder;

        CoinCallback(VideoDetailHeaderHolder holder) {
            this.holder = holder;
        }

        @Override
        public void onFailure(Throwable throwable) {
            this.holder.toast(failureMessage(throwable));
        }

        @Override
        public void onResponse(BaseResponse<GiveCoinResultModel> response) {
            if (response != null && response.getCode() == 0) {
                this.holder.coined = true;
                this.holder.coin.setColorFilter(pink(this.holder.coin.getContext()));
                this.holder.liked = true;
                this.holder.like.setColorFilter(pink(this.holder.like.getContext()));
            } else {
                this.holder.toast(response != null ? response.getMessage() : null);
            }
        }
    }

    /** Shipped {@code com.google.android.gms.internal.measurement.F1} case 2. */
    private static final class CoinConfirmCallback
            implements NetResultCallback<BaseResponse<GiveCoinResultModel>> {

        private final VideoDetailHeaderHolder holder;
        private final DialogInterface dialog;

        CoinConfirmCallback(VideoDetailHeaderHolder holder, DialogInterface dialog) {
            this.holder = holder;
            this.dialog = dialog;
        }

        @Override
        public void onFailure(Throwable throwable) {
            this.holder.toast(failureMessage(throwable));
        }

        @Override
        public void onResponse(BaseResponse<GiveCoinResultModel> response) {
            if (response == null || response.getCode() != 0) {
                this.holder.toast(response != null ? response.getMessage() : null);
                return;
            }
            this.holder.coined = true;
            this.holder.coin.setColorFilter(pink(this.holder.coin.getContext()));
            this.holder.liked = true;
            this.holder.like.setColorFilter(pink(this.holder.like.getContext()));
            if (this.dialog != null) {
                this.dialog.dismiss();
            }
        }
    }

    /** Shipped {@code X4.c} case 2: build the favorite-folder multi-choice dialog. */
    private static final class FavoriteFoldersCallback
            implements NetResultCallback<BaseResponse<FavoriteFoldersWrapper>> {

        private final VideoDetailHeaderHolder holder;

        FavoriteFoldersCallback(VideoDetailHeaderHolder holder) {
            this.holder = holder;
        }

        @Override
        public void onFailure(Throwable throwable) {
        }

        @Override
        public void onResponse(BaseResponse<FavoriteFoldersWrapper> response) {
            FavoriteFoldersWrapper wrapper = response != null ? response.getData() : null;
            List<FavoriteFolderModel> folders = wrapper != null ? wrapper.getList() : null;
            if (folders == null || folders.isEmpty()) {
                return;
            }
            ArrayList<CharSequence> titles = new ArrayList<>();
            for (FavoriteFolderModel folder : folders) {
                titles.add(folder.getTitle());
            }
            boolean[] checked = new boolean[titles.size()];
            checked[0] = true;
            ArrayList<Integer> selected = new ArrayList<>();
            selected.add(0);
            Context context = this.holder.itemView.getContext();
            AlertDialog.Builder builder = new AlertDialog.Builder(context)
                    .setTitle(R.string.collection)
                    .setMultiChoiceItems(titles.toArray(new CharSequence[0]), checked,
                            (dialog, which, isChecked) -> {
                                if (isChecked) {
                                    selected.add(which);
                                } else {
                                    selected.remove(Integer.valueOf(which));
                                }
                            })
                    .setPositiveButton(R.string.confirm,
                            new FavoriteFoldersConfirm(this.holder, selected, folders))
                    .setNegativeButton(R.string.cancel,
                            (dialog, which) -> dialog.dismiss());
            Presentation.show(builder.create());
        }
    }

    /** Shipped {@code B5.h} case 0: join the checked folder ids and collect. */
    private static final class FavoriteFoldersConfirm
            implements DialogInterface.OnClickListener {

        private final VideoDetailHeaderHolder holder;
        private final ArrayList<Integer> selected;
        private final List<FavoriteFolderModel> folders;

        FavoriteFoldersConfirm(VideoDetailHeaderHolder holder, ArrayList<Integer> selected,
                List<FavoriteFolderModel> folders) {
            this.holder = holder;
            this.selected = selected;
            this.folders = folders;
        }

        @Override
        public void onClick(DialogInterface dialog, int which) {
            VideoModel model = this.holder.video;
            if (model != null) {
                if (model.getAid() == 0 && !TextUtils.isEmpty(model.getBvid())) {
                    model.setAid(VideoId.toAid(model.getBvid()));
                }
                StringBuilder ids = new StringBuilder();
                for (int i = 0; i < this.selected.size(); i++) {
                    int index = this.selected.get(i).intValue();
                    if (index >= 0 && index < this.folders.size()) {
                        ids.append(this.folders.get(index).getId());
                        if (i != this.selected.size() - 1) {
                            ids.append(',');
                        }
                    }
                }
                NETWORK.getValue().collection(model.getAid(), !this.holder.collected,
                        ids.toString(), new CollectionResponseCallback(this.holder));
            }
            dialog.dismiss();
        }
    }
}
