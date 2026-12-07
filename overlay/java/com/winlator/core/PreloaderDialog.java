package com.winlator.core;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.winlator.R;

/**
 * TUXlarped: заменяет экран "Запуск..." движка на чёрно-белую заставку с логотипом.
 * API полностью совпадает с оригинальным классом (его вызывает движок).
 */
public class PreloaderDialog {
    private final Activity activity;
    private Dialog dialog;
    private ValueAnimator pulse;

    public PreloaderDialog(Activity activity) {
        this.activity = activity;
    }

    private void create() {
        if (dialog != null) return;
        dialog = new Dialog(activity, android.R.style.Theme_Translucent_NoTitleBar_Fullscreen);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCancelable(false);
        dialog.setCanceledOnTouchOutside(false);

        FrameLayout root = new FrameLayout(activity);
        root.setBackgroundColor(Color.BLACK);

        LinearLayout column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER);

        ImageView logo = new ImageView(activity);
        logo.setImageResource(R.drawable.tux_logo);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int logoSize = (int)(activity.getResources().getDisplayMetrics().density * 150);
        column.addView(logo, new LinearLayout.LayoutParams(logoSize, logoSize));

        final TextView text = new TextView(activity);
        text.setText("LOADING");
        text.setTextColor(Color.WHITE);
        text.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        text.setLetterSpacing(0.4f);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tl.topMargin = (int)(activity.getResources().getDisplayMetrics().density * 14);
        column.addView(text, tl);

        pulse = ValueAnimator.ofFloat(0.25f, 1f);
        pulse.setDuration(900);
        pulse.setRepeatMode(ValueAnimator.REVERSE);
        pulse.setRepeatCount(ValueAnimator.INFINITE);
        pulse.addUpdateListener(a -> text.setAlpha((float)a.getAnimatedValue()));

        root.addView(column, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        dialog.setContentView(root);

        Window window = dialog.getWindow();
        if (window != null) {
            window.clearFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
            window.clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        }
    }

    public synchronized void show(int textResId) {
        if (isShowing()) return;
        close();
        if (dialog == null) create();
        dialog.show();
        if (pulse != null) pulse.start();
    }

    public void showOnUiThread(final int textResId) {
        activity.runOnUiThread(() -> show(textResId));
    }

    public synchronized void close() {
        try {
            if (pulse != null) pulse.cancel();
            if (dialog != null) dialog.dismiss();
        }
        catch (Exception e) {}
    }

    public void closeOnUiThread() {
        activity.runOnUiThread(this::close);
    }

    public boolean isShowing() {
        return dialog != null && dialog.isShowing();
    }
}
