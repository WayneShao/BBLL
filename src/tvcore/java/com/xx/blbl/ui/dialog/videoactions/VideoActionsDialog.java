package com.xx.blbl.ui.dialog.videoactions;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.DialogInterface;
import android.text.TextUtils;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.Window;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatDialog;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.appcompat.widget.LinearLayoutCompat;
import androidx.core.content.ContextCompat;
import com.xx.blbl.R;
import com.xx.blbl.model.common.CheckFavoriteModel;
import com.xx.blbl.model.common.CheckGiveCoinModel;
import com.xx.blbl.model.common.CollectionResultModel;
import com.xx.blbl.model.common.GiveCoinResultModel;
import com.xx.blbl.model.common.TripleActionResultModel;
import com.xx.blbl.model.favorite.FavoriteFolderModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.NetworkManager;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.network.response.FavoriteFoldersWrapper;
import com.xx.blbl.platform.Presentation;
import com.xx.blbl.playback.VideoId;
import com.xx.blbl.ui.MainActivity;
import com.xx.blbl.ui.view.InAppToast;
import java.util.ArrayList;
import java.util.List;
import kotlin.Lazy;
import org.koin.java.KoinJavaComponent;

/**
 * Like / coin / collection dialog for the player.
 *
 * <p>Port of the shipped {@code m5.f} dialog. The shipped class extends the
 * AppCompatDialog base class (obfuscated to a single letter in the republished
 * dex), the public {@link AppCompatDialog}, not {@code AlertDialog}. That
 * matters: an {@code AlertDialog} owns an {@code AlertController} whose
 * {@code onCreate} can replace the content view, so the inflated
 * {@code dialog_action} would be lost after {@code show()}. A plain
 * {@code AppCompatDialog} window keeps the view installed by
 * {@code setContentView}. The nested coin and folder pickers are ordinary
 * {@code AlertDialog.Builder} dialogs, exactly as shipped.</p>
 *
 * <h2>Public contract</h2>
 *
 * <p>Open the dialog through {@link #show(Context)}, {@link #show(Context,
 * VideoModel)} or {@link #show(Context, VideoModel, DialogInterface.OnDismissListener)}.
 * They are the only place that calls {@link Presentation#show(android.app.Dialog)},
 * which is {@code Dialog.show()} on the TV flavour and {@code Dialog.show()}
 * plus the stereo window on RayNeo. Never override {@link #show()}: it would
 * show the dialog twice.</p>
 *
 * <p>The three-argument overload keeps the shipped order of operations:</p>
 * <ol>
 *   <li>{@code show()} first, so the window and its views exist;</li>
 *   <li>bind the model and ask for the three read states ({@code hasLike},
 *       {@code hasCollection}, {@code hasGiveCoin});</li>
 *   <li>attach the dismiss listener last, as {@code fragment/s.java} did.</li>
 * </ol>
 *
 * <p>The model is optional. {@link #show(Context)} opens the dialog with the
 * layout defaults and no video; {@link #setVideoModel(VideoModel)} attaches one
 * later. Action clicks are ignored until a model is present, except for the
 * sign-in gate, which runs first just like the shipped dialog.</p>
 *
 * <p>Behaviour preserved from the shipped dialog: like / coin / collection
 * toggles, the triple action, the long-press coin-amount picker, the long-press
 * favourite-folder picker, key long-press on the focused coin or collection
 * button, the already-acted read states (pink icon plus past-tense label),
 * toasts for failures, and the sign-in gate. The dialog's own
 * {@code getContext()} is a theme wrapper around the activity, so the gate and
 * the toasts resolve the hosting {@link MainActivity} through
 * {@link #activityOf(Context)}; checking {@code getContext() instanceof
 * MainActivity} directly, as the decompiled code did, would silently skip both.</p>
 */
