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

    /* JADX WARN: 'super' call moved to the top of the method (can break code semantics) */
    public AllDynamicFailureHop(DynamicTabFragment lVar, Throwable th, Continuation eVar) {
        super(2, eVar);
        this.this$0 = lVar;
        this.$throwable = th;
    }

    @Override // kotlin.coroutines.jvm.internal.BaseContinuationImpl
    public final Continuation create(Object obj, Continuation<?> eVar) {
        return new AllDynamicFailureHop(this.this$0, this.$throwable, eVar);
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
        Context context = this.this$0.getContext();
        if (context != null) {
            Throwable th = this.$throwable;
            InAppToast.show(context, String.valueOf(th != null ? th.getMessage() : null), 0);
        }
        this.this$0.setLoading(false);
        return Unit.INSTANCE;
    }
}
