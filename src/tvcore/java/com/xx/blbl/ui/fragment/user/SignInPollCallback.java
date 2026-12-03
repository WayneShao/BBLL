package com.xx.blbl.ui.fragment.user;

import androidx.appcompat.widget.AppCompatTextView;
import com.xx.blbl.analytics.AppAnalytics;
import com.xx.blbl.model.user.SignInResultModel;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.NetworkManager;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.ui.MainActivity;
import com.xx.blbl.ui.fragment.user.SignInQrCallback;
import kotlin.jvm.internal.Intrinsics;
import org.greenrobot.eventbus.EventBus;

/**
 * QR sign-in result callback.
 *
 * <p>Direct port of the shipped {@code B1.F}: the two-argument constructor with
 * the sign-in page ({@code user.i}) and the "wait for the user to confirm"
 * flag. The class only implements the {@link NetResultCallback} half; the
 * {@code z3.j}, {@code Handler} and {@code SparseBooleanArray} members of the
 * shipped class belong to unrelated classes that R8 merged into the same
 * constant pool entry and are not part of this callback.</p>
 *
 * <p>Success ({@code code == 0}) posts {@code "signIn"} on the app bus, logs
 * the event and closes the sign-in page. {@code 86038} means "not confirmed
 * yet": the page asks for the QR state again. Any other code re-arms the
 * "check result" button unless the caller is the auto-poll variant.</p>
 *
 */
public final class SignInPollCallback implements NetResultCallback<BaseResponse<SignInResultModel>> {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public boolean manualCheck;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public QrSignInFragment fragment;

    public SignInPollCallback(QrSignInFragment iVar, boolean z7) {
        this.fragment = iVar;
        this.manualCheck = z7;
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public final void onFailure(Throwable th) {
        QrSignInFragment iVar = this.fragment;
        QrSignInFragment.schedulePoll(iVar);
        AppCompatTextView appCompatTextView = iVar.statusTextView;
        if (appCompatTextView == null) {
            Intrinsics.throwUninitializedPropertyAccessException("textResult");
            return;
        }
        appCompatTextView.setText(th != null ? th.getMessage() : null);
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public final void onResponse(BaseResponse<SignInResultModel> baseResponse) {
        SignInResultModel signInResultModel =
                baseResponse != null ? baseResponse.getData() : null;
        int code = signInResultModel != null ? signInResultModel.getCode() : -1;
        boolean z7 = this.manualCheck;
        QrSignInFragment iVar = this.fragment;
        if (code == 0) {
            EventBus.getDefault().post("signIn");
            AppAnalytics.event("signIn", "signIn");
            MainActivity activity = (MainActivity) iVar.getActivity();
            if (activity != null) {
                activity.onBackPressed();
            }
        } else if (code == 86038) {
            ((NetworkManager) ((kotlin.Lazy) iVar.networkManager).getValue())
                    .getQRLoginInfo(new SignInQrCallback(iVar));
        } else if (!z7) {
            QrSignInFragment.schedulePoll(iVar);
        }
        if (z7) {
            AppCompatTextView appCompatTextView = iVar.statusTextView;
            if (appCompatTextView == null) {
                Intrinsics.throwUninitializedPropertyAccessException("textResult");
                return;
            }
            appCompatTextView.setText(signInResultModel != null ? signInResultModel.getMessage() : null);
        }
    }
}