public final class VideoActionsDialog extends AppCompatDialog
        implements View.OnClickListener, View.OnLongClickListener {

    private static final String PREFERENCES = "BLBL";
    private static final String COIN_NUMBER_KEY = "giveCoinNumber";
    private static final int DEFAULT_COIN_NUMBER = 2;

    private static final Lazy<com.xx.blbl.session.SessionState> SESSION =
            KoinJavaComponent.inject(com.xx.blbl.session.SessionState.class, null, null);

    private static final Lazy<NetworkManager> NETWORK =
            KoinJavaComponent.inject(NetworkManager.class, null, null);

    private final com.xx.blbl.session.SessionState session;
    private final NetworkManager networkManager;

    private final AppCompatImageView iconLike;
    private final AppCompatImageView iconCoin;
    private final AppCompatImageView iconCollection;
    private final AppCompatTextView textLike;
    private final AppCompatTextView textCoin;
    private final AppCompatTextView textCollection;
    private final LinearLayoutCompat buttonLike;
    private final LinearLayoutCompat buttonCoin;
    private final LinearLayoutCompat buttonCollection;
    private final AppCompatTextView buttonTriple;

    private VideoModel videoModel;
    private boolean liked;
    private boolean collected;
    private boolean coined;

    /** Opens the dialog with the layout defaults and no video attached. */
    public VideoActionsDialog(Context context) {
        this(context, SESSION.getValue(), NETWORK.getValue());
    }

    VideoActionsDialog(Context context, com.xx.blbl.session.SessionState session, NetworkManager networkManager) {
        super(context, R.style.DialogTheme);
        this.session = session;
        this.networkManager = networkManager;
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        View content = LayoutInflater.from(getContext()).inflate(R.layout.dialog_action, null);
        setContentView(content);
        this.iconLike = (AppCompatImageView) content.findViewById(R.id.icon_like);
        this.iconCoin = (AppCompatImageView) content.findViewById(R.id.icon_coin);
        this.iconCollection = (AppCompatImageView) content.findViewById(R.id.icon_collection);
        this.textLike = (AppCompatTextView) content.findViewById(R.id.text_like);
        this.textCoin = (AppCompatTextView) content.findViewById(R.id.text_coin);
        this.textCollection = (AppCompatTextView) content.findViewById(R.id.text_collection);
        this.buttonLike = (LinearLayoutCompat) content.findViewById(R.id.button_like);
        this.buttonCoin = (LinearLayoutCompat) content.findViewById(R.id.button_coin);
        this.buttonCollection = (LinearLayoutCompat) content.findViewById(R.id.button_collection);
        this.buttonTriple = (AppCompatTextView) content.findViewById(R.id.button_triple);
        this.buttonLike.setOnClickListener(this);
        this.buttonCoin.setOnClickListener(this);
        this.buttonCoin.setOnLongClickListener(this);
        this.buttonCollection.setOnClickListener(this);
        this.buttonCollection.setOnLongClickListener(this);
        this.buttonTriple.setOnClickListener(this);
        if (this.buttonTriple.getParent() instanceof android.view.ViewGroup) {
            android.view.ViewGroup parent = (android.view.ViewGroup) this.buttonTriple.getParent();
            AppCompatTextView watchLaterBtn = new AppCompatTextView(getContext());
            watchLaterBtn.setText(R.string.card_action_add_watch_later);
            watchLaterBtn.setTextColor(this.buttonTriple.getTextColors());
            watchLaterBtn.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, this.buttonTriple.getTextSize());
            watchLaterBtn.setGravity(android.view.Gravity.CENTER);
            watchLaterBtn.setPadding(
                    this.buttonTriple.getPaddingLeft(), this.buttonTriple.getPaddingTop(),
                    this.buttonTriple.getPaddingRight(), this.buttonTriple.getPaddingBottom());
            if (this.buttonTriple.getBackground() != null && this.buttonTriple.getBackground().getConstantState() != null) {
                watchLaterBtn.setBackground(this.buttonTriple.getBackground().getConstantState().newDrawable(getContext().getResources()).mutate());
            }
            watchLaterBtn.setFocusable(true);
            watchLaterBtn.setClickable(true);
            watchLaterBtn.setOnClickListener(v -> {
                VideoModel vm = this.videoModel;
                if (vm != null) {
                    com.xx.blbl.ui.adapter.video.VideoCardAdapter.addToWatchLater(getContext(), vm.getAid(), vm.getBvid());
                }
            });
            android.view.ViewGroup.LayoutParams srcLp = this.buttonTriple.getLayoutParams();
            if (srcLp instanceof android.widget.LinearLayout.LayoutParams) {
                android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(
                        srcLp.width, srcLp.height);
                lp.topMargin = Math.round(10f * getContext().getResources().getDisplayMetrics().density);
                lp.gravity = android.view.Gravity.CENTER_HORIZONTAL;
                parent.addView(watchLaterBtn, lp);
            } else {
                parent.addView(watchLaterBtn);
            }
        }
        setCanceledOnTouchOutside(true);
    }

    /** Opens the dialog with no video; attach one later with {@link #setVideoModel}. */
    public static VideoActionsDialog show(Context context) {
        return show(context, null, null);
    }

    /** Opens the dialog for {@code videoModel} and asks for its read states. */
    public static VideoActionsDialog show(Context context, VideoModel videoModel) {
        return show(context, videoModel, null);
    }

    /**
     * Opens the dialog, binds {@code videoModel} and reports dismissal through
     * {@code onDismiss}. The listener may be null. The order is the shipped
     * one: show, then bind (which issues the three read calls), then attach the
     * dismiss listener. Returns the live dialog.
     */
    public static VideoActionsDialog show(Context context, VideoModel videoModel,
                                          DialogInterface.OnDismissListener onDismiss) {
        VideoActionsDialog dialog = new VideoActionsDialog(context);
        Presentation.show(dialog);
        if (videoModel != null) {
            dialog.setVideoModel(videoModel);
        }
        dialog.setOnDismissListener(onDismiss);
        return dialog;
    }

    public VideoModel getVideoModel() {
        return this.videoModel;
    }

    /**
     * Attaches the video and refreshes the like / collection / coin read
     * states. A null model only clears the reference and makes the action
     * clicks no-ops.
     */
    public void setVideoModel(VideoModel videoModel) {
        this.videoModel = videoModel;
        if (videoModel == null) {
            return;
        }
        this.networkManager.hasLike(videoModel.getAid(), videoModel.getBvid(),
                new LikeReadCallback());
        this.networkManager.hasCollection(videoModel.getAid(), videoModel.getBvid(),
                new CollectionReadCallback());
        this.networkManager.hasGiveCoin(videoModel.getAid(), videoModel.getBvid(),
                new CoinReadCallback());
    }

    @Override
    public void onClick(View view) {
        if (!this.session.isSignedIn) {
            MainActivity activity = activityOf(getContext());
            if (activity == null || activity.isFinishing()) {
                return;
            }
            InAppToast.show(activity, activity.getString(R.string.need_sign_in), 0);
            return;
        }
        if (view == this.buttonLike) {
            VideoModel model = this.videoModel;
            if (model != null) {
                this.networkManager.like(model.getAid(), model.getBvid(),
                        this.liked ? 2 : 1, new LikeCallback());
            }
            return;
        }
        if (view == this.buttonCoin) {
            if (this.coined) {
                return;
            }
            int coinNumber = getContext()
                    .getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                    .getInt(COIN_NUMBER_KEY, DEFAULT_COIN_NUMBER);
            VideoModel model = this.videoModel;
            if (model != null) {
                this.networkManager.giveCoin(model.getAid(), model.getBvid(), coinNumber,
                        new CoinCallback());
            }
            return;
        }
        if (view == this.buttonCollection) {
            VideoModel model = this.videoModel;
            if (model == null) {
                return;
            }
            if (model.getAid() == 0 && !TextUtils.isEmpty(model.getBvid())) {
                model.setAid(VideoId.toAid(model.getBvid()));
            }
            this.networkManager.collection(model.getAid(), !this.collected,
                    String.valueOf(this.session.defaultFavoriteId), new CollectionCallback());
            return;
        }
        if (view == this.buttonTriple) {
            VideoModel model = this.videoModel;
            if ((this.coined && this.collected && this.liked) || model == null) {
                return;
            }
            this.networkManager.tripleAction(model.getAid(), model.getBvid(),
                    new TripleCallback());
        }
    }

    @Override
    public boolean onLongClick(View view) {
        if (view == this.buttonCoin) {
            if (this.coined) {
                return false;
            }
            showCoinDialog(view);
            return true;
        }
        if (view == this.buttonCollection) {
            this.networkManager.getFavoriteFolders(this.session.userMid, new FolderCallback(view));
        }
        return false;
    }

    @Override
    public boolean onKeyLongPress(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
            if (this.buttonCoin.isFocused()) {
                showCoinDialog(this.buttonCoin);
                return true;
            }
            if (this.buttonCollection.isFocused()) {
                this.networkManager.getFavoriteFolders(this.session.userMid,
                        new FolderCallback(this.buttonCollection));
                return true;
            }
        }
        return super.onKeyLongPress(keyCode, event);
    }

    private void showCoinDialog(View anchor) {
        final int[] coinNumber = {DEFAULT_COIN_NUMBER};
        String[] items = anchor.getContext().getResources()
                .getStringArray(R.array.give_coin_number);
        AlertDialog.Builder builder = new AlertDialog.Builder(anchor.getContext());
        builder.setTitle(R.string.give_coin);
        builder.setSingleChoiceItems(items, 1,
                (dialog, which) -> coinNumber[0] = VideoActionRules.coinCountFor(which));
        builder.setPositiveButton(R.string.confirm, (dialog, which) -> {
            VideoModel model = this.videoModel;
            if (model != null) {
                this.networkManager.giveCoin(model.getAid(), model.getBvid(), coinNumber[0],
                        new CoinDialogCallback(dialog));
            }
        });
        builder.setNegativeButton(R.string.cancel, null);
        Presentation.show(builder.create());
    }

    private void showFolderDialog(View anchor, final List<FavoriteFolderModel> folders) {
        List<String> titles = new ArrayList<>();
        for (FavoriteFolderModel folder : folders) {
            titles.add(folder.getTitle());
        }
        boolean[] checked = new boolean[titles.size()];
        checked[0] = true;
        final List<Integer> selected = new ArrayList<>();
        selected.add(Integer.valueOf(0));
        AlertDialog.Builder builder = new AlertDialog.Builder(anchor.getContext());
        builder.setTitle(R.string.collection);
        builder.setMultiChoiceItems(titles.toArray(new CharSequence[0]), checked,
                (dialog, which, isChecked) -> {
                    if (isChecked) {
                        selected.add(Integer.valueOf(which));
                    } else {
                        selected.remove(Integer.valueOf(which));
                    }
                });
        builder.setPositiveButton(R.string.confirm, (dialog, which) -> {
            VideoModel model = this.videoModel;
            if (model != null) {
                if (model.getAid() == 0 && !TextUtils.isEmpty(model.getBvid())) {
                    model.setAid(VideoId.toAid(model.getBvid()));
                }
                this.networkManager.collection(model.getAid(), !this.collected,
                        VideoActionRules.joinFolderIds(folders, selected),
                        new CollectionCallback());
            }
            dialog.dismiss();
        });
        builder.setNegativeButton(R.string.cancel, null);
        Presentation.show(builder.create());
    }

    private void setLiked(boolean value) {
        this.liked = value;
        this.iconLike.setColorFilter(color(value ? R.color.pink : R.color.textColor));
        this.textLike.setText(getContext().getString(value ? R.string.liked_ : R.string.like));
    }

    private void setCollected(boolean value) {
        this.collected = value;
        this.iconCollection.setColorFilter(color(value ? R.color.pink : R.color.textColor));
        this.textCollection.setText(getContext().getString(
                value ? R.string.collection_ : R.string.collection));
    }

    private void setCoined(boolean value) {
        this.coined = value;
        this.iconCoin.setColorFilter(color(value ? R.color.pink : R.color.textColor));
        this.textCoin.setText(getContext().getString(
                value ? R.string.give_coin_ : R.string.give_coin));
    }

    private int color(int colorId) {
        return ContextCompat.getColor(getContext(), colorId);
    }

    /** Walks out of the dialog's theme wrapper to the hosting activity. */
    private static MainActivity activityOf(Context context) {
        Context current = context;
        while (current instanceof ContextWrapper) {
            if (current instanceof MainActivity) {
                return (MainActivity) current;
            }
            current = ((ContextWrapper) current).getBaseContext();
        }
        return current instanceof MainActivity ? (MainActivity) current : null;
    }

    private Context host() {
        MainActivity activity = activityOf(getContext());
        return activity != null ? activity : getContext();
    }

    private void toast(Throwable throwable) {
        InAppToast.show(host(),
                String.valueOf(throwable != null ? throwable.getMessage() : null), 0);
    }

    private void toastMessage(BaseResponse<?> response) {
        InAppToast.show(host(),
                String.valueOf(response != null ? response.getMessage() : null), 0);
    }

    private final class LikeReadCallback implements NetResultCallback<BaseResponse<Integer>> {
        @Override
        public void onFailure(Throwable throwable) {
        }

        @Override
        public void onResponse(BaseResponse<Integer> response) {
            setLiked(VideoActionRules.readLiked(response));
        }
    }

    private final class CollectionReadCallback
            implements NetResultCallback<BaseResponse<CheckFavoriteModel>> {
        @Override
        public void onFailure(Throwable throwable) {
        }

        @Override
        public void onResponse(BaseResponse<CheckFavoriteModel> response) {
            setCollected(VideoActionRules.readCollected(response));
        }
    }

    private final class CoinReadCallback
            implements NetResultCallback<BaseResponse<CheckGiveCoinModel>> {
        @Override
        public void onFailure(Throwable throwable) {
        }

        @Override
        public void onResponse(BaseResponse<CheckGiveCoinModel> response) {
            setCoined(VideoActionRules.readCoined(response));
        }
    }

    private final class LikeCallback implements NetResultCallback<BaseResponse<Integer>> {
        @Override
        public void onFailure(Throwable throwable) {
            MainActivity activity = activityOf(getContext());
            if (activity != null && !activity.isFinishing()) {
                toast(throwable);
            }
        }

        @Override
        public void onResponse(BaseResponse<Integer> response) {
            if (!VideoActionRules.succeeded(response)) {
                MainActivity activity = activityOf(getContext());
                if (activity != null && !activity.isFinishing()) {
                    toastMessage(response);
                }
                return;
            }
            setLiked(!VideoActionsDialog.this.liked);
        }
    }

    private final class CollectionCallback
            implements NetResultCallback<BaseResponse<CollectionResultModel>> {
        @Override
        public void onFailure(Throwable throwable) {
            toast(throwable);
        }

        @Override
        public void onResponse(BaseResponse<CollectionResultModel> response) {
            if (!VideoActionRules.succeeded(response)) {
                toastMessage(response);
                return;
            }
            setCollected(!VideoActionsDialog.this.collected);
        }
    }

    private final class CoinCallback
            implements NetResultCallback<BaseResponse<GiveCoinResultModel>> {
        @Override
        public void onFailure(Throwable throwable) {
            toast(throwable);
        }

        @Override
        public void onResponse(BaseResponse<GiveCoinResultModel> response) {
            if (!VideoActionRules.succeeded(response)) {
                toastMessage(response);
                return;
            }
            setCoined(true);
            setLiked(true);
        }
    }

    private final class CoinDialogCallback
            implements NetResultCallback<BaseResponse<GiveCoinResultModel>> {
        private final DialogInterface dialog;

        CoinDialogCallback(DialogInterface dialog) {
            this.dialog = dialog;
        }

        @Override
        public void onFailure(Throwable throwable) {
            toast(throwable);
        }

        @Override
        public void onResponse(BaseResponse<GiveCoinResultModel> response) {
            if (!VideoActionRules.succeeded(response)) {
                toastMessage(response);
                return;
            }
            setCoined(true);
            setLiked(true);
            this.dialog.dismiss();
        }
    }

    private final class TripleCallback
            implements NetResultCallback<BaseResponse<TripleActionResultModel>> {
        @Override
        public void onFailure(Throwable throwable) {
            toast(throwable);
        }

        @Override
        public void onResponse(BaseResponse<TripleActionResultModel> response) {
            if (!VideoActionRules.succeeded(response)) {
                toastMessage(response);
                return;
            }
            TripleActionResultModel result = response.getData();
            if (result == null) {
                return;
            }
            if (result.getLike()) {
                setLiked(true);
            }
            if (result.getCoin()) {
                setCoined(true);
            }
            if (result.getFav()) {
                setCollected(true);
            }
        }
    }

    private final class FolderCallback
            implements NetResultCallback<BaseResponse<FavoriteFoldersWrapper>> {
        private final View anchor;

        FolderCallback(View anchor) {
            this.anchor = anchor;
        }

        @Override
        public void onFailure(Throwable throwable) {
            toast(throwable);
        }

        @Override
        public void onResponse(BaseResponse<FavoriteFoldersWrapper> response) {
            FavoriteFoldersWrapper wrapper = response != null ? response.getData() : null;
            List<FavoriteFolderModel> folders = wrapper != null ? wrapper.getList() : null;
            if (folders == null || folders.isEmpty()) {
                return;
            }
            showFolderDialog(this.anchor, folders);
        }
    }
}
