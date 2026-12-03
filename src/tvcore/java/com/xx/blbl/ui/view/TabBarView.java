package com.xx.blbl.ui.view;

import android.content.Context;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import android.widget.FrameLayout;
import androidx.appcompat.widget.AppCompatImageView;
import com.xx.blbl.R;
import com.xx.blbl.ui.MainActivity;
import com.xx.blbl.ui.fragment.SettingsFragment;
import java.util.ArrayList;
import kotlin.Lazy;
import kotlin.jvm.internal.Intrinsics;
import org.koin.core.Koin;
import org.koin.core.component.KoinComponent;
import org.koin.core.context.GlobalContext;
import org.koin.java.KoinJavaComponent;

/**
 * Left navigation rail of the TV build.
 *
 * <p>Port of the shipped {@code TabBarView}: six clickable rail entries (home,
 * category, dynamic, live, me, search), the settings button and the avatar.
 * Selecting an entry recolours the whole rail with the theme's
 * {@code tabBarSelected}/{@code tabBarNormal} values and notifies the caller
 * through {@link OnTabClickListener}. The avatar opens the account dialog when
 * signed in and the sign-in page otherwise.</p>
 *
 * <p>The avatar image and the account dialog are shared with the "me" tab:
 * {@link AccountAvatar} and {@link AccountDialog} own that code so both entry
 * points behave identically and the dialog is shown exactly once through
 * {@code Presentation.show}.</p>
 */
/* JADX INFO: loaded from: classes.dex */
public final class TabBarView extends FrameLayout implements View.OnClickListener, KoinComponent {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final Lazy<com.xx.blbl.session.SessionState> sessionLazy;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final ArrayList<AppCompatImageView> tabButtons;

    /* JADX INFO: renamed from: c, reason: collision with root package name */
    public final AppCompatImageView searchButton;

    /* JADX INFO: renamed from: d, reason: collision with root package name */
    public final AppCompatImageView settingButton;

    /* JADX INFO: renamed from: e, reason: collision with root package name */
    public final AppCompatImageView avatarImageView;

    /* JADX INFO: renamed from: f, reason: collision with root package name */
    public OnTabClickListener tabClickListener;

    /* JADX INFO: renamed from: p, reason: collision with root package name */
    public final TypedValue selectedColorValue;

    /* JADX INFO: renamed from: v, reason: collision with root package name */
    public final TypedValue normalColorValue;

    /** Callback for a rail entry; the argument is the shipped tab index. */
    public interface OnTabClickListener {
        void onTabClick(int index);
    }

