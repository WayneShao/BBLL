package com.xx.blbl.ui.fragment.main;

import com.xx.blbl.model.user.following.BaseUserModel;
import com.xx.blbl.model.user.following.FollowingProfileModel;
import com.xx.blbl.model.user.following.FollowingProfileModelWrapper;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.network.response.FollowingResponse;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import kotlin.ResultKt;
import kotlin.Unit;
import kotlin.coroutines.Continuation;
import kotlin.coroutines.EmptyCoroutineContext;
import kotlin.coroutines.jvm.internal.SuspendLambda;
import kotlin.jvm.functions.Function2;
import kotlinx.coroutines.BuildersKt;
import kotlinx.coroutines.CoroutineScope;
import kotlinx.coroutines.CoroutineStart;

/**
 * Response hop for the first following request.
 *
 * <p>Direct port of the shipped {@code C0849h}. When the selector list arrives
 * it is handed to the left adapter, the uploader ids are collected into
 * {@code V0}, the grid is reset to the first page and the cached copy is
 * rewritten. On a miss the tab pages the following list directly.</p>
 *
 * <p>The shipped type was the one-letter {@code h}; it is named after its work
 * here because {@code h} and the uppercase {@code _alt/H} class live in this
 * same JVM package and would overwrite each other's {@code .class} file on a
 * case-insensitive checkout.</p>
 */
public final class FollowingFirstPageHop extends SuspendLambda implements Function2<CoroutineScope, Continuation<? super Unit>, Object> {
    final BaseResponse<FollowingResponse> $response;
    int label;
    final DynamicTabFragment this$0;

    /* JADX WARN: 'super' call moved to the top of the method (can break code semantics) */
    public FollowingFirstPageHop(BaseResponse baseResponse, DynamicTabFragment lVar, Continuation eVar) {
        super(2, eVar);
        this.$response = baseResponse;
        this.this$0 = lVar;
    }

    @Override // kotlin.coroutines.jvm.internal.BaseContinuationImpl
    public final Continuation create(Object obj, Continuation<?> eVar) {
        return new FollowingFirstPageHop(this.$response, this.this$0, eVar);
    }

    @Override // kotlin.jvm.functions.Function2
    public final Object invoke(CoroutineScope scope, Continuation<? super Unit> continuation) {
        FollowingFirstPageHop worker = (FollowingFirstPageHop) create(scope, continuation);
        Unit unit = Unit.INSTANCE;
        worker.invokeSuspend(unit);
        return unit;
    }

    @Override // kotlin.coroutines.jvm.internal.BaseContinuationImpl
    public final Object invokeSuspend(Object obj) {
        FollowingResponse data;
        List<FollowingProfileModelWrapper> items;
        BaseUserModel info;
        String uid;
        if (this.label != 0) {
            throw new IllegalStateException("call to 'resume' before 'invoke' with coroutine");
        }
        ResultKt.throwOnFailure(obj);
        BaseResponse<FollowingResponse> baseResponse = this.$response;
        boolean restored = false;
        if (baseResponse != null && (data = baseResponse.getData()) != null && (items = data.getItems()) != null) {
            DynamicTabFragment lVar = this.this$0;
            com.xx.blbl.ui.adapter.dynamic.FollowingUploaderAdapter dVar = lVar.uploaderAdapter;
            if (dVar != null) {
                dVar.submitUploaders(items);
            }
            ArrayList arrayList = lVar.loadedUploaderMids;
            arrayList.clear();
            Iterator<FollowingProfileModelWrapper> it = items.iterator();
            while (it.hasNext()) {
                FollowingProfileModel user_profile = it.next().getUser_profile();
                if (user_profile != null && (info = user_profile.getInfo()) != null && (uid = info.getUid()) != null) {
                    arrayList.add(uid);
                }
            }
            lVar.uploaderPage = 0;
            lVar.videoPage = 1;
            lVar.dynamicOffset = 0L;
            DynamicTabFragment.loadDynamicVideos(lVar);
            BuildersKt.launch(lVar.getIoScope(), EmptyCoroutineContext.INSTANCE, CoroutineStart.DEFAULT, new com.xx.blbl.ui.DiskCacheWriteContinuation(lVar, "dynamicUserCacheList", (Serializable) items, null));
            lVar.hasMoreUploaders = true;
            restored = true;
        }
        if (!restored) {
            DynamicTabFragment lVar2 = this.this$0;
            lVar2.uploaderPage = 1;
            lVar2.hasMoreUploaders = true;
            lVar2.isLoadingUploaders = true;
            lVar2.networkManager.getValue().getFollowing(String.valueOf(lVar2.session.userMid), lVar2.uploaderPage, new FollowingPageCallback(lVar2, 1));
        }
        this.this$0.setLoading(false);
        return Unit.INSTANCE;
    }
}
