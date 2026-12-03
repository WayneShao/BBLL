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
public final class UserFollowListFragment extends com.xx.blbl.ui.fragment.BaseListFragment<UserInfoModel> {
    private final Lazy<NetworkManager> network = KoinJavaComponent.inject(NetworkManager.class, null, null);

    /* JADX INFO: renamed from: P0, reason: collision with root package name */
    public String userId = "0";

    /* JADX INFO: renamed from: Q0, reason: collision with root package name */
    public int listType;

    /* JADX INFO: renamed from: R0, reason: collision with root package name */
    public com.xx.blbl.ui.adapter.video.SeriesCardAdapter userAdapter;

    public static final void applyFollowUsers(UserFollowListFragment bVar, int i4, GetFollowUserWrapper getFollowUserWrapper) {
        List<UserInfoModel> list;
        bVar.getClass();
        if (getFollowUserWrapper == null || (list = getFollowUserWrapper.getList()) == null) {
            return;
        }
        if (i4 == 1) {
            com.xx.blbl.ui.adapter.video.SeriesCardAdapter aVar = bVar.userAdapter;
            if (aVar != null) {
                aVar.replaceItems(list);
            }
            bVar.setHasMorePages(list.size() >= 50);
            return;
        }
        if (list.isEmpty()) {
            bVar.setHasMorePages(false);
            return;
        }
        com.xx.blbl.ui.adapter.video.SeriesCardAdapter aVar2 = bVar.userAdapter;
        if (aVar2 != null) {
            aVar2.appendItems(list);
        }
    }

    @Override // com.xx.blbl.ui.j
    public final boolean showTopBar() {
        return true;
    }

    @Override // com.xx.blbl.ui.fragment.b, com.xx.blbl.ui.j
    public final void bindContentView(View view) {
        super.bindContentView(view);
        setTitle(getString(this.listType == 1 ? com.xx.blbl.R.string.my_follower : com.xx.blbl.R.string.my_following));
        setHasMorePages(false);
    }

    @Override // com.xx.blbl.ui.fragment.b
    public final com.xx.blbl.ui.BaseListAdapter createAdapter() {
        com.xx.blbl.ui.adapter.video.SeriesCardAdapter aVar = new com.xx.blbl.ui.adapter.video.SeriesCardAdapter(6);
        this.userAdapter = aVar;
        return aVar;
    }

    @Override // com.xx.blbl.ui.fragment.b
    public final int spanCount() {
        return 8;
    }

    @Override // com.xx.blbl.ui.fragment.b
    public final void loadPage(int page) {
        if (page == 1) {
            setLoading(true);
        }
        NetResultCallback<BaseResponse<GetFollowUserWrapper>> callback = new NetResultCallback<BaseResponse<GetFollowUserWrapper>>() {
            @Override public void onResponse(BaseResponse<GetFollowUserWrapper> response) {
                setLoading(false);
                showContent();
                applyFollowUsers(UserFollowListFragment.this, page, response == null ? null : response.getData());
            }

            @Override public void onFailure(Throwable error) {
                if (page == 1) showError(error == null ? null : error.getMessage());
                setLoading(false);
            }
        };
        if (this.listType == 1) {
            network.getValue().getFollower(this.userId, page, callback);
        } else {
            network.getValue().getFollowing(this.userId, page, callback);
        }
    }

    @Override // com.xx.blbl.ui.j, androidx.fragment.app.Fragment
    public final void onCreate(Bundle bundle) {
        String string;
        super.onCreate(bundle);
        Bundle bundle2 = getArguments();
        if (bundle2 != null && (string = bundle2.getString("userId")) != null) {
            this.userId = string;
        }
        Bundle bundle3 = getArguments();
        if (bundle3 != null) {
            this.listType = bundle3.getInt("type");
        }
    }
}
