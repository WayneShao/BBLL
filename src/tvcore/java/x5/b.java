package x5;

import android.view.View;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;
import a5.c;

/**
 * Selectable row of the player settings menu ({@code cell_player_setting}).
 *
 * <p>Direct port of the shipped {@code x5.b}. The icon, primary text, optional
 * value text, the "more" chevron and the "selected" check are bound by
 * {@link e5.g}. Tapping the row forwards the adapter position so the current
 * menu level can resolve the clicked value.</p>
 */
public final class b extends RecyclerView.ViewHolder {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final AppCompatImageView a;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final AppCompatTextView b;

    /* JADX INFO: renamed from: c, reason: collision with root package name */
    public final AppCompatTextView c;

    public final AppCompatImageView d;
    public final AppCompatImageView e;

    public b(View view, c onItemClickListener) {
        super(view);
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(onItemClickListener, "onItemClickListener");
        this.a = (AppCompatImageView) view.findViewById(R.id.imageView);
        this.b = (AppCompatTextView) view.findViewById(R.id.text_view_primary);
        this.c = (AppCompatTextView) view.findViewById(R.id.text_view_sub);
        this.d = (AppCompatImageView) view.findViewById(R.id.icon_more);
        this.e = (AppCompatImageView) view.findViewById(R.id.icon_check);
        view.findViewById(R.id.click_view).setOnClickListener(
                v -> onItemClickListener.onClick(v, getBindingAdapterPosition()));
    }
}
