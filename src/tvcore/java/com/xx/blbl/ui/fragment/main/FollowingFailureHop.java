package com.xx.blbl.ui.fragment.main;

import android.content.Context;
import com.xx.blbl.ui.MainActivity;
import com.xx.blbl.ui.view.InAppToast;
import kotlin.ResultKt;
import kotlin.Unit;
import kotlin.coroutines.Continuation;
import kotlin.coroutines.jvm.internal.SuspendLambda;
import kotlin.jvm.functions.Function2;
import kotlin.jvm.internal.Intrinsics;
import kotlinx.coroutines.CoroutineScope;

/**
 * Failure hop for the following list: toasts the message while the host
 * activity is alive and falls back to the network error panel.
 *
 * <p>Direct port of the shipped {@code C0848g}. R8 renamed
 * {@code Fragment.getContext()} to {@code j()}; {@code p076m3.b.r(...)} is
 * {@link InAppToast#show}.</p>
 *
 * <p>The shipped type was the one-letter {@code g}; it is named after its work
 * here because {@code g} and the uppercase {@code _alt/G} class live in this
 * same JVM package and would overwrite each other's {@code .class} file on a
 * case-insensitive checkout.</p>
 */
public final class FollowingFailureHop extends SuspendLambda implements Function2<CoroutineScope, Continuation<? super Unit>, Object> {
    final Throwable $throwable;
    int label;
    final DynamicTabFragment this$0;

    /* JADX WARN: 'super' call moved to the top of the method (can break code semantics) */
    public FollowingFailureHop(DynamicTabFragment lVar, Throwable th, Continuation eVar) {
        super(2, eVar);
        this.this$0 = lVar;
        this.$throwable = th;
    }

    @Override // kotlin.coroutines.jvm.internal.BaseContinuationImpl
    public final Continuation create(Object obj, Continuation<?> eVar) {
        return new FollowingFailureHop(this.this$0, this.$throwable, eVar);
    }

    @Override // kotlin.jvm.functions.Function2
    public final Object invoke(CoroutineScope scope, Continuation<? super Unit> continuation) {
        FollowingFailureHop worker = (FollowingFailureHop) create(scope, continuation);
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
        if (context instanceof MainActivity) {
            Intrinsics.checkNotNull(context, "null cannot be cast to non-null type com.xx.blbl.ui.MainActivity");
            if (!((MainActivity) context).isFinishing()) {
                Context context2 = this.this$0.getContext();
                Throwable th = this.$throwable;
                InAppToast.show(context2, String.valueOf(th != null ? th.getMessage() : null), 0);
            }
        }
        this.this$0.setLoading(false);
        this.this$0.showNetworkError();
        return Unit.INSTANCE;
    }
}
