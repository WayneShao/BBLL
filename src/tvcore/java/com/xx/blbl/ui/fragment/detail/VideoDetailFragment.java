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
public final class VideoDetailFragment extends com.xx.blbl.ui.BaseFragment {

    /* JADX INFO: renamed from: H0, reason: collision with root package name */
    public VideoDetailAdapter detailAdapter;

    /* JADX INFO: renamed from: I0, reason: collision with root package name */
    public RecyclerView recyclerView;

    /* JADX INFO: renamed from: K0, reason: collision with root package name */
    public long aid;

    /* JADX INFO: renamed from: L0, reason: collision with root package name */
    public long cid;

    /* JADX INFO: renamed from: N0, reason: collision with root package name */
    public VideoModel videoModel;
    public List playlist;

    /* JADX INFO: renamed from: G0, reason: collision with root package name */
    public final Lazy<NetworkManager> networkManager = KoinJavaComponent.inject(NetworkManager.class, null, null);
    public String bvid = "";
    public String videoTitle = "";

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
        this.recyclerView = recyclerView;
        if (recyclerView != null) {
            recyclerView.setLayoutManager(new LinearLayoutManager(view.getContext()));
        }
        VideoDetailAdapter adapter = new VideoDetailAdapter();
        this.detailAdapter = adapter;
        RecyclerView recyclerView2 = this.recyclerView;
        if (recyclerView2 != null) {
            recyclerView2.setAdapter(adapter);
        }
        adapter.setVideo(this.videoModel);
        adapter.setPlaylist(this.playlist);
        adapter.setItemFocus(new ItemFocus() {
            @Override // com.xx.blbl.ui.adapter.video.ItemFocus
            public void onFocus(View focused, int position) {
                Object tag = focused.getTag();
                if (!"playVideo".equals(tag) && !"like".equals(tag) && !"coin".equals(tag)
                        && !"favorite".equals(tag) && !"uploader".equals(tag)) {
                    return;
                }
                RecyclerView list = VideoDetailFragment.this.recyclerView;
                if (list != null) {
                    list.smoothScrollToPosition(0);
                }
            }
        });
        setLoading(true);
        VideoDetailLoader.load(this);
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
                VideoModel videoModel = this.videoModel;
                if (videoModel == null || j7 != videoModel.getAid()) {
                    return;
                }
                VideoModel videoModel2 = this.videoModel;
                if (videoModel2 != null) {
                    videoModel2.setCid(j8);
                }
                VideoModel videoModel3 = this.videoModel;
                if (videoModel3 != null) {
                    videoModel3.setProgress(j9);
                }
                VideoDetailAdapter adapter = this.detailAdapter;
                if (adapter != null) {
                    adapter.setVideo(this.videoModel);
                }
                if (adapter != null) {
                    adapter.notifyItemChanged(0);
                }
                VideoDetailAdapter adapter2 = this.detailAdapter;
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
                this.videoModel = videoModel;
                this.bvid = videoModel.getBvid();
                this.aid = videoModel.getAid();
                this.cid = videoModel.getCid();
                this.videoTitle = videoModel.getTitle();
            }
            String string = bundle2.getString("bvid");
            if (string != null && !TextUtils.isEmpty(string)) {
                this.bvid = string;
            }
            String string2 = bundle2.getString("title");
            if (string2 != null && !TextUtils.isEmpty(string2)) {
                this.videoTitle = string2;
            }
            if (bundle2.getLong("avid") != 0) {
                this.aid = bundle2.getLong("avid");
            }
            if (bundle2.getLong("cid") != 0) {
                this.cid = bundle2.getLong("cid");
            }
            if (this.aid == 0 && !TextUtils.isEmpty(this.bvid)) {
                this.aid = VideoId.toAid(this.bvid);
            }
            if (this.aid != 0 && TextUtils.isEmpty(this.bvid)) {
                this.bvid = VideoId.toBvid(this.aid);
            }
            if (this.videoModel == null) {
                VideoModel videoModel2 = new VideoModel();
                this.videoModel = videoModel2;
                videoModel2.setBvid(this.bvid);
                videoModel2.setAid(this.aid);
                videoModel2.setCid(this.cid);
                videoModel2.setTitle(this.videoTitle);
            }
            Serializable serializable2 = bundle2.getSerializable("list");
            List list = serializable2 instanceof List ? (List) serializable2 : null;
            if (list != null) {
                this.playlist = list;
            }
        }
    }
}
