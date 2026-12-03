package h5;

import android.view.View;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.appcompat.widget.LinearLayoutCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import kotlin.jvm.internal.Intrinsics;
import com.xx.blbl.ui.adapter.OnItemClickListener;

/**
 * One row of {@code cell_hot_word}: a single title line inside a clickable
 * container.
 *
 * <p>Direct port of the shipped {@code y5.a}. The title text is bound by
 * {@link h5.a}; the container carries the search keyword as its tag and
 * forwards taps with the adapter position. Focus toggles the selected state of
 * the title so the row background reacts to the remote's focus.</p>
 */
public final class b extends RecyclerView.ViewHolder {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final AppCompatTextView a;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final LinearLayoutCompat b;

    public b(View view, OnItemClickListener onItemClick) {
        super(view);
        Intrinsics.checkNotNullParameter(onItemClick, "onItemClick");
        this.a = (AppCompatTextView) view.findViewById(R.id.text_title);
        LinearLayoutCompat clickView = (LinearLayoutCompat) view.findViewById(R.id.click_view);
        this.b = clickView;
        clickView.setOnClickListener(v -> onItemClick.onClick(v, getBindingAdapterPosition()));
        clickView.setOnFocusChangeListener((v, hasFocus) -> this.a.setSelected(hasFocus));
    }
}
