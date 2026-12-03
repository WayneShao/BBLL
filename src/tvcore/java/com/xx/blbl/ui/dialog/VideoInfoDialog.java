package com.xx.blbl.ui.dialog;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.Window;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatDialog;
import com.xx.blbl.R;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.platform.Presentation;

public final class VideoInfoDialog {
    private VideoInfoDialog() { }

    public interface CoverLoader {
        void load(String url, ImageView image);
    }

    public static void show(Context context, VideoModel video, CoverLoader covers) {
        AppCompatDialog dialog = new AppCompatDialog(context, R.style.DialogTheme);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        View content = LayoutInflater.from(dialog.getContext()).inflate(R.layout.dialog_video_info, null);
        dialog.setContentView(content);
        ImageView image = content.findViewById(R.id.imageView);
        TextView title = content.findViewById(R.id.text_title);
        TextView description = content.findViewById(R.id.text_description);
        content.findViewById(R.id.button_close).setOnClickListener(view -> dialog.dismiss());
        dialog.setCanceledOnTouchOutside(true);
        Presentation.show(dialog);
        covers.load(video.getPic(), image);
        title.setText(video.getTitle());
        description.setText(video.getDesc());
    }
}
