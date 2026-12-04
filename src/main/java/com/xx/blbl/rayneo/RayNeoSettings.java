package com.xx.blbl.rayneo;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;

public final class RayNeoSettings {
    private static final String PREFS = "rayneo_adaptation";
    private static final int BUTTON_TAG = 0x7e00bb02;
    private RayNeoSettings() { }

    public static boolean television(Context context) { return context.getSharedPreferences(PREFS, 0).getBoolean("television", true); }
    public static void television(Context context, boolean value) { context.getSharedPreferences(PREFS, 0).edit().putBoolean("television", value).apply(); }

    public static void install(View settingsRoot) {
        if (!RayNeoRuntime.enabled(settingsRoot.getContext())) return;
        int id = settingsRoot.getResources().getIdentifier("container_about", "id", settingsRoot.getContext().getPackageName());
        View view = settingsRoot.findViewById(id);
        if (!(view instanceof ViewGroup) || view.getTag(BUTTON_TAG) != null) return;
        final Context context = view.getContext();
        Button button = new Button(context);
        button.setText("右触控板：鼠标 / 光标导航");
        button.setTextSize(16);
        button.setFocusable(true);
        button.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { show(context); }
        });
        ((ViewGroup) view).addView(button, 0, new ViewGroup.LayoutParams(-1, 54));
        view.setTag(BUTTON_TAG, button);
    }

    public static void show(final Context context) {
        final AlertDialog dialog = new AlertDialog.Builder(context).setTitle("右触控板操作模式")
                .setSingleChoiceItems(new String[]{"鼠标：滑动移动，单击点击，双击返回", "光标导航（试验）：四向滑动选中，单击确定，双击返回"}, television(context) ? 1 : 0,
                    new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface dialog, int which) { television(context, which == 1); dialog.dismiss(); }
                    }).setNegativeButton("保持当前模式", null).create();
        dialog.show(); RayNeoRuntime.installDialog(dialog);
        RayNeoRuntime.setUnmovedConfirm(dialog, new Runnable() {
            @Override public void run() { dialog.dismiss(); }
        });
        if (television(context)) dialog.getListView().post(new Runnable() {
            @Override public void run() {
                if (!dialog.isShowing()) return;
                dialog.getListView().requestFocusFromTouch();
                dialog.getListView().setSelection(1);
            }
        });
    }

    public static void failure(final Context context) {
        AlertDialog dialog = new AlertDialog.Builder(context).setTitle("按键未送达")
                .setMessage("当前系统未接收光标导航按键，已保持当前操作模式。如需临时改用鼠标模式请手动选择，或稍后在设置 → 关于应用 → 右触控板中切换。")
                .setNegativeButton("保持光标导航", null)
                .setPositiveButton("切换为鼠标模式", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        television(context, false);
                    }
                }).create();
        dialog.show(); RayNeoRuntime.installDialog(dialog);
    }
}
