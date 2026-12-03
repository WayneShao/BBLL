package com.xx.blbl.ui.fragment.main;

import android.text.TextUtils;
import android.view.View;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.network.NetworkManager;
import com.xx.blbl.ui.MainActivity;
import com.xx.blbl.ui.adapter.dynamic.DynamicVideoAdapter;
import com.xx.blbl.ui.view.WrapContentGirdLayoutManager;
import java.util.ArrayList;
import java.util.List;
import kotlin.Lazy;
import kotlin.coroutines.EmptyCoroutineContext;
import kotlin.jvm.internal.Intrinsics;
import kotlinx.coroutines.BuildersKt;
import kotlinx.coroutines.CoroutineStart;
import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;
import org.koin.java.KoinJavaComponent;

/**
 * Dynamic feed tab: the uploader selector on the left and the video grid on the
 * right.
 *
 * <p>Direct port of the shipped {@code com.xx.blbl.ui.fragment.main.l}. The left
 * list is the {@code e5.d} following/selector adapter; the right grid is the
 * parent-owned {@link DynamicVideoAdapter}. Both paging loops (all-dynamic and
 * per-uploader) keep the shipped state machine: {@code O0} is the page,
 * {@code P0} the offset, {@code T0}/{@code Y0} the in-flight flags and
 * {@code Q0}/{@code Z0} the "has more" flags.</p>
 *
 * <p>R8 renamed the base fragment members used here: {@code r()} is
 * {@code Fragment.isHidden()}, {@code n(int)} is {@code getString(int)},
 * {@code S()} is the IO scope, {@code D0} the main scope, {@code V()} the
 * session holder and {@code e0}/{@code W}/{@code f0} the chrome helpers.</p>
 */
public final class l extends com.xx.blbl.ui.fragment.BaseTabFragment {

    /* JADX INFO: renamed from: G0, reason: collision with root package name */
    public RecyclerView G0;

    /* JADX INFO: renamed from: H0, reason: collision with root package name */
    public RecyclerView H0;

    /* JADX INFO: renamed from: I0, reason: collision with root package name */
    public com.xx.blbl.ui.adapter.dynamic.FollowingUploaderAdapter I0;
    public DynamicVideoAdapter J0;

    /* JADX INFO: renamed from: K0, reason: collision with root package name */
    public WrapContentGirdLayoutManager K0;

    /* JADX INFO: renamed from: L0, reason: collision with root package name */
    public LinearLayoutManager L0;

    /* JADX INFO: renamed from: P0, reason: collision with root package name */
    public long P0;

    /* JADX INFO: renamed from: Q0, reason: collision with root package name */
    public boolean Q0;

    /* JADX INFO: renamed from: R0, reason: collision with root package name */
    public int R0;
    public boolean T0;

    /* JADX INFO: renamed from: U0, reason: collision with root package name */
    public boolean U0;

    /* JADX INFO: renamed from: W0, reason: collision with root package name */
    public int W0;

    /* JADX INFO: renamed from: Y0, reason: collision with root package name */
    public boolean Y0;

    /* JADX INFO: renamed from: Z0, reason: collision with root package name */
    public boolean Z0;

    /* JADX INFO: renamed from: a1, reason: collision with root package name */
    public int a1;
    public final Lazy<NetworkManager> M0 = KoinJavaComponent.inject(NetworkManager.class, null, null);

    /* JADX INFO: renamed from: N0, reason: collision with root package name */
    public final com.xx.blbl.session.SessionState N0 = KoinJavaComponent.get(com.xx.blbl.session.SessionState.class, null, null);
    public int O0 = 1;

    /* JADX INFO: renamed from: S0, reason: collision with root package name */
    public final int S0 = 12;

    /* JADX INFO: renamed from: V0, reason: collision with root package name */
    public final ArrayList V0 = new ArrayList();

    /* JADX INFO: renamed from: X0, reason: collision with root package name */
    public final int X0 = 12;

    public static final void j0(l lVar) {
        com.xx.blbl.ui.adapter.dynamic.FollowingUploaderAdapter dVar = lVar.I0;
        if (dVar != null && dVar.selectedPosition == 0) {
            lVar.T0 = true;
            if (lVar.O0 == 1) {
                lVar.setLoading(true);
                lVar.P0 = 0L;
            }
            BuildersKt.launch(lVar.getIoScope(), EmptyCoroutineContext.INSTANCE, CoroutineStart.DEFAULT, new AllDynamicRequest(lVar, null));
            return;
        }
        lVar.T0 = true;
        if (lVar.O0 == 1) {
            lVar.setLoading(true);
        }
        com.xx.blbl.ui.adapter.dynamic.FollowingUploaderAdapter dVar2 = lVar.I0;
        if (dVar2 == null || TextUtils.isEmpty(dVar2.getSelectedUid())) {
            return;
        }
        NetworkManager networkManager = lVar.M0.getValue();
        com.xx.blbl.ui.adapter.dynamic.FollowingUploaderAdapter dVar3 = lVar.I0;
        Intrinsics.checkNotNull(dVar3);
        networkManager.getUserDynamic(dVar3.getSelectedUid(), lVar.O0, 20, new DynamicTabCallback(lVar, 1));
    }

