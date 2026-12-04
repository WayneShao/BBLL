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
public final class DynamicTabFragment extends com.xx.blbl.ui.fragment.BaseTabFragment {

    /* JADX INFO: renamed from: G0, reason: collision with root package name */
    public RecyclerView uploaderRecyclerView;

    /* JADX INFO: renamed from: H0, reason: collision with root package name */
    public RecyclerView videoRecyclerView;

    /* JADX INFO: renamed from: I0, reason: collision with root package name */
    public com.xx.blbl.ui.adapter.dynamic.FollowingUploaderAdapter uploaderAdapter;
    public DynamicVideoAdapter videoAdapter;

    /* JADX INFO: renamed from: K0, reason: collision with root package name */
    public WrapContentGirdLayoutManager videoLayoutManager;

    /* JADX INFO: renamed from: L0, reason: collision with root package name */
    public LinearLayoutManager uploaderLayoutManager;

    /* JADX INFO: renamed from: P0, reason: collision with root package name */
    public long dynamicOffset;

    /* JADX INFO: renamed from: Q0, reason: collision with root package name */
    public boolean hasMoreVideos;

    /* JADX INFO: renamed from: R0, reason: collision with root package name */
    public int videoItemCount;
    public boolean isLoadingVideos;

    /* JADX INFO: renamed from: U0, reason: collision with root package name */
    public boolean followingCacheApplied;

    /* JADX INFO: renamed from: W0, reason: collision with root package name */
    public int uploaderItemCount;

    /* JADX INFO: renamed from: Y0, reason: collision with root package name */
    public boolean isLoadingUploaders;

    /* JADX INFO: renamed from: Z0, reason: collision with root package name */
    public boolean hasMoreUploaders;

    /* JADX INFO: renamed from: a1, reason: collision with root package name */
    public int uploaderPage;
    public final Lazy<NetworkManager> networkManager = KoinJavaComponent.inject(NetworkManager.class, null, null);

    /* JADX INFO: renamed from: N0, reason: collision with root package name */
    public final com.xx.blbl.session.SessionState session = KoinJavaComponent.get(com.xx.blbl.session.SessionState.class, null, null);
    public int videoPage = 1;

    /* JADX INFO: renamed from: S0, reason: collision with root package name */
    public final int videoLoadThreshold = 12;

    /* JADX INFO: renamed from: V0, reason: collision with root package name */
    public final ArrayList loadedUploaderMids = new ArrayList();

    /* JADX INFO: renamed from: X0, reason: collision with root package name */
    public final int uploaderLoadThreshold = 12;
    public android.widget.TextView dynamicTypeButton;
    public com.xx.blbl.model.dynamic.DynamicTypeFilter dynamicTypeFilter = com.xx.blbl.model.dynamic.DynamicTypeFilter.VIDEO;
    public String dynamicFeedOffset = "";
    public int dynamicRequestGen = 0;

    public final void syncDynamicTypeButtonVisibility() {
        if (this.dynamicTypeButton == null) {
            return;
        }
        boolean isAllTab = this.uploaderAdapter == null || this.uploaderAdapter.selectedPosition == 0;
        this.dynamicTypeButton.setVisibility(isAllTab ? View.VISIBLE : View.GONE);
        if (getContext() != null) {
            this.dynamicTypeButton.setText(getString(R.string.dynamic_type_button_prefix) + this.dynamicTypeFilter.getLabel());
        }
    }