    /* JADX WARN: 'super' call moved to the top of the method (can break code semantics) */
    public TabBarView(Context context, AttributeSet attributeSet) {
        super(context, attributeSet);
        Intrinsics.checkNotNullParameter(context, "context");
        this.sessionLazy = KoinJavaComponent.inject(com.xx.blbl.session.SessionState.class, null, null);
        ArrayList<AppCompatImageView> arrayList = new ArrayList<>();
        this.tabButtons = arrayList;
        TypedValue typedValue = new TypedValue();
        this.selectedColorValue = typedValue;
        TypedValue typedValue2 = new TypedValue();
        this.normalColorValue = typedValue2;
        View.inflate(getContext(), R.layout.view_tab_bar, this);
        View viewFindViewById = findViewById(R.id.button_home);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById, "findViewById(...)");
        AppCompatImageView appCompatImageView = (AppCompatImageView) viewFindViewById;
        arrayList.add(appCompatImageView);
        View viewFindViewById2 = findViewById(R.id.button_category);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById2, "findViewById(...)");
        AppCompatImageView appCompatImageView2 = (AppCompatImageView) viewFindViewById2;
        arrayList.add(appCompatImageView2);
        View viewFindViewById3 = findViewById(R.id.button_dynamic);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById3, "findViewById(...)");
        AppCompatImageView appCompatImageView3 = (AppCompatImageView) viewFindViewById3;
        arrayList.add(appCompatImageView3);
        View viewFindViewById4 = findViewById(R.id.button_live);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById4, "findViewById(...)");
        AppCompatImageView appCompatImageView4 = (AppCompatImageView) viewFindViewById4;
        arrayList.add(appCompatImageView4);
        View viewFindViewById5 = findViewById(R.id.button_me);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById5, "findViewById(...)");
        AppCompatImageView appCompatImageView5 = (AppCompatImageView) viewFindViewById5;
        arrayList.add(appCompatImageView5);
        appCompatImageView.setOnClickListener(this);
        appCompatImageView2.setOnClickListener(this);
        appCompatImageView3.setOnClickListener(this);
        appCompatImageView4.setOnClickListener(this);
        appCompatImageView5.setOnClickListener(this);
        updateTabAppearance(appCompatImageView, true);
        updateTabAppearance(appCompatImageView2, false);
        updateTabAppearance(appCompatImageView3, false);
        updateTabAppearance(appCompatImageView4, false);
        updateTabAppearance(appCompatImageView5, false);
        getContext().getTheme().resolveAttribute(R.attr.tabBarSelected, typedValue, true);
        getContext().getTheme().resolveAttribute(R.attr.tabBarNormal, typedValue2, true);
        View viewFindViewById6 = findViewById(R.id.button_search);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById6, "findViewById(...)");
        AppCompatImageView appCompatImageView6 = (AppCompatImageView) viewFindViewById6;
        this.searchButton = appCompatImageView6;
        appCompatImageView6.setOnClickListener(this);
        arrayList.add(appCompatImageView6);
        updateTabAppearance(appCompatImageView6, false);
        View viewFindViewById7 = findViewById(R.id.button_setting);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById7, "findViewById(...)");
        AppCompatImageView appCompatImageView7 = (AppCompatImageView) viewFindViewById7;
        this.settingButton = appCompatImageView7;
        appCompatImageView7.setOnClickListener(this);
        View viewFindViewById8 = findViewById(R.id.image_avatar);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById8, "findViewById(...)");
        AppCompatImageView appCompatImageView8 = (AppCompatImageView) viewFindViewById8;
        this.avatarImageView = appCompatImageView8;
        appCompatImageView8.setOnClickListener(this);
        refreshAvatar();
    }

    private com.xx.blbl.session.SessionState getTempManager() {
        return this.sessionLazy.getValue();
    }

    public final void selectTab(int i4) {
        int size = this.tabButtons.size();
        for (int i7 = 0; i7 < size; i7++) {
            updateTabAppearance(this.tabButtons.get(i7), i4 == i7);
        }
    }

    public final void updateTabAppearance(View view, boolean z7) {
        if (view instanceof AppCompatImageView) {
            AppCompatImageView appCompatImageView = (AppCompatImageView) view;
            appCompatImageView.setColorFilter((z7 ? this.selectedColorValue : this.normalColorValue).data);
            appCompatImageView.setSelected(z7);
        }
    }

    /** Shipped avatar refresh: default avatar when signed out, else the account image. */
    public final void refreshAvatar() {
        AppCompatImageView appCompatImageView = this.avatarImageView;
        com.xx.blbl.session.SessionState session = getTempManager();
        if (!session.isSignedIn) {
            AccountAvatar.loadDefault(appCompatImageView);
            return;
        }
        String str = session.avatarUrl;
        if (TextUtils.isEmpty(str)) {
            return;
        }
        AccountAvatar.load(str, appCompatImageView, AccountAvatar.SIZE_RAIL);
    }

    @Override // org.koin.core.component.KoinComponent
    public Koin getKoin() {
        return GlobalContext.INSTANCE.get();
    }

    public final OnTabClickListener getOnTabClick() {
        return this.tabClickListener;
    }

    @Override // android.view.View.OnClickListener
    public final void onClick(View view) {
        ArrayList<AppCompatImageView> arrayList = this.tabButtons;
        for (int i4 = 0; i4 < 5; i4++) {
            if (Intrinsics.areEqual(view, arrayList.get(i4))) {
                selectTab(i4);
                dispatchTabClick(i4);
                return;
            }
        }
        if (Intrinsics.areEqual(view, this.searchButton)) {
            selectTab(5);
            dispatchTabClick(5);
            return;
        }
        if (Intrinsics.areEqual(view, this.settingButton)) {
            if (getContext() instanceof MainActivity) {
                ((MainActivity) getContext()).pushFragment(new SettingsFragment(), "setting");
            }
            return;
        }
        if (Intrinsics.areEqual(view, this.avatarImageView)) {
            if (getTempManager().isSignedIn) {
                // Shared with the "me" tab; shows the dialog exactly once
                // through Presentation.show on both flavours.
                AccountDialog.show(getContext());
            } else if (getContext() instanceof MainActivity) {
                ((MainActivity) getContext()).openSignIn();
            }
        }
    }

    private void dispatchTabClick(int i4) {
        OnTabClickListener onTabClickListener = this.tabClickListener;
        if (onTabClickListener != null) {
            onTabClickListener.onTabClick(i4);
        }
    }

    public final void setOnTabClick(OnTabClickListener onTabClickListener) {
        this.tabClickListener = onTabClickListener;
    }
}
