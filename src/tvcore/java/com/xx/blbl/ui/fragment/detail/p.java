package com.xx.blbl.ui.fragment.detail;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.network.NetworkManager;
import com.xx.blbl.playback.VideoId;
import com.xx.blbl.ui.MainActivity;
import com.xx.blbl.ui.adapter.detail.video.VideoDetailAdapter;
import com.xx.blbl.ui.adapter.video.ItemFocus;
import java.io.Serializable;
import java.util.List;
import kotlin.Lazy;
import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;
import org.koin.java.KoinJavaComponent;

/* JADX INFO: loaded from: classes.dex */
public final class p extends com.xx.blbl.ui.BaseFragment {

    /* JADX INFO: renamed from: H0, reason: collision with root package name */
    public VideoDetailAdapter H0;

    /* JADX INFO: renamed from: I0, reason: collision with root package name */
    public RecyclerView I0;

    /* JADX INFO: renamed from: K0, reason: collision with root package name */
    public long K0;

    /* JADX INFO: renamed from: L0, reason: collision with root package name */
    public long L0;

    /* JADX INFO: renamed from: N0, reason: collision with root package name */
    public VideoModel N0;
    public List O0;

    /* JADX INFO: renamed from: G0, reason: collision with root package name */
    public final Lazy<NetworkManager> G0 = KoinJavaComponent.inject(NetworkManager.class, null, null);
    public String J0 = "";
    public String M0 = "";

    @Override // androidx.fragment.app.Fragment
    public final void onStart() {
        super.onStart();
        EventBus.getDefault().register(this);
    }

    @Override // androidx.fragment.app.Fragment
    public final void onStop() {
        super.onStop();
        EventBus.getDefault().unregister(this);
    }

    @Override // com.xx.blbl.ui.j
    public final int contentLayoutRes() {
        return R.layout.fragment_series_detail;
    }

    @Override // com.xx.blbl.ui.j
    public final void bindContentView(View view) {
        AppCompatImageView back = (AppCompatImageView) view.findViewById(R.id.button_back_1);
        if (back != null) {
            back.setOnClickListener(v -> {
                MainActivity activity = this.hostActivity;
                if (activity != null) {
                    activity.onBackPressed();
                }
            });
        }
        RecyclerView recyclerView = (RecyclerView) view.findViewById(R.id.recyclerView);
        this.I0 = recyclerView;
        if (recyclerView != null) {
            recyclerView.setLayoutManager(new LinearLayoutManager(view.getContext()));
        }
        VideoDetailAdapter adapter = new VideoDetailAdapter();
        this.H0 = adapter;
        RecyclerView recyclerView2 = this.I0;
        if (recyclerView2 != null) {
            recyclerView2.setAdapter(adapter);
        }
        adapter.setVideo(this.N0);
        adapter.setPlaylist(this.O0);
        adapter.setItemFocus(new ItemFocus() {
            @Override // com.xx.blbl.ui.adapter.video.ItemFocus
            public void onFocus(View focused, int position) {
                Object tag = focused.getTag();
                if (!"playVideo".equals(tag) && !"like".equals(tag) && !"coin".equals(tag)
                        && !"favorite".equals(tag) && !"uploader".equals(tag)) {
                    return;
                }
                RecyclerView list = p.this.I0;
                if (list != null) {
                    list.smoothScrollToPosition(0);
                }
            }
        });
        setLoading(true);
        o.a(this);
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public final void onMessageEvent(String str) {
        if (str == null || !str.startsWith("playUgc")) {
            return;
        }
        try {
            // Shipped {@code kotlin.text.o.L(str, arrayOf("|"))}.
            List<String> listL = java.util.Arrays.asList(str.split("\\|", -1));
            if (listL.size() == 4) {
                long j7 = Long.parseLong(listL.get(1));
                long j8 = Long.parseLong(listL.get(2));
                long j9 = Long.parseLong(listL.get(3));
                VideoModel videoModel = this.N0;
                if (videoModel == null || j7 != videoModel.getAid()) {
                    return;
                }
                VideoModel videoModel2 = this.N0;
                if (videoModel2 != null) {
                    videoModel2.setCid(j8);
                }
                VideoModel videoModel3 = this.N0;
                if (videoModel3 != null) {
                    videoModel3.setProgress(j9);
                }
                VideoDetailAdapter adapter = this.H0;
                if (adapter != null) {
                    adapter.setVideo(this.N0);
                }
                if (adapter != null) {
                    adapter.notifyItemChanged(0);
                }
                VideoDetailAdapter adapter2 = this.H0;
                if (adapter2 != null) {
                    adapter2.notifyItemChanged(1);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override // com.xx.blbl.ui.j, androidx.fragment.app.Fragment
    public final void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        Bundle bundle2 = getArguments();
        if (bundle2 != null) {
            Serializable serializable = bundle2.getSerializable("model");
            if (serializable instanceof VideoModel) {
                VideoModel videoModel = (VideoModel) serializable;
                this.N0 = videoModel;
                this.J0 = videoModel.getBvid();
                this.K0 = videoModel.getAid();
                this.L0 = videoModel.getCid();
                this.M0 = videoModel.getTitle();
            }
            String string = bundle2.getString("bvid");
            if (string != null && !TextUtils.isEmpty(string)) {
                this.J0 = string;
            }
            String string2 = bundle2.getString("title");
            if (string2 != null && !TextUtils.isEmpty(string2)) {
                this.M0 = string2;
            }
            if (bundle2.getLong("avid") != 0) {
                this.K0 = bundle2.getLong("avid");
            }
            if (bundle2.getLong("cid") != 0) {
                this.L0 = bundle2.getLong("cid");
            }
            if (this.K0 == 0 && !TextUtils.isEmpty(this.J0)) {
                this.K0 = VideoId.toAid(this.J0);
            }
            if (this.K0 != 0 && TextUtils.isEmpty(this.J0)) {
                this.J0 = VideoId.toBvid(this.K0);
            }
            if (this.N0 == null) {
                VideoModel videoModel2 = new VideoModel();
                this.N0 = videoModel2;
                videoModel2.setBvid(this.J0);
                videoModel2.setAid(this.K0);
                videoModel2.setCid(this.L0);
                videoModel2.setTitle(this.M0);
            }
            Serializable serializable2 = bundle2.getSerializable("list");
            List list = serializable2 instanceof List ? (List) serializable2 : null;
            if (list != null) {
                this.O0 = list;
            }
        }
    }
}