    public static final void loadDynamicVideos(DynamicTabFragment lVar) {
        lVar.syncDynamicTypeButtonVisibility();
        com.xx.blbl.ui.adapter.dynamic.FollowingUploaderAdapter dVar = lVar.uploaderAdapter;
        if (dVar != null && dVar.selectedPosition == 0) {
            // Every request gets its own generation and page snapshot. Only the
            // newest request may touch the grid, offsets or paging flags.
            final int requestGen = ++lVar.dynamicRequestGen;
            final int requestedPage = lVar.videoPage;
            lVar.isLoadingVideos = true;
            if (requestedPage == 1) {
                lVar.setLoading(true);
                lVar.dynamicOffset = 0L;
                lVar.dynamicFeedOffset = "";
            }
            if (lVar.dynamicTypeFilter == com.xx.blbl.model.dynamic.DynamicTypeFilter.VIDEO) {
                BuildersKt.launch(lVar.getIoScope(), EmptyCoroutineContext.INSTANCE, CoroutineStart.DEFAULT,
                        new AllDynamicRequest(lVar, requestGen, requestedPage, null));
            } else {
                lVar.networkManager.getValue().getDynamicFeedAll(
                        lVar.dynamicTypeFilter.getValue(),
                        lVar.dynamicFeedOffset,
                        requestedPage,
                        new com.xx.blbl.network.NetResultCallback<com.xx.blbl.network.response.BaseResponse<com.xx.blbl.network.response.DynamicFeedAllResponse>>() {
                            @Override
                            public void onFailure(Throwable th) {
                                if (!lVar.isDynamicRequestActive(requestGen)) {
                                    return;
                                }
                                lVar.isLoadingVideos = false;
                                if (lVar.videoPage == requestedPage) {
                                    lVar.videoPage = Math.max(1, requestedPage - 1);
                                }
                                lVar.setLoading(false);
                            }

                            @Override
                            public void onResponse(com.xx.blbl.network.response.BaseResponse<com.xx.blbl.network.response.DynamicFeedAllResponse> resp) {
                                if (!lVar.isDynamicRequestActive(requestGen)) {
                                    return;
                                }
                                lVar.isLoadingVideos = false;
                                lVar.setLoading(false);
                                com.xx.blbl.network.response.DynamicFeedAllResponse data = resp == null ? null : resp.getData();
                                if (data == null) {
                                    lVar.hasMoreVideos = false;
                                    return;
                                }
                                lVar.dynamicFeedOffset = data.getOffset() == null ? "" : data.getOffset();
                                lVar.hasMoreVideos = data.getHas_more();
                                List<com.xx.blbl.model.video.VideoModel> models = com.xx.blbl.network.response.DynamicFeedAllResponse.toVideoModels(data);
                                DynamicVideoAdapter adapter = lVar.videoAdapter;
                                if (adapter != null) {
                                    if (requestedPage == 1) {
                                        adapter.replace(models);
                                        if (lVar.videoLayoutManager != null) {
                                            lVar.videoLayoutManager.scrollToPosition(0);
                                        }
                                    } else if (!models.isEmpty()) {
                                        adapter.append(models);
                                    }
                                }
                                // Commit the page only after a successful response.
                                lVar.videoPage = requestedPage;
                            }
                        });
            }
            return;
        }
        final int requestGen = ++lVar.dynamicRequestGen;
        final int requestedPage = lVar.videoPage;
        lVar.isLoadingVideos = true;
        if (requestedPage == 1) {
            lVar.setLoading(true);
        }
        com.xx.blbl.ui.adapter.dynamic.FollowingUploaderAdapter dVar2 = lVar.uploaderAdapter;
        if (dVar2 == null || TextUtils.isEmpty(dVar2.getSelectedUid())) {
            return;
        }
        NetworkManager networkManager = lVar.networkManager.getValue();
        com.xx.blbl.ui.adapter.dynamic.FollowingUploaderAdapter dVar3 = lVar.uploaderAdapter;
        Intrinsics.checkNotNull(dVar3);
        networkManager.getUserDynamic(dVar3.getSelectedUid(), requestedPage, 20,
                new DynamicTabCallback(lVar, 1, requestGen, requestedPage));
    }

    /** {@code true} when {@code requestGen} still owns the dynamic grid and the view exists. */
    public final boolean isDynamicRequestActive(int requestGen) {
        return requestGen == this.dynamicRequestGen && getView() != null;
    }

