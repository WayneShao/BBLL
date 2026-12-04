package com.xx.blbl.ui.fragment.main;

import android.content.Context;
import com.xx.blbl.ui.view.InAppToast;
import kotlin.ResultKt;
import kotlin.Unit;
import kotlin.coroutines.Continuation;
import kotlin.coroutines.jvm.internal.SuspendLambda;
import kotlin.jvm.functions.Function2;
import kotlinx.coroutines.CoroutineScope;

/**
 * Failure hop for the all-dynamic request: shows the throwable message and
 * clears the loading state on the main scope.
 *
 * <p>Direct port of the shipped {@code C0843b}. R8 renamed
 * {@code Fragment.getContext()} to {@code j()} and the kotlin
 * {@code ResultKt.throwOnFailure} helper to {@code kotlin.a.b}.</p>
 *
 * <p>The shipped type was the one-letter {@code b}; it is named after its work
 * here because {@code b} and the uppercase {@code _alt/B} class live in this
 * same JVM package and would overwrite each other's {@code .class} file on a
 * case-insensitive checkout.</p>
 */
public final class AllDynamicFailureHop extends SuspendLambda implements Function2<CoroutineScope, Continuation<? super Unit>, Object> {
    final Throwable $throwable;
    int label;
    final DynamicTabFragment this$0;
    final int requestGen;
    final int requestedPage;

    /* JADX WARN: 'super' call moved to the top of the method (can break code semantics) */
    public AllDynamicFailureHop(DynamicTabFragment lVar, Throwable th, Continuation eVar) {
        this(lVar, th, lVar == null ? 0 : lVar.dynamicRequestGen,
                lVar == null ? 1 : lVar.videoPage, eVar);
    }

    public AllDynamicFailureHop(DynamicTabFragment lVar, Throwable th, int requestGen,
            int requestedPage, Continuation eVar) {
        super(2, eVar);
        this.this$0 = lVar;
        this.$throwable = th;
        this.requestGen = requestGen;
        this.requestedPage = requestedPage;
    }

    @Override // kotlin.coroutines.jvm.internal.BaseContinuationImpl
    public final Continuation create(Object obj, Continuation<?> eVar) {
        return new AllDynamicFailureHop(this.this$0, this.$throwable, this.requestGen,
                this.requestedPage, eVar);
    }

    @Override // kotlin.jvm.functions.Function2
    public final Object invoke(CoroutineScope scope, Continuation<? super Unit> continuation) {
        AllDynamicFailureHop worker = (AllDynamicFailureHop) create(scope, continuation);
        Unit unit = Unit.INSTANCE;
        worker.invokeSuspend(unit);
        return unit;
    }

    @Override // kotlin.coroutines.jvm.internal.BaseContinuationImpl
    public final Object invokeSuspend(Object obj) {
        if (this.label != 0) {
            throw new IllegalStateException("call to 'resume' before 'invoke' with coroutine");
        }
        ResultKt.throwOnFailure(obj);
        DynamicTabFragment lVar = this.this$0;
        if (!lVar.isDynamicRequestActive(this.requestGen)) {
            return Unit.INSTANCE;
        }
        Context context = lVar.getContext();
        if (context != null) {
            Throwable th = this.$throwable;
            InAppToast.show(context, String.valueOf(th != null ? th.getMessage() : null), 0);
        }
        lVar.isLoadingVideos = false;
        if (lVar.videoPage == this.requestedPage) {
            lVar.videoPage = Math.max(1, this.requestedPage - 1);
        }
        lVar.setLoading(false);
        return Unit.INSTANCE;
    }
}
