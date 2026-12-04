package com.xx.blbl.ui.fragment.main;

import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.network.response.AllDynamicResponse;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.ui.adapter.dynamic.DynamicVideoAdapter;
import com.xx.blbl.ui.view.WrapContentGirdLayoutManager;
import java.util.List;
import kotlin.ResultKt;
import kotlin.Unit;
import kotlin.coroutines.Continuation;
import kotlin.coroutines.jvm.internal.SuspendLambda;
import kotlin.jvm.functions.Function2;
import kotlinx.coroutines.CoroutineScope;

/**
 * Response hop for the all-dynamic request.
 *
 * <p>Direct port of the shipped {@code C0846c}. A first page replaces the grid
 * and scrolls back to the top; later pages append. The shipped adapter
 * {@code e5.l.b/a} maps to {@link DynamicVideoAdapter#replace} and
 * {@link DynamicVideoAdapter#append}.</p>
 */
public final class AllDynamicResponseHop extends SuspendLambda implements Function2<CoroutineScope, Continuation<? super Unit>, Object> {
    final BaseResponse<AllDynamicResponse> $response;
    int label;
    final DynamicTabFragment this$0;
    final int requestGen;
    final int requestedPage;

    /* JADX WARN: 'super' call moved to the top of the method (can break code semantics) */
    public AllDynamicResponseHop(BaseResponse baseResponse, DynamicTabFragment lVar, Continuation eVar) {
        this(baseResponse, lVar, lVar == null ? 0 : lVar.dynamicRequestGen,
                lVar == null ? 1 : lVar.videoPage, eVar);
    }

    public AllDynamicResponseHop(BaseResponse baseResponse, DynamicTabFragment lVar,
            int requestGen, int requestedPage, Continuation eVar) {
        super(2, eVar);
        this.$response = baseResponse;
        this.this$0 = lVar;
        this.requestGen = requestGen;
        this.requestedPage = requestedPage;
    }

    @Override // kotlin.coroutines.jvm.internal.BaseContinuationImpl
    public final Continuation create(Object obj, Continuation<?> eVar) {
        return new AllDynamicResponseHop(this.$response, this.this$0, this.requestGen,
                this.requestedPage, eVar);
    }

    @Override // kotlin.jvm.functions.Function2
    public final Object invoke(CoroutineScope scope, Continuation<? super Unit> continuation) {
        AllDynamicResponseHop worker = (AllDynamicResponseHop) create(scope, continuation);
        Unit unit = Unit.INSTANCE;
        worker.invokeSuspend(unit);
        return unit;
    }

    @Override // kotlin.coroutines.jvm.internal.BaseContinuationImpl
    public final Object invokeSuspend(Object obj) {
        AllDynamicResponse data;
        AllDynamicResponse data2;
        List<VideoModel> items;
        if (this.label != 0) {
            throw new IllegalStateException("call to 'resume' before 'invoke' with coroutine");
        }
        ResultKt.throwOnFailure(obj);
        DynamicTabFragment lVar = this.this$0;
        if (!lVar.isDynamicRequestActive(this.requestGen)) {
            return Unit.INSTANCE;
        }
        BaseResponse<AllDynamicResponse> baseResponse = this.$response;
        if (baseResponse != null && (data2 = baseResponse.getData()) != null && (items = data2.getItems()) != null) {
            if (this.requestedPage == 1) {
                DynamicVideoAdapter adapter = lVar.videoAdapter;
                if (adapter != null) {
                    adapter.replace(items);
                }
                WrapContentGirdLayoutManager wrapContentGirdLayoutManager = lVar.videoLayoutManager;
                if (wrapContentGirdLayoutManager != null) {
                    wrapContentGirdLayoutManager.scrollToPosition(0);
                }
                lVar.hasMoreVideos = true;
            } else {
                DynamicVideoAdapter adapter2 = lVar.videoAdapter;
                if (adapter2 != null) {
                    adapter2.append(items);
                }
            }
        }
        BaseResponse<AllDynamicResponse> baseResponse2 = this.$response;
        if (baseResponse2 != null && (data = baseResponse2.getData()) != null) {
            lVar.dynamicOffset = data.getOffset();
            // Commit the page only after a successful response.
            lVar.videoPage = this.requestedPage;
        }
        lVar.setLoading(false);
        lVar.isLoadingVideos = false;
        return Unit.INSTANCE;
    }
}
