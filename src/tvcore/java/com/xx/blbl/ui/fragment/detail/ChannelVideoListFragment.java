package com.xx.blbl.ui.fragment.detail;

import android.os.Bundle;
import android.view.View;
import com.xx.blbl.model.video.channel.ChannelVideoModel;
import com.xx.blbl.network.NetworkManager;
import kotlin.Lazy;
import org.koin.java.KoinJavaComponent;

/* JADX INFO: loaded from: classes.dex */
public final class ChannelVideoListFragment extends com.xx.blbl.ui.fragment.BaseListFragment<ChannelVideoModel> {
    public com.xx.blbl.ui.adapter.video.SeriesCardAdapter videoAdapter;

    /* JADX INFO: renamed from: S0, reason: collision with root package name */
    public long tagId;

    /* JADX INFO: renamed from: P0, reason: collision with root package name */
    public final Lazy<NetworkManager> networkManager = KoinJavaComponent.inject(NetworkManager.class, null, null);

    /* JADX INFO: renamed from: Q0, reason: collision with root package name */
    public final int pageSize = 30;

    /* JADX INFO: renamed from: R0, reason: collision with root package name */
    public String offset = "";
    public String channelTitle = "";

    @Override // com.xx.blbl.ui.fragment.b, androidx.fragment.app.Fragment
    public final void onHiddenChanged(boolean z7) {
        super.onHiddenChanged(z7);
        if (z7) {
            return;
        }
        com.xx.blbl.ui.adapter.video.SeriesCardAdapter aVar = this.videoAdapter;
        if (aVar != null) {
            aVar.restoreLastFocus();
        }
    }

    /**
     * The shipped fragment overrode {@code androidx.fragment.app.Fragment.I(View)};
     * that hook is the obfuscated {@code onViewCreated(View, Bundle)}. The list
     * itself is bound by {@code fragment.b.i0(View)}, so only the title bar is
     * refreshed here.
     */
    @Override // androidx.fragment.app.Fragment
    public final void onViewCreated(View view, Bundle bundle) {
        setTitle(this.channelTitle);
    }

    @Override // com.xx.blbl.ui.j
    public final boolean showTopBar() {
        return true;
    }

    @Override // com.xx.blbl.ui.fragment.b
    public final com.xx.blbl.ui.BaseListAdapter createAdapter() {
        com.xx.blbl.ui.adapter.video.SeriesCardAdapter aVar = new com.xx.blbl.ui.adapter.video.SeriesCardAdapter(1);
        this.videoAdapter = aVar;
        return aVar;
    }

    @Override // com.xx.blbl.ui.fragment.b
    public final void loadPage(int i4) {
        if (i4 == 1) {
            this.offset = "";
        }
        this.isLoadingMore = true;
        setLoading(true);
        ChannelVideoLoader.load(this, i4);
    }

    @Override // com.xx.blbl.ui.j, androidx.fragment.app.Fragment
    public final void onCreate(Bundle bundle) {
        String string;
        super.onCreate(bundle);
        Bundle bundle2 = getArguments();
        if (bundle2 != null && (string = bundle2.getString("title")) != null) {
            this.channelTitle = string;
        }
        Bundle bundle3 = getArguments();
        if (bundle3 != null) {
            this.tagId = bundle3.getLong("tagId");
        }
    }
}
