package com.xx.blbl.ui.fragment.user;

import android.os.Bundle;
import android.view.View;
import com.xx.blbl.model.user.UserInfoModel;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.NetworkManager;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.network.response.GetFollowUserWrapper;
import java.util.List;
import kotlin.Lazy;
import org.koin.java.KoinJavaComponent;

/* JADX INFO: loaded from: classes.dex */
public final class b extends com.xx.blbl.ui.fragment.b<UserInfoModel> {
    private final Lazy<NetworkManager> network = KoinJavaComponent.inject(NetworkManager.class, null, null);

    /* JADX INFO: renamed from: P0, reason: collision with root package name */
    public String P0 = "0";

    /* JADX INFO: renamed from: Q0, reason: collision with root package name */
    public int Q0;

    /* JADX INFO: renamed from: R0, reason: collision with root package name */
    public com.xx.blbl.ui.adapter.video.SeriesCardAdapter R0;

    public static final void q0(b bVar, int i4, GetFollowUserWrapper getFollowUserWrapper) {
        List<UserInfoModel> list;
        bVar.getClass();
        if (getFollowUserWrapper == null || (list = getFollowUserWrapper.getList()) == null) {
            return;
        }
        if (i4 == 1) {
            com.xx.blbl.ui.adapter.video.SeriesCardAdapter aVar = bVar.R0;
            if (aVar != null) {
                aVar.replaceItems(list);
            }
            bVar.p0(list.size() >= 50);
            return;
        }
        if (list.isEmpty()) {
            bVar.p0(false);
            return;
        }
        com.xx.blbl.ui.adapter.video.SeriesCardAdapter aVar2 = bVar.R0;
        if (aVar2 != null) {
            aVar2.appendItems(list);
        }
    }

    @Override // com.xx.blbl.ui.j
    public final boolean g0() {
        return true;
    }

    @Override // com.xx.blbl.ui.fragment.b, com.xx.blbl.ui.j
    public final void i0(View view) {
        super.i0(view);
        a0(getString(this.Q0 == 1 ? com.xx.blbl.R.string.my_follower : com.xx.blbl.R.string.my_following));
        p0(false);
    }

    @Override // com.xx.blbl.ui.fragment.b
    public final com.xx.blbl.ui.BaseListAdapter j0() {
        com.xx.blbl.ui.adapter.video.SeriesCardAdapter aVar = new com.xx.blbl.ui.adapter.video.SeriesCardAdapter(6);
        this.R0 = aVar;
        return aVar;
    }

    @Override // com.xx.blbl.ui.fragment.b
    public final int k0() {
        return 8;
    }

    @Override // com.xx.blbl.ui.fragment.b
    public final void n0(int page) {
        if (page == 1) {
            e0(true);
        }
        NetResultCallback<BaseResponse<GetFollowUserWrapper>> callback = new NetResultCallback<BaseResponse<GetFollowUserWrapper>>() {
            @Override public void onResponse(BaseResponse<GetFollowUserWrapper> response) {
                e0(false);
                W();
                q0(b.this, page, response == null ? null : response.getData());
            }

            @Override public void onFailure(Throwable error) {
                if (page == 1) d0(error == null ? null : error.getMessage());
                e0(false);
            }
        };
        if (this.Q0 == 1) {
            network.getValue().getFollower(this.P0, page, callback);
        } else {
            network.getValue().getFollowing(this.P0, page, callback);
        }
    }

    @Override // com.xx.blbl.ui.j, androidx.fragment.app.Fragment
    public final void onCreate(Bundle bundle) {
        String string;
        super.onCreate(bundle);
        Bundle bundle2 = getArguments();
        if (bundle2 != null && (string = bundle2.getString("userId")) != null) {
            this.P0 = string;
        }
        Bundle bundle3 = getArguments();
        if (bundle3 != null) {
            this.Q0 = bundle3.getInt("type");
        }
    }
}
