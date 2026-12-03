package com.xx.blbl.ui.fragment.main;

import com.xx.blbl.model.user.UserInfoModel;
import com.xx.blbl.model.user.following.BaseUserModel;
import com.xx.blbl.model.user.following.FollowingProfileModel;
import com.xx.blbl.model.user.following.FollowingProfileModelWrapper;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.network.response.GetFollowUserWrapper;
import java.util.ArrayList;
import java.util.List;
import kotlin.coroutines.EmptyCoroutineContext;
import kotlinx.coroutines.BuildersKt;
import kotlinx.coroutines.CoroutineStart;

/**
 * Following-list callback: case 0 is the first page, case 1 the next page.
 *
 * <p>Direct port of the shipped {@code C0850i}. Page 1 always goes through the
 * selector response hop; later pages append the new uploaders to the left
 * adapter in place. New uploaders are de-duplicated against {@code V0}.</p>
 *
 * <p>The shipped type was the one-letter {@code i}; it is named after its work
 * here because {@code i} and the uppercase {@code _alt/I} class live in this
 * same JVM package and would overwrite each other's {@code .class} file on a
 * case-insensitive checkout.</p>
 */
public final class FollowingPageCallback implements NetResultCallback {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final int a;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final l b;

    public FollowingPageCallback(l lVar, int i4) {
        this.a = i4;
        this.b = lVar;
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public final void onFailure(Throwable th) {
        switch (this.a) {
            case 0:
                l lVar = this.b;
                BuildersKt.launch(lVar.mainScope, EmptyCoroutineContext.INSTANCE, CoroutineStart.DEFAULT, new FollowingFailureHop(lVar, th, null));
                break;
            default:
                l lVar2 = this.b;
                lVar2.Y0 = false;
                lVar2.a1--;
                break;
        }
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public final void onResponse(Object obj) {
        com.xx.blbl.ui.adapter.dynamic.FollowingUploaderAdapter dVar;
        GetFollowUserWrapper getFollowUserWrapper;
        List<UserInfoModel> list;
        switch (this.a) {
            case 0:
                l lVar = this.b;
                lVar.T0 = true;
                BuildersKt.launch(lVar.mainScope, EmptyCoroutineContext.INSTANCE, CoroutineStart.DEFAULT, new FollowingFirstPageHop((BaseResponse) obj, lVar, null));
                break;
            default:
                BaseResponse baseResponse = (BaseResponse) obj;
                l lVar2 = this.b;
                lVar2.Y0 = false;
                ArrayList arrayList = new ArrayList();
                if (baseResponse != null && (getFollowUserWrapper = (GetFollowUserWrapper) baseResponse.getData()) != null && (list = getFollowUserWrapper.getList()) != null) {
                    if (list.isEmpty()) {
                        lVar2.Z0 = false;
                    } else {
                        for (UserInfoModel userInfoModel : list) {
                            if (!lVar2.V0.contains(userInfoModel.getMid())) {
                                FollowingProfileModelWrapper followingProfileModelWrapper = new FollowingProfileModelWrapper();
                                FollowingProfileModel followingProfileModel = new FollowingProfileModel();
                                BaseUserModel baseUserModel = new BaseUserModel();
                                baseUserModel.setUid(userInfoModel.getMid());
                                baseUserModel.setUname(userInfoModel.getUname());
                                baseUserModel.setFace(userInfoModel.getFace());
                                followingProfileModel.setInfo(baseUserModel);
                                followingProfileModelWrapper.setUser_profile(followingProfileModel);
                                arrayList.add(followingProfileModelWrapper);
                            }
                        }
                    }
                }
                if (!arrayList.isEmpty() && (dVar = lVar2.I0) != null) {
                    ArrayList arrayList2 = dVar.items;
                    int size = arrayList2.size();
                    arrayList2.addAll(arrayList);
                    if (arrayList.size() == 1) {
                        dVar.notifyItemInserted(size);
                    } else {
                        dVar.notifyItemRangeInserted(size, arrayList2.size());
                    }
                }
                if (lVar2.a1 == 1) {
                    l.j0(lVar2);
                }
                break;
        }
    }
}
