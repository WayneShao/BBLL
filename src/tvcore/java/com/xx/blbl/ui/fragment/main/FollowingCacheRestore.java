package com.xx.blbl.ui.fragment.main;

import java.util.List;
import kotlin.ResultKt;
import kotlin.Unit;
import kotlin.coroutines.Continuation;
import kotlin.coroutines.jvm.internal.SuspendLambda;
import kotlin.jvm.functions.Function2;
import kotlin.jvm.internal.Intrinsics;
import kotlinx.coroutines.CoroutineScope;

/**
 * Restores the cached following list into the left selector.
 *
 * <p>Direct port of the shipped {@code C0847f}. The payload is whatever the
 * cache returned; only a {@link List} is handed to the selector, and the
 * shipped code swallows a bad payload so a stale cache entry cannot take the
 * tab down.</p>
 *
 * <p>The shipped type was the one-letter {@code f}; it is named after its work
 * here because {@code f} and the uppercase {@code _alt/F} class live in this
 * same JVM package and would overwrite each other's {@code .class} file on a
 * case-insensitive checkout.</p>
 */
public final class FollowingCacheRestore extends SuspendLambda implements Function2<CoroutineScope, Continuation<? super Unit>, Object> {
    final Object $it;
    int label;
    final DynamicTabFragment this$0;

    /* JADX WARN: 'super' call moved to the top of the method (can break code semantics) */
    public FollowingCacheRestore(DynamicTabFragment lVar, Object obj, Continuation eVar) {
        super(2, eVar);
        this.this$0 = lVar;
        this.$it = obj;
    }

    @Override // kotlin.coroutines.jvm.internal.BaseContinuationImpl
    public final Continuation create(Object obj, Continuation<?> eVar) {
        return new FollowingCacheRestore(this.this$0, this.$it, eVar);
    }

    @Override // kotlin.jvm.functions.Function2
    public final Object invoke(CoroutineScope scope, Continuation<? super Unit> continuation) {
        FollowingCacheRestore worker = (FollowingCacheRestore) create(scope, continuation);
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
        lVar.followingCacheApplied = true;
        Object obj2 = this.$it;
        if (obj2 instanceof List) {
            try {
                com.xx.blbl.ui.adapter.dynamic.FollowingUploaderAdapter dVar = lVar.uploaderAdapter;
                if (dVar != null) {
                    Intrinsics.checkNotNull(obj2, "null cannot be cast to non-null type kotlin.collections.List<com.xx.blbl.model.user.following.FollowingProfileModelWrapper>");
                    dVar.submitUploaders((List) obj2);
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        return Unit.INSTANCE;
    }
}
