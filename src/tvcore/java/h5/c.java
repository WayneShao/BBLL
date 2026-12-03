package h5;

import android.view.View;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.appcompat.widget.LinearLayoutCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import kotlin.jvm.internal.Intrinsics;

/**
 * One row of {@code cell_search_recently}: a leading icon plus a title.
 *
 * <p>Direct port of the shipped {@code y5.b}. {@link h5.a} binds the title and
 * picks the icon ({@code ic_history} for a stored search, {@code ic_hot} for a
 * hot word, hidden when {@code hot_id} is {@code "0"}); the container carries
 * the search keyword as its tag and forwards taps with the adapter position.
 * Focus toggles the selected state of the title so the pill background reacts
 * to the remote's focus.</p>
 */
public final class c extends RecyclerView.ViewHolder {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final AppCompatImageView a;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final AppCompatTextView b;

    /* JADX INFO: renamed from: c, reason: collision with root package name */
    public final LinearLayoutCompat c;

    public c(View view, com.xx.blbl.ui.adapter.OnItemClickListener onItemClick) {
        super(view);
        Intrinsics.checkNotNullParameter(onItemClick, "onItemClick");
        this.a = (AppCompatImageView) view.findViewById(R.id.image_icon);
        this.b = (AppCompatTextView) view.findViewById(R.id.text_title);
        LinearLayoutCompat clickView = (LinearLayoutCompat) view.findViewById(R.id.click_view);
        this.c = clickView;
        clickView.setOnClickListener(v -> onItemClick.onClick(v, getBindingAdapterPosition()));
        clickView.setOnFocusChangeListener((v, hasFocus) -> this.b.setSelected(hasFocus));
    }
}
