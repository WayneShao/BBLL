package com.xx.blbl.ui.fragment.detail;

import android.os.Bundle;
import android.view.View;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.series.EpisodeProgressModel;
import com.xx.blbl.model.series.EpisodesDetailModel;
import com.xx.blbl.model.series.SeriesUserState;
import com.xx.blbl.network.NetworkManager;
import com.xx.blbl.ui.MainActivity;
import com.xx.blbl.ui.adapter.detail.series.SeriesDetailAdapter;
import com.xx.blbl.ui.adapter.video.ItemFocus;
import java.util.List;
import kotlin.Lazy;
import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;
import org.koin.java.KoinJavaComponent;

/* JADX INFO: loaded from: classes.dex */
public final class SeriesDetailFragment extends com.xx.blbl.ui.BaseFragment {

    /* JADX INFO: renamed from: G0, reason: collision with root package name */
    public final Lazy<NetworkManager> networkManager = KoinJavaComponent.inject(NetworkManager.class, null, null);

    /* JADX INFO: renamed from: H0, reason: collision with root package name */
    public SeriesDetailAdapter detailAdapter;

    /* JADX INFO: renamed from: I0, reason: collision with root package name */
    public RecyclerView recyclerView;
    public Long seasonId;

    /* JADX INFO: renamed from: K0, reason: collision with root package name */
    public Long episodeId;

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
        SeriesDetailAdapter adapter = new SeriesDetailAdapter();
        this.detailAdapter = adapter;
        RecyclerView recyclerView2 = this.recyclerView;
        if (recyclerView2 != null) {
            recyclerView2.setAdapter(adapter);
        }
        SeriesDetailAdapter adapter2 = this.detailAdapter;
        if (adapter2 != null) {
            adapter2.setItemFocus(new ItemFocus() {
                @Override // com.xx.blbl.ui.adapter.video.ItemFocus
                public void onFocus(View focused, int position) {
                    Object tag = focused.getTag();
                    if (!"continueWatch".equals(tag) && !"followSeries".equals(tag)) {
                        return;
                    }
                    RecyclerView list = SeriesDetailFragment.this.recyclerView;
                    if (list != null) {
                        list.smoothScrollToPosition(0);
                    }
                }
            });
        }
        setLoading(true);
        SeriesDetailLoader.load(this);
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public final void onMessageEvent(String str) {
        if (str == null || !str.startsWith("playEpisode")) {
            return;
        }
        try {
            // Shipped {@code kotlin.text.o.L(str, arrayOf("|"))}: a literal
            // delimiter split that keeps trailing empty parts.
            List<String> listL = java.util.Arrays.asList(str.split("\\|", -1));
            if (listL.size() == 4) {
                long j7 = Long.parseLong((String) listL.get(1));
                long j8 = Long.parseLong((String) listL.get(2)) / ((long) 1000);
                String str2 = (String) listL.get(3);
                EpisodeProgressModel episodeProgressModel = new EpisodeProgressModel();
                episodeProgressModel.setLast_ep_id(j7);
                episodeProgressModel.setLast_ep_index(str2);
                episodeProgressModel.setLast_time(j8);
                SeriesDetailAdapter adapter = this.detailAdapter;
                if (adapter != null) {
                    EpisodesDetailModel episodesDetailModel = adapter.getModel();
                    SeriesUserState user_status = episodesDetailModel != null ? episodesDetailModel.getUser_status() : null;
                    if (user_status != null) {
                        user_status.setProgress(episodeProgressModel);
                    }
                    adapter.notifyItemChanged(0);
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
            this.seasonId = Long.valueOf(bundle2.getLong("seasonId"));
        }
        Bundle bundle3 = getArguments();
        if (bundle3 != null) {
            this.episodeId = Long.valueOf(bundle3.getLong("episodeId"));
        }
        Bundle bundle4 = getArguments();
        if (bundle4 != null) {
            bundle4.getString("title");
        }
    }

    @Override // com.xx.blbl.ui.j, androidx.fragment.app.Fragment
    public final void onDestroyView() {
        super.onDestroyView();
        SeriesDetailAdapter adapter = this.detailAdapter;
        if (adapter != null) {
            adapter.setModel(null);
            adapter.setItemFocus(null);
            adapter.notifyDataSetChanged();
        }
        this.recyclerView = null;
        this.detailAdapter = null;
    }
}
