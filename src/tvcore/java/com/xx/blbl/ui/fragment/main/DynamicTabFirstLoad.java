package com.xx.blbl.ui.fragment.main;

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
 * First load of the dynamic tab: restore the cached selector list, then fetch
 * the live following list.
 *
 * <p>Direct port of the shipped {@code C0851j}. The cache read happens on the
 * IO scope; a hit is handed back to the selector through
 * {@link FollowingCacheRestore} on the main scope. The following request
 * itself is always issued.</p>
 *
 * <p>The shipped type was the one-letter {@code j}; it is named after its work
 * here because {@code j} and the uppercase {@code _alt/J} class live in this
 * same JVM package and would overwrite each other's {@code .class} file on a
 * case-insensitive checkout.</p>
 */
public final class DynamicTabFirstLoad extends SuspendLambda implements Function2<CoroutineScope, Continuation<? super Unit>, Object> {
    int label;
    final DynamicTabFragment this$0;

    /* JADX WARN: 'super' call moved to the top of the method (can break code semantics) */
    public DynamicTabFirstLoad(DynamicTabFragment lVar, Continuation eVar) {
        super(2, eVar);
        this.this$0 = lVar;
    }

    @Override // kotlin.coroutines.jvm.internal.BaseContinuationImpl
    public final Continuation create(Object obj, Continuation<?> eVar) {
        return new DynamicTabFirstLoad(this.this$0, eVar);
    }

    @Override // kotlin.jvm.functions.Function2
    public final Object invoke(CoroutineScope scope, Continuation<? super Unit> continuation) {
        DynamicTabFirstLoad worker = (DynamicTabFirstLoad) create(scope, continuation);
        Unit unit = Unit.INSTANCE;
        worker.invokeSuspend(unit);
        return unit;
    }

    @Override // kotlin.coroutines.jvm.internal.BaseContinuationImpl
    public final Object invokeSuspend(Object obj) {
        Object objA;
        if (this.label != 0) {
            throw new IllegalStateException("call to 'resume' before 'invoke' with coroutine");
        }
        ResultKt.throwOnFailure(obj);
        DynamicTabFragment lVar = this.this$0;
        if (!lVar.followingCacheApplied && (objA = lVar.session.diskCache.getObject("dynamicUserCacheList")) != null) {
            DynamicTabFragment lVar2 = this.this$0;
            BuildersKt.launch(lVar2.mainScope, EmptyCoroutineContext.INSTANCE, CoroutineStart.DEFAULT, new FollowingCacheRestore(lVar2, objA, null));
        }
        this.this$0.networkManager.getValue().getFollowing(new FollowingPageCallback(this.this$0, 0));
        return Unit.INSTANCE;
    }
}