    @Override // androidx.fragment.app.Fragment
    public final void onHiddenChanged(boolean hidden) {
        DynamicVideoAdapter adapter;
        if (hidden || (adapter = this.J0) == null) {
            return;
        }
        adapter.restoreFocus();
    }

    @Override // androidx.fragment.app.Fragment
    public final void onStart() {
        super.onStart();
        EventBus.getDefault().register(this);
    }

    @Override // androidx.fragment.app.Fragment
    public final void onStop() {
        super.onStop();
        EventBus.getDefault().unregister(this);
    }

    @Override // com.xx.blbl.ui.j
    public final String cacheKey() {
        return "dynamicAllCacheList";
    }

    @Override // com.xx.blbl.ui.j
    public final int contentLayoutRes() {
        return R.layout.fragment_dynamic;
    }

    @Override // com.xx.blbl.ui.j
    public final void onCacheRestored(Object obj) {
        Intrinsics.checkNotNullParameter(obj, "obj");
        if (obj instanceof List) {
            try {
                DynamicVideoAdapter adapter = this.J0;
                if (adapter != null) {
                    adapter.replace((List) obj);
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    @Override // com.xx.blbl.ui.j
    public final void onRetryLoad() {
        if (this.N0.isSignedIn) {
            k0();
            return;
        }
        MainActivity mainActivity = this.hostActivity;
        if (mainActivity != null) {
            mainActivity.openSignIn();
        }
    }

    @Override // com.xx.blbl.ui.j
    public final void bindContentView(View view) {
        this.G0 = (RecyclerView) view.findViewById(R.id.recyclerViewLeft);
        this.H0 = (RecyclerView) view.findViewById(R.id.recyclerViewRight);
        com.xx.blbl.ui.adapter.dynamic.FollowingUploaderAdapter dVar = new com.xx.blbl.ui.adapter.dynamic.FollowingUploaderAdapter(0);
        this.I0 = dVar;
        RecyclerView recyclerView = this.G0;
        if (recyclerView != null) {
            recyclerView.setAdapter(dVar);
        }
        LinearLayoutManager linearLayoutManager = new LinearLayoutManager(view.getContext());
        this.L0 = linearLayoutManager;
        RecyclerView recyclerView2 = this.G0;
        if (recyclerView2 != null) {
            recyclerView2.setLayoutManager(linearLayoutManager);
        }
        DynamicVideoAdapter adapter = new DynamicVideoAdapter();
        this.J0 = adapter;
        RecyclerView recyclerView3 = this.H0;
        if (recyclerView3 != null) {
            recyclerView3.setAdapter(adapter);
        }
        WrapContentGirdLayoutManager wrapContentGirdLayoutManager = new WrapContentGirdLayoutManager(view.getContext(), 3);
        this.K0 = wrapContentGirdLayoutManager;
        RecyclerView recyclerView4 = this.H0;
        if (recyclerView4 != null) {
            recyclerView4.setLayoutManager(wrapContentGirdLayoutManager);
        }
        com.xx.blbl.ui.adapter.dynamic.FollowingUploaderAdapter dVar2 = this.I0;
        if (dVar2 != null) {
            dVar2.itemClickListener = new DynamicTabCallback(this, 2);
        }
        RecyclerView recyclerView5 = this.G0;
        if (recyclerView5 != null) {
            recyclerView5.addOnScrollListener(new k(this, 0));
        }
        RecyclerView recyclerView6 = this.H0;
        if (recyclerView6 != null) {
            recyclerView6.addOnScrollListener(new k(this, 1));
        }
        k0();
    }

    public final void k0() {
        if (!this.N0.isSignedIn) {
            String strN = getString(R.string.need_sign_in);
            Intrinsics.checkNotNullExpressionValue(strN, "getString(...)");
            showErrorPanel(R.mipmap.empty, strN);
        } else {
            showContent();
            this.O0 = 1;
            this.P0 = 0L;
            setLoading(true);
            BuildersKt.launch(getIoScope(), EmptyCoroutineContext.INSTANCE, CoroutineStart.DEFAULT, new DynamicTabFirstLoad(this, null));
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public final void onMessageEvent(String str) {
        RecyclerView recyclerView;
        if ((Intrinsics.areEqual(str, "signIn") || Intrinsics.areEqual(str, "updateUserInfo")) && !isHidden()) {
            k0();
            return;
        }
        if ((Intrinsics.areEqual(str, "clickTab2") || Intrinsics.areEqual(str, "keyMenuPress")) && !isHidden()) {
            k0();
        } else {
            if (!Intrinsics.areEqual(str, "backPressed") || isHidden() || (recyclerView = this.H0) == null) {
                return;
            }
            recyclerView.smoothScrollToPosition(0);
        }
    }

    @Override // com.xx.blbl.ui.j, androidx.fragment.app.Fragment
    public final void onDestroyView() {
        super.onDestroyView();
        this.K0 = null;
        this.I0 = null;
        DynamicVideoAdapter adapter = this.J0;
        if (adapter != null) {
            adapter.clear();
        }
        this.J0 = null;
        this.H0 = null;
        this.G0 = null;
    }
}
