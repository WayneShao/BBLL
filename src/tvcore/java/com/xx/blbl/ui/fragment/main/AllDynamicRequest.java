package com.xx.blbl.ui.fragment.main;

import com.xx.blbl.network.NetworkManager;
import kotlin.ResultKt;
import kotlin.Unit;
import kotlin.coroutines.Continuation;
import kotlin.coroutines.jvm.internal.SuspendLambda;
import kotlin.jvm.functions.Function2;
import kotlinx.coroutines.CoroutineScope;

/**
 * Fires the all-dynamic request for the current page and offset.
 *
 * <p>Direct port of the shipped {@code C0846e}. The shipped code read the
 * network manager from the fragment's lazy holder {@code M0}; that holder is
 * the same Koin injection the canonical tree exposes, so {@code M0.getValue()}
 * keeps its meaning. A zero offset is sent as {@code null}.</p>
 *
 * <p>The shipped type was the one-letter {@code e}; it is named after its work
 * here because {@code e} and the uppercase {@code _alt/E} class live in this
 * same JVM package and would overwrite each other's {@code .class} file on a
 * case-insensitive checkout.</p>
 */
public final class AllDynamicRequest extends SuspendLambda implements Function2<CoroutineScope, Continuation<? super Unit>, Object> {
    int label;
    final DynamicTabFragment this$0;
    final int requestGen;
    final int requestedPage;

    /* JADX WARN: 'super' call moved to the top of the method (can break code semantics) */
    public AllDynamicRequest(DynamicTabFragment lVar, Continuation eVar) {
        this(lVar, lVar == null ? 0 : lVar.dynamicRequestGen,
                lVar == null ? 1 : lVar.videoPage, eVar);
    }

    public AllDynamicRequest(DynamicTabFragment lVar, int requestGen, int requestedPage,
            Continuation eVar) {
        super(2, eVar);
        this.this$0 = lVar;
        this.requestGen = requestGen;
        this.requestedPage = requestedPage;
    }

    @Override // kotlin.coroutines.jvm.internal.BaseContinuationImpl
    public final Continuation create(Object obj, Continuation<?> eVar) {
        return new AllDynamicRequest(this.this$0, this.requestGen, this.requestedPage, eVar);
    }

    @Override // kotlin.jvm.functions.Function2
    public final Object invoke(CoroutineScope scope, Continuation<? super Unit> continuation) {
        AllDynamicRequest worker = (AllDynamicRequest) create(scope, continuation);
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
        NetworkManager networkManager = this.this$0.networkManager.getValue();
        DynamicTabFragment lVar = this.this$0;
        long j7 = lVar.dynamicOffset;
        networkManager.getAllDynamic(this.requestedPage, j7 == 0 ? null : new Long(j7),
                new DynamicTabCallback(this.this$0, 0, this.requestGen, this.requestedPage));
        return Unit.INSTANCE;
    }
}
