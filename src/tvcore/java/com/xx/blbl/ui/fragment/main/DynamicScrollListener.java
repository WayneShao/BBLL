package com.xx.blbl.ui.fragment.main;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.ui.view.WrapContentGirdLayoutManager;
import kotlin.jvm.internal.Intrinsics;

/* JADX INFO: loaded from: classes.dex */
public final class DynamicScrollListener extends RecyclerView.OnScrollListener {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final /* synthetic */ int listType;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final /* synthetic */ DynamicTabFragment fragment;

    public /* synthetic */ DynamicScrollListener(DynamicTabFragment lVar, int i4) {
        this.listType = i4;
        this.fragment = lVar;
    }

    @Override // androidx.recyclerview.widget.RecyclerView.OnScrollListener
    public final void onScrolled(RecyclerView recyclerView, int i4, int i7) {
        switch (this.listType) {
            case 0:
                Intrinsics.checkNotNullParameter(recyclerView, "recyclerView");
                DynamicTabFragment lVar = this.fragment;
                LinearLayoutManager linearLayoutManager = lVar.uploaderLayoutManager;
                if (linearLayoutManager != null) {
                    lVar.uploaderItemCount = linearLayoutManager.getItemCount();
                    int iA1 = linearLayoutManager.findLastVisibleItemPosition();
                    if (!lVar.isLoadingUploaders && lVar.uploaderItemCount <= iA1 + lVar.uploaderLoadThreshold && lVar.hasMoreUploaders) {
                        lVar.uploaderPage++;
                        lVar.isLoadingUploaders = true;
                        lVar.networkManager.getValue().getFollowing(String.valueOf(lVar.session.userMid), lVar.uploaderPage, new FollowingPageCallback(lVar, 1));
                        break;
                    }
                }
                break;
            default:
                Intrinsics.checkNotNullParameter(recyclerView, "recyclerView");
                DynamicTabFragment lVar2 = this.fragment;
                WrapContentGirdLayoutManager wrapContentGirdLayoutManager = lVar2.videoLayoutManager;
                if (wrapContentGirdLayoutManager != null) {
                    lVar2.videoItemCount = wrapContentGirdLayoutManager.getItemCount();
                    int iA2 = wrapContentGirdLayoutManager.findLastVisibleItemPosition();
                    if (!lVar2.isLoadingVideos && lVar2.videoItemCount <= iA2 + lVar2.videoLoadThreshold && lVar2.hasMoreVideos) {
                        lVar2.videoPage++;
                        DynamicTabFragment.loadDynamicVideos(lVar2);
                        break;
                    }
                }
                break;
        }
    }
}
