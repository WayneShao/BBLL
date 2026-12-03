package com.xx.blbl.ui.fragment.live;

import android.os.Bundle;
import android.view.View;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.live.LiveAreaCategoryParent;
import com.xx.blbl.ui.adapter.live.LiveAreaCategoryGridAdapter;
import com.xx.blbl.ui.BaseFragment;
import com.xx.blbl.ui.view.WrapContentGirdLayoutManager;
import java.io.Serializable;
import java.util.List;

/**
 * Live sub-category grid page.
 *
 * <p>Direct port of the shipped {@code p084n5.c}: the page receives a
 * {@link LiveAreaCategoryParent} as the {@code category} argument, lays its
 * children out in an eight-column wrapping grid and fills the adapter from
 * {@link LiveAreaCategoryParent#getList()} once the view is attached. The
 * shipped payload runnable was {@code m5.a} case {@code 3}; it is inlined here
 * because it only forwards that one list.</p>
 */
public final class LiveAreaSubCategoryFragment extends BaseFragment {

    /* JADX INFO: renamed from: G0, reason: collision with root package name */
    public RecyclerView recyclerView;

    /* JADX INFO: renamed from: H0, reason: collision with root package name */
    public LiveAreaCategoryParent categoryParent;

    /* JADX INFO: renamed from: I0, reason: collision with root package name */
    public LiveAreaCategoryGridAdapter gridAdapter;

    @Override // com.xx.blbl.ui.j
    public final int contentLayoutRes() {
        return R.layout.fragment_base_list;
    }

    @Override // com.xx.blbl.ui.j
    public final void bindContentView(View view) {
        RecyclerView recyclerView = (RecyclerView) view.findViewById(R.id.recyclerView);
        this.recyclerView = recyclerView;
        if (recyclerView != null) {
            recyclerView.setLayoutManager(
                    new WrapContentGirdLayoutManager(view.getContext(), 8));
        }
        LiveAreaCategoryGridAdapter adapter = new LiveAreaCategoryGridAdapter();
        this.gridAdapter = adapter;
        RecyclerView grid = this.recyclerView;
        if (grid != null) {
            grid.setAdapter(adapter);
        }
        RecyclerView posted = this.recyclerView;
        if (posted != null) {
            posted.post(this::bindCategories);
        }
    }

    /** Shipped {@code m5.a} case {@code 3}. */
    private void bindCategories() {
        LiveAreaCategoryParent parent = this.categoryParent;
        if (parent == null) {
            return;
        }
        List<com.xx.blbl.model.live.LiveAreaCategory> list = parent.getList();
        LiveAreaCategoryGridAdapter adapter = this.gridAdapter;
        if (list == null || adapter == null) {
            return;
        }
        adapter.replaceItems(list);
    }

    @Override // com.xx.blbl.ui.j, androidx.fragment.app.Fragment
    public final void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        Bundle arguments = getArguments();
        if (arguments == null) {
            return;
        }
        Serializable serializable = arguments.getSerializable("category");
        if (serializable instanceof LiveAreaCategoryParent) {
            this.categoryParent = (LiveAreaCategoryParent) serializable;
        }
    }
}
