package com.tuxlarped;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.preference.PreferenceManager;

import com.winlator.R;

import java.io.File;

/** Главный экран TUXlarped: PLAY / SELECT GAME. Чёрно-белый стиль, свой интерфейс. */
public class LauncherActivity extends Activity {
    public static final String PREF_GAME_EXE = "tux_game_exe";
    private static final int REQ_PERMISSIONS = 11;
    private static final int REQ_PICK_GAME = 12;

    private SharedPreferences prefs;
    private TextView playButton;
    private TextView selectButton;
    private TextView statusText;
    private TextView progressLabel;
    private BarView progressBar;

    private boolean runtimeReady = false;
    private boolean installing = false;
    private boolean launching = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = PreferenceManager.getDefaultSharedPreferences(this);
        setContentView(buildUi());
        refreshButtons();
    }

    @Override
    protected void onResume() {
        super.onResume();
        launching = false;
        hideSystemUi();
        refreshButtons();
        if (!runtimeReady && !installing) ensurePermissionsThenInstall();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideSystemUi();
    }

    @SuppressWarnings("deprecation")
    private void hideSystemUi() {
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION |
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
            View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    // ---- UI ----------------------------------------------------------------------------------

    private View buildUi() {
        final int pad = Ui.dp(this, 28);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BLACK);
        root.addView(new StripesView(this), new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.HORIZONTAL);
        content.setPadding(pad, Ui.dp(this, 16), pad, Ui.dp(this, 44));
        root.addView(content, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.tux_logo);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        logo.setAdjustViewBounds(true);
        content.addView(logo, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams columnLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.2f);
        columnLp.leftMargin = Ui.dp(this, 20);
        content.addView(column, columnLp);

        TextView title = new TextView(this);
        title.setText("TUXlarped");
        title.setTextColor(Ui.WHITE);
        title.setTypeface(Ui.mono(true));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 42);
        title.setLetterSpacing(0.03f);
        title.setSingleLine(true);
        column.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("HATRED // ANDROID LAUNCHER");
        subtitle.setTextColor(Ui.GRAY);
        subtitle.setTypeface(Ui.mono(false));
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        subtitle.setLetterSpacing(0.3f);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.bottomMargin = Ui.dp(this, 26);
        column.addView(subtitle, subLp);

        playButton = Ui.blockButton(this, "PLAY", true);
        playButton.setOnClickListener(v -> onPlay());
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnLp.bottomMargin = Ui.dp(this, 14);
        column.addView(playButton, btnLp);

        selectButton = Ui.blockButton(this, "SELECT GAME", false);
        selectButton.setOnClickListener(v -> openPicker());
        column.addView(selectButton, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        statusText = new TextView(this);
        statusText.setTextColor(Ui.GRAY);
        statusText.setTypeface(Ui.mono(false));
        statusText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        statusText.setMaxLines(2);
        statusText.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stLp.topMargin = Ui.dp(this, 18);
        column.addView(statusText, stLp);

        // Нижняя панель: прогресс + подпись
        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setGravity(Gravity.CENTER_HORIZONTAL);
        bottom.setPadding(pad, 0, pad, Ui.dp(this, 10));
        FrameLayout.LayoutParams bottomLp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        root.addView(bottom, bottomLp);

        progressLabel = new TextView(this);
        progressLabel.setTextColor(Ui.WHITE);
        progressLabel.setTypeface(Ui.mono(true));
        progressLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        progressLabel.setLetterSpacing(0.2f);
        progressLabel.setVisibility(View.GONE);
        bottom.addView(progressLabel);

        progressBar = new BarView(this);
        progressBar.setVisibility(View.GONE);
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 6));
        barLp.topMargin = Ui.dp(this, 4);
        barLp.bottomMargin = Ui.dp(this, 6);
        bottom.addView(progressBar, barLp);

        TextView credit = new TextView(this);
        credit.setText(TuxConfig.LAUNCHER_CREDIT);
        credit.setTextColor(Ui.GRAY);
        credit.setTypeface(Ui.mono(false));
        credit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        credit.setLetterSpacing(0.15f);
        bottom.addView(credit);

        TextView version = new TextView(this);
        version.setText("v" + TuxConfig.VERSION);
        version.setTextColor(0xFF555555);
        version.setTypeface(Ui.mono(false));
        version.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        FrameLayout.LayoutParams verLp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.END);
        verLp.rightMargin = pad;
        verLp.bottomMargin = Ui.dp(this, 10);
        root.addView(version, verLp);

        return root;
    }

    private void refreshButtons() {
        if (playButton == null) return;
        File exe = getSelectedExe();
        boolean canPlay = runtimeReady && !launching && exe != null;
        Ui.setBlockState(this, playButton, true, canPlay);
        Ui.setBlockState(this, selectButton, false, !launching);

        if (exe != null) statusText.setText("GAME: " + exe.getAbsolutePath());
        else statusText.setText("NO GAME SELECTED");
    }

    private File getSelectedExe() {
        String path = prefs.getString(PREF_GAME_EXE, null);
        if (path == null) return null;
        File f = new File(path);
        return GameFinder.isHatredExe(f) ? f : null;
    }

    // ---- Actions -----------------------------------------------------------------------------

    private void onPlay() {
        if (launching) return;
        if (!runtimeReady) {
            toast(installing ? "SYSTEM FILES ARE STILL INSTALLING" : "RUNTIME IS NOT READY");
            if (!installing) ensurePermissionsThenInstall();
            return;
        }
        File exe = getSelectedExe();
        if (exe == null) {
            toast("SELECT HATRED FIRST");
            openPicker();
            return;
        }
        launching = true;
        refreshButtons();
        GameLauncher.play(this, exe, message -> {
            launching = false;
            toast(message);
            refreshButtons();
        });
    }

    private void openPicker() {
        startActivityForResult(new Intent(this, GamePickerActivity.class), REQ_PICK_GAME);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_GAME && resultCode == RESULT_OK && data != null) {
            String path = data.getStringExtra("path");
            if (path != null) prefs.edit().putString(PREF_GAME_EXE, path).apply();
            refreshButtons();
        }
    }

    // ---- Permissions & runtime install -------------------------------------------------------

    private boolean hasStoragePermission() {
        if (Build.VERSION.SDK_INT < 23) return true;
        return checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED &&
            checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    private void ensurePermissionsThenInstall() {
        if (!hasStoragePermission() && Build.VERSION.SDK_INT >= 23) {
            requestPermissions(new String[]{
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_PERMISSIONS);
            return;
        }
        startRuntimeInstall();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_PERMISSIONS) {
            if (!hasStoragePermission()) toast("STORAGE PERMISSION IS NEEDED TO READ THE GAME FILES");
            startRuntimeInstall();
        }
    }

    private void startRuntimeInstall() {
        if (installing) return;
        installing = true;
        progressLabel.setVisibility(View.VISIBLE);
        progressBar.setVisibility(View.VISIBLE);
        progressLabel.setText("PREPARING...");
        progressBar.setFraction(0f);
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        RuntimeInstaller.installIfNeeded(this, new RuntimeInstaller.Listener() {
            @Override
            public void onProgress(String label, int percent) {
                progressLabel.setText(label + "  " + percent + "%");
                progressBar.setFraction(percent / 100f);
            }

            @Override
            public void onDone(boolean success) {
                installing = false;
                runtimeReady = success;
                getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                progressLabel.setVisibility(View.GONE);
                progressBar.setVisibility(View.GONE);
                if (!success) toast("INSTALL FAILED. FREE SOME STORAGE AND RESTART");
                refreshButtons();
            }
        });
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
    }

    // ---- Views -------------------------------------------------------------------------------

    /** Диагональная штриховка на фоне. */
    private static final class StripesView extends View {
        private final Paint paint = new Paint();
        private final int step;

        StripesView(Activity a) {
            super(a);
            paint.setColor(0x16FFFFFF);
            paint.setStrokeWidth(Ui.dpf(a, 1f));
            step = Ui.dp(a, 16);
        }

        @Override
        protected void onDraw(Canvas c) {
            int w = getWidth();
            int h = getHeight();
            for (int x = -h; x < w; x += step) c.drawLine(x, h, x + h, 0, paint);
        }
    }

    /** Тонкая белая полоса прогресса. */
    private static final class BarView extends View {
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fill = new Paint();
        private final RectF rect = new RectF();
        private float fraction = 0f;

        BarView(Activity a) {
            super(a);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setColor(Ui.WHITE);
            stroke.setStrokeWidth(Ui.dpf(a, 1f));
            fill.setColor(Ui.WHITE);
        }

        void setFraction(float f) {
            fraction = Math.max(0f, Math.min(1f, f));
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth();
            float h = getHeight();
            rect.set(0.5f, 0.5f, w - 0.5f, h - 0.5f);
            c.drawRect(rect, stroke);
            c.drawRect(0, 0, w * fraction, h, fill);
        }
    }
}
