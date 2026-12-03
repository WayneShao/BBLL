package com.xx.blbl.ui;

import java.io.Serializable;
import kotlin.ResultKt;
import kotlin.Unit;
import kotlin.coroutines.Continuation;
import kotlin.coroutines.jvm.internal.SuspendLambda;
import kotlin.jvm.functions.Function2;
import kotlinx.coroutines.CoroutineScope;

/**
 * Off-main-thread disk cache writer.
 *
 * <p>Direct port of the shipped {@code com.xx.blbl.ui.f}: a suspend lambda that
 * stores one serializable value under one key in the session's disk cache
 * ({@code j.V().m}). The only caller is the first-page following response hop,
 * which passes {@code "dynamicUserCacheList"}.</p>
 *
 * <p>R8 renamed {@code kotlin.coroutines.Continuation} to {@code kotlin.coroutines.e},
 * {@code Function2} to {@code Y5.c}, {@code Unit} to {@code O5.j} and
 * {@code ResultKt.throwOnFailure} to {@code kotlin.a.b}.</p>
 */
public final class DiskCacheWriteContinuation extends SuspendLambda implements Function2<CoroutineScope, Continuation<? super Unit>, Object> {
    final String $key;
    final Serializable $obj;
    int label;
    final BaseFragment this$0;

    /* JADX WARN: 'super' call moved to the top of the method (can break code semantics) */
    public DiskCacheWriteContinuation(BaseFragment jVar, String str, Serializable serializable, Continuation eVar) {
        super(2, eVar);
        this.this$0 = jVar;
        this.$key = str;
        this.$obj = serializable;
    }

    @Override // kotlin.coroutines.jvm.internal.BaseContinuationImpl
    public final Continuation create(Object obj, Continuation<?> eVar) {
        return new DiskCacheWriteContinuation(this.this$0, this.$key, this.$obj, eVar);
    }

    @Override // kotlin.jvm.functions.Function2
    public final Object invoke(CoroutineScope scope, Continuation<? super Unit> continuation) {
        DiskCacheWriteContinuation worker = (DiskCacheWriteContinuation) create(scope, continuation);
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
        this.this$0.getSession().diskCache.put(this.$key, this.$obj);
        return Unit.INSTANCE;
    }
}
