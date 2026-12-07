package com.tuxlarped;

import android.app.Dialog;
import android.graphics.drawable.ColorDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.winlator.XServerDisplayActivity;
import com.winlator.core.AppUtils;
import com.winlator.widget.TouchpadView;
import com.winlator.widget.XServerView;
import com.winlator.xserver.XServer;

/**
 * Точки входа, которые assemble.py вставляет в XServerDisplayActivity движка:
 *  - attach(): добавляет наше сенсорное управление поверх X-сервера;
 *  - onBackPressed(): вместо бокового меню Winlator показывает чёрно-белое меню паузы.
 */
public final class TuxGameHooks {
    private TuxGameHooks() {}

    private static Dialog pauseDialog;

    public static void attach(XServerDisplayActivity activity, FrameLayout rootView, XServer xServer,
                              TouchpadView touchpad, XServerView xServerView) {
        // Сенсорная мышь: касание = курсор прыгает в точку касания (для меню игры).
        touchpad.setMoveCursorToTouchpoint(true);

        TuxControlsView controls = new TuxControlsView(activity, xServer, xServerView.getRenderer());
        rootView.addView(controls, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    public static void onBackPressed(final XServerDisplayActivity activity) {
        if (pauseDialog != null && pauseDialog.isShowing()) {
            pauseDialog.dismiss();
            return;
        }

        final Dialog dialog = new Dialog(activity, android.R.style.Theme_Translucent_NoTitleBar);
        pauseDialog = dialog;

        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setBackground(Ui.rect(Ui.BLACK, Ui.WHITE, Ui.dp(activity, 2)));
        int pad = Ui.dp(activity, 22);
        card.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(activity);
        title.setText("PAUSED");
        title.setTextColor(Ui.WHITE);
        title.setTypeface(Ui.mono(true));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        title.setLetterSpacing(0.3f);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tl.bottomMargin = Ui.dp(activity, 16);
        card.addView(title, tl);

        TextView resume = Ui.blockButton(activity, "RESUME", true);
        resume.setOnClickListener(v -> dialog.dismiss());
        TextView keyboard = Ui.blockButton(activity, "KEYBOARD", false);
        keyboard.setOnClickListener(v -> {
            dialog.dismiss();
            AppUtils.showKeyboard(activity);
        });
        TextView exit = Ui.blockButton(activity, "EXIT GAME", false);
        exit.setOnClickListener(v -> {
            dialog.dismiss();
            activity.tuxExit();
        });

        int[] order = {0, 1, 2};
        TextView[] buttons = {resume, keyboard, exit};
        for (int i : order) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                Ui.dp(activity, 260), ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Ui.dp(activity, 10);
            card.addView(buttons[i], lp);
        }

        FrameLayout frame = new FrameLayout(activity);
        frame.setBackgroundColor(0xB0000000);
        frame.addView(card, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        dialog.setContentView(frame);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(0x00000000));
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        }
        dialog.setOnDismissListener(d -> AppUtils.hideSystemUI(activity));
        dialog.show();
    }
}
