package x5;

import android.view.View;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.recyclerview.widget.RecyclerView;
import com.xx.blbl.R;

/**
 * Header row of the player settings menu ({@code cell_player_setting_head}).
 *
 * <p>Direct port of the shipped {@code x5.a}. It only exposes the two text
 * views the adapter binds: the section title and the optional sub-title.</p>
 */
public final class a extends RecyclerView.ViewHolder {

    /* JADX INFO: renamed from: a, reason: collision with root package name */
    public final AppCompatTextView a;

    /* JADX INFO: renamed from: b, reason: collision with root package name */
    public final AppCompatTextView b;

    public a(View view) {
        super(view);
        this.a = (AppCompatTextView) view.findViewById(R.id.textView);
        this.b = (AppCompatTextView) view.findViewById(R.id.subTextView);
    }
}
