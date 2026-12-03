package com.xx.blbl.ui.fragment.live;

import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.network.response.LiveListWrapper;

/**
 * Reload callback for the live tab's first page.
 *
 * <p>Direct port of the shipped {@code e5.i} <em>for the only selector that is
 * reachable from this tree</em>: {@code 26}, constructed by {@link d#i0} and
 * {@link d#onMessageEvent} as {@code new i(this, 26)}. In the shipped class
 * that selector falls through the {@code onResponse}/{@code onFailure} switch
 * to the default branch, which is the live-list branch reproduced here.</p>
 *
 * <p>Selectors {@code 24} and {@code 25} belong to the {@code m5.h} /
 * {@code m5.j} screens, which are not part of this source tree; they are not
 * reproduced rather than being stubbed with guessed behaviour.</p>
 */
public final class LiveListReloadCallback implements NetResultCallback {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final int requestType;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final Object target;

    public LiveListReloadCallback(LiveHomeFragment dVar, int i4) {
        this.requestType = i4;
        this.target = dVar;
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public final void onFailure(Throwable th) {
        LiveHomeFragment dVar = (LiveHomeFragment) this.target;
        dVar.setLoading(false);
        dVar.showError(th != null ? th.getMessage() : null);
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public final void onResponse(Object obj) {
        BaseResponse baseResponse = (BaseResponse) obj;
        LiveHomeFragment dVar = (LiveHomeFragment) this.target;
        dVar.setLoading(false);
        if (baseResponse == null) {
            return;
        }
        LiveListWrapper liveListWrapper = (LiveListWrapper) baseResponse.getData();
        if (liveListWrapper != null && dVar.laneAdapter != null) {
            dVar.laneAdapter.liveList = liveListWrapper;
            dVar.laneAdapter.notifyDataSetChanged();
        }
    }
}
