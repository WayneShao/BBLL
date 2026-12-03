package com.xx.blbl.ui.fragment.main;

import android.content.Context;
import android.view.View;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.network.response.UserDynamicResponse;
import com.xx.blbl.ui.adapter.dynamic.DynamicVideoAdapter;
import com.xx.blbl.ui.view.InAppToast;
import com.xx.blbl.ui.view.WrapContentGirdLayoutManager;
import java.util.List;
import kotlin.coroutines.EmptyCoroutineContext;
import kotlinx.coroutines.BuildersKt;
import kotlinx.coroutines.CoroutineStart;

/**
 * Selector click and network callback for the dynamic tab.
 *
 * <p>Direct port of the shipped {@code C0845d}. Case 0 is the all-dynamic
 * request, case 1 the per-uploader request and case 2 the left selector's
 * click callback. The shipped adapter {@code e5.l.b/a} maps to
 * {@link DynamicVideoAdapter#replace} and {@link DynamicVideoAdapter#append};
 * the obfuscated {@code z.k(scope, block)} is {@code CoroutineScope.launch}
 * with the default start mode.</p>
 *
 * <p>The shipped type was the one-letter {@code d}; it is named after its work
 * here because {@code d} and the uppercase {@code _alt/D} class live in this
 * same JVM package and would overwrite each other's {@code .class} file on a
 * case-insensitive checkout.</p>
 */
public final class DynamicTabCallback implements NetResultCallback, com.xx.blbl.ui.adapter.OnItemClickListener {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final int a;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final l b;

    public DynamicTabCallback(l lVar, int i4) {
        this.a = i4;
        this.b = lVar;
    }

    @Override // a5.c
    public void onClick(View view, int i4) {
        l lVar = this.b;
        lVar.O0 = 1;
        lVar.P0 = 0L;
        l.j0(lVar);
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public void onFailure(Throwable th) {
        switch (this.a) {
            case 0:
                l lVar = this.b;
                lVar.T0 = false;
                BuildersKt.launch(lVar.mainScope, EmptyCoroutineContext.INSTANCE, CoroutineStart.DEFAULT, new AllDynamicFailureHop(lVar, th, null));
                break;
            default:
                l lVar2 = this.b;
                Context context = lVar2.getContext();
                if (context != null) {
                    InAppToast.show(context, String.valueOf(th != null ? th.getMessage() : null), 0);
                }
                lVar2.T0 = false;
                lVar2.setLoading(false);
                break;
        }
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public void onResponse(Object obj) {
        UserDynamicResponse userDynamicResponse;
        List<VideoModel> archives;
        switch (this.a) {
            case 0:
                l lVar = this.b;
                BuildersKt.launch(lVar.mainScope, EmptyCoroutineContext.INSTANCE, CoroutineStart.DEFAULT, new c((BaseResponse) obj, lVar, null));
                break;
            default:
                BaseResponse baseResponse = (BaseResponse) obj;
                l lVar2 = this.b;
                if (baseResponse != null && (userDynamicResponse = (UserDynamicResponse) baseResponse.getData()) != null && (archives = userDynamicResponse.getArchives()) != null) {
                    if (lVar2.O0 == 1) {
                        lVar2.Q0 = true;
                        DynamicVideoAdapter adapter = lVar2.J0;
                        if (adapter != null) {
                            adapter.replace(archives);
                        }
                        WrapContentGirdLayoutManager wrapContentGirdLayoutManager = lVar2.K0;
                        if (wrapContentGirdLayoutManager != null) {
                            wrapContentGirdLayoutManager.scrollToPosition(0);
                        }
                    } else {
                        DynamicVideoAdapter adapter2 = lVar2.J0;
                        if (adapter2 != null) {
                            adapter2.append(archives);
                        }
                    }
                    if (archives.isEmpty()) {
                        lVar2.Q0 = false;
                    }
                }
                lVar2.T0 = false;
                lVar2.setLoading(false);
                break;
        }
    }
}
