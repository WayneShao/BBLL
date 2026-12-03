package n5;

import android.os.Bundle;
import android.view.View;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import com.xx.blbl.model.live.LiveAreaCategoryParent;
import com.xx.blbl.ui.adapter.live.LiveAreaCategoryGridAdapter;
import com.xx.blbl.ui.j;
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
public final class c extends j {

    /* JADX INFO: renamed from: G0, reason: collision with root package name */
    public RecyclerView G0;

    /* JADX INFO: renamed from: H0, reason: collision with root package name */
    public LiveAreaCategoryParent H0;

    /* JADX INFO: renamed from: I0, reason: collision with root package name */
    public LiveAreaCategoryGridAdapter I0;

    @Override // com.xx.blbl.ui.j
    public final int U() {
        return R.layout.fragment_base_list;
    }

    @Override // com.xx.blbl.ui.j
    public final void i0(View view) {
        RecyclerView recyclerView = (RecyclerView) view.findViewById(R.id.recyclerView);
        this.G0 = recyclerView;
        if (recyclerView != null) {
            recyclerView.setLayoutManager(
                    new WrapContentGirdLayoutManager(view.getContext(), 8));
        }
        LiveAreaCategoryGridAdapter adapter = new LiveAreaCategoryGridAdapter();
        this.I0 = adapter;
        RecyclerView grid = this.G0;
        if (grid != null) {
            grid.setAdapter(adapter);
        }
        RecyclerView posted = this.G0;
        if (posted != null) {
            posted.post(this::bindCategories);
        }
    }

    /** Shipped {@code m5.a} case {@code 3}. */
    private void bindCategories() {
        LiveAreaCategoryParent parent = this.H0;
        if (parent == null) {
            return;
        }
        List<com.xx.blbl.model.live.LiveAreaCategory> list = parent.getList();
        LiveAreaCategoryGridAdapter adapter = this.I0;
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
            this.H0 = (LiveAreaCategoryParent) serializable;
        }
    }
}