    @Override // androidx.fragment.app.Fragment
    public final void onHiddenChanged(boolean hidden) {
        DynamicVideoAdapter adapter;
        if (hidden || (adapter = this.videoAdapter) == null) {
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
                DynamicVideoAdapter adapter = this.videoAdapter;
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
        if (this.session.isSignedIn) {
            refreshDynamicTab();
            return;
        }
        MainActivity mainActivity = this.hostActivity;
        if (mainActivity != null) {
            mainActivity.openSignIn();
        }
    }

    @Override // com.xx.blbl.ui.j
    public final void bindContentView(View view) {
        this.uploaderRecyclerView = (RecyclerView) view.findViewById(R.id.recyclerViewLeft);
        this.videoRecyclerView = (RecyclerView) view.findViewById(R.id.recyclerViewRight);
        this.dynamicTypeButton = (android.widget.TextView) view.findViewById(R.id.button_dynamic_type);
        if (this.dynamicTypeButton != null) {
            this.dynamicTypeButton.setOnClickListener(v -> {
                if (getContext() == null) return;
                com.xx.blbl.ui.dialog.DynamicTypeDialog.show(getContext(), dynamicTypeFilter, next -> {
                    if (next != null && next != dynamicTypeFilter) {
                        dynamicTypeFilter = next;
                        syncDynamicTypeButtonVisibility();
                        videoPage = 1;
                        dynamicOffset = 0L;
                        dynamicFeedOffset = "";
                        hasMoreVideos = true;
                        loadDynamicVideos(DynamicTabFragment.this);
                    }
                });
            });
        }
        syncDynamicTypeButtonVisibility();
        com.xx.blbl.ui.adapter.dynamic.FollowingUploaderAdapter dVar = new com.xx.blbl.ui.adapter.dynamic.FollowingUploaderAdapter(0);
        this.uploaderAdapter = dVar;
        RecyclerView recyclerView = this.uploaderRecyclerView;
        if (recyclerView != null) {
            recyclerView.setAdapter(dVar);
        }
        LinearLayoutManager linearLayoutManager = new LinearLayoutManager(view.getContext());
        this.uploaderLayoutManager = linearLayoutManager;
        RecyclerView recyclerView2 = this.uploaderRecyclerView;
        if (recyclerView2 != null) {
            recyclerView2.setLayoutManager(linearLayoutManager);
        }
        DynamicVideoAdapter adapter = new DynamicVideoAdapter();
        this.videoAdapter = adapter;
        RecyclerView recyclerView3 = this.videoRecyclerView;
        if (recyclerView3 != null) {
            recyclerView3.setAdapter(adapter);
        }
        WrapContentGirdLayoutManager wrapContentGirdLayoutManager = new WrapContentGirdLayoutManager(view.getContext(), 3);
        this.videoLayoutManager = wrapContentGirdLayoutManager;
        RecyclerView recyclerView4 = this.videoRecyclerView;
        if (recyclerView4 != null) {
            recyclerView4.setLayoutManager(wrapContentGirdLayoutManager);
        }
        com.xx.blbl.ui.adapter.dynamic.FollowingUploaderAdapter dVar2 = this.uploaderAdapter;
        if (dVar2 != null) {
            dVar2.itemClickListener = new DynamicTabCallback(this, 2);
        }
        RecyclerView recyclerView5 = this.uploaderRecyclerView;
        if (recyclerView5 != null) {
            recyclerView5.addOnScrollListener(new DynamicScrollListener(this, 0));
        }
        RecyclerView recyclerView6 = this.videoRecyclerView;
        if (recyclerView6 != null) {
            recyclerView6.addOnScrollListener(new DynamicScrollListener(this, 1));
        }
        refreshDynamicTab();
    }

    public final void refreshDynamicTab() {
        if (!this.session.isSignedIn) {
            String strN = getString(R.string.need_sign_in);
            Intrinsics.checkNotNullExpressionValue(strN, "getString(...)");
            showErrorPanel(R.mipmap.empty, strN);
        } else {
            showContent();
            this.videoPage = 1;
            this.dynamicOffset = 0L;
            setLoading(true);
            BuildersKt.launch(getIoScope(), EmptyCoroutineContext.INSTANCE, CoroutineStart.DEFAULT, new DynamicTabFirstLoad(this, null));
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public final void onMessageEvent(String str) {
        RecyclerView recyclerView;
        if ((Intrinsics.areEqual(str, "signIn") || Intrinsics.areEqual(str, "updateUserInfo")) && !isHidden()) {
            refreshDynamicTab();
            return;
        }
        if ((Intrinsics.areEqual(str, "clickTab2") || Intrinsics.areEqual(str, "keyMenuPress")) && !isHidden()) {
            refreshDynamicTab();
        } else {
            if (!Intrinsics.areEqual(str, "backPressed") || isHidden() || (recyclerView = this.videoRecyclerView) == null) {
                return;
            }
            recyclerView.smoothScrollToPosition(0);
        }
    }

    @Override // com.xx.blbl.ui.j, androidx.fragment.app.Fragment
    public final void onDestroyView() {
        super.onDestroyView();
        this.dynamicRequestGen++;
        this.dynamicTypeButton = null;
        this.videoLayoutManager = null;
        this.uploaderAdapter = null;
        DynamicVideoAdapter adapter = this.videoAdapter;
        if (adapter != null) {
            adapter.clear();
        }
        this.videoAdapter = null;
        this.videoRecyclerView = null;
        this.uploaderRecyclerView = null;
    }
}
