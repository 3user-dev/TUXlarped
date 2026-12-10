package id.tuxlarped;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Главный экран TUXlarped: PLAY, SELECT GAME, IMPORT RUNTIME, TEST, LOGS. Чёрно-белый стиль. */
public class MainActivity extends Activity {
    public static final String PREF_GAME_EXE = "tux_game_exe";
    private static final int REQ_PERMISSIONS = 11;
    private static final int REQ_PICK_GAME = 12;
    private static final int REQ_IMPORT = 13;

    private SharedPreferences prefs;
    private RuntimeDirs dirs;
    private TextView playButton;
    private TextView selectButton;
    private TextView importButton;
    private TextView testButton;
    private TextView logsButton;
    private TextView statusText;
    private TextView progressLabel;
    private BarView progressBar;

    private boolean busy = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("tux", MODE_PRIVATE);
        dirs = new RuntimeDirs(this);
        dirs.ensureDirs();
        setContentView(buildUi());
        requestStorageIfNeeded();
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideSystemUi();
        refresh();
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
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 38);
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
        subLp.bottomMargin = Ui.dp(this, 18);
        column.addView(subtitle, subLp);

        playButton = Ui.blockButton(this, "PLAY", true);
        playButton.setOnClickListener(v -> onPlay());
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnLp.bottomMargin = Ui.dp(this, 10);
        column.addView(playButton, btnLp);

        selectButton = Ui.blockButton(this, "SELECT GAME", false);
        selectButton.setOnClickListener(v -> openPicker());
        LinearLayout.LayoutParams selLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        selLp.bottomMargin = Ui.dp(this, 10);
        column.addView(selectButton, selLp);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        importButton = smallButton(row, "IMPORT", v -> onImport());
        testButton = smallButton(row, "TEST", v -> onSelfTest());
        logsButton = smallButton(row, "LOGS", v -> startActivity(new Intent(this, LogActivity.class)));
        column.addView(row, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        statusText = new TextView(this);
        statusText.setTextColor(Ui.GRAY);
        statusText.setTypeface(Ui.mono(false));
        statusText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        statusText.setMaxLines(7);
        statusText.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stLp.topMargin = Ui.dp(this, 14);
        column.addView(statusText, stLp);

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setGravity(Gravity.CENTER_HORIZONTAL);
        bottom.setPadding(pad, 0, pad, Ui.dp(this, 10));
        root.addView(bottom, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));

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

    private TextView smallButton(LinearLayout row, String label, View.OnClickListener l) {
        TextView t = Ui.blockButton(this, label, false, 12);
        t.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.rightMargin = Ui.dp(this, 8);
        row.addView(t, lp);
        return t;
    }

    private void refresh() {
        if (playButton == null) return;
        File exe = getSelectedExe();
        boolean running = GameSession.isRunning();
        boolean canPlay = dirs.readyToPlay() && exe != null && !busy && !running;
        Ui.setBlockState(this, playButton, true, canPlay);
        Ui.setBlockState(this, selectButton, false, !busy && !running);
        Ui.setBlockState(this, importButton, false, !busy && !running);
        Ui.setBlockState(this, testButton, false, !busy && !running);
        Ui.setBlockState(this, logsButton, false, true);

        statusText.setText(
            "BOX64   " + flag(dirs.box64Ready()) + "\n" +
            "WINE    " + flag(dirs.wineReady()) + "\n" +
            "XKB     " + flag(dirs.xkbReady()) + "\n" +
            "DXVK    " + flag(dirs.dxvkReady()) + "\n" +
            "GAME    " + (exe != null ? exe.getAbsolutePath() : "NOT SELECTED"));
    }

    private static String flag(boolean ok) { return ok ? "OK" : "MISSING"; }

    private File getSelectedExe() {
        String path = prefs.getString(PREF_GAME_EXE, null);
        if (path == null) return null;
        File f = new File(path);
        return GameFinder.isHatredExe(f) ? f : null;
    }

    // ---- Actions -----------------------------------------------------------------------------

    private void onPlay() {
        if (busy || GameSession.isRunning()) return;
        if (!dirs.readyToPlay()) {
            toast("RUNTIME IS INCOMPLETE: USE IMPORT");
            return;
        }
        File exe = getSelectedExe();
        if (exe == null) {
            toast("SELECT HATRED FIRST");
            openPicker();
            return;
        }
        busy = true;
        refresh();
        showProgress("STARTING", -1);
        GameSession.start(this, exe, new GameSession.Listener() {
            @Override
            public void onStatus(String text) {
                showProgress(text, -1);
            }

            @Override
            public void onFinished(boolean ok, String message) {
                busy = false;
                hideProgress();
                refresh();
                toast(ok ? message : "ERROR: " + message);
                if (!ok) showText("LAUNCH ERROR", message + "\n\nLogs: LOGS button, or files/tux/logs.");
            }
        });
    }

    private void onImport() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(i, REQ_IMPORT);
    }

    private void onSelfTest() {
        busy = true;
        refresh();
        showProgress("SELF-TEST", -1);
        new Thread(() -> {
            String report = SelfTest.run(dirs);
            runOnUiThread(() -> {
                busy = false;
                hideProgress();
                refresh();
                showText("SELF-TEST", report);
            });
        }, "tux-selftest").start();
    }

    private void openPicker() {
        startActivityForResult(new Intent(this, GamePickerActivity.class), REQ_PICK_GAME);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) return;

        if (requestCode == REQ_PICK_GAME) {
            String path = data.getStringExtra("path");
            if (path != null) prefs.edit().putString(PREF_GAME_EXE, path).apply();
            refresh();
        } else if (requestCode == REQ_IMPORT) {
            List<Uri> uris = new ArrayList<>();
            if (data.getClipData() != null) {
                for (int i = 0; i < data.getClipData().getItemCount(); i++)
                    uris.add(data.getClipData().getItemAt(i).getUri());
            } else if (data.getData() != null) {
                uris.add(data.getData());
            }
            if (uris.isEmpty()) return;
            busy = true;
            refresh();
            showProgress("IMPORTING", 0);
            getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            ArtifactImporter.run(this, uris, new ArtifactImporter.Listener() {
                @Override
                public void onProgress(String label, int percent) {
                    showProgress(label, percent);
                }

                @Override
                public void onDone(boolean ok, String message) {
                    busy = false;
                    getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    hideProgress();
                    refresh();
                    showText(ok ? "IMPORT DONE" : "IMPORT PROBLEM", message);
                }
            });
        }
    }

    // ---- Permissions -------------------------------------------------------------------------

    private boolean hasStoragePermission() {
        return checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED &&
            checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestStorageIfNeeded() {
        if (hasStoragePermission()) return;
        requestPermissions(new String[]{
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_PERMISSIONS);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_PERMISSIONS && !hasStoragePermission())
            toast("STORAGE PERMISSION IS NEEDED TO READ THE GAME FILES");
    }

    // ---- Helpers -----------------------------------------------------------------------------

    private void showProgress(String label, int percent) {
        progressLabel.setVisibility(View.VISIBLE);
        progressBar.setVisibility(View.VISIBLE);
        progressLabel.setText(percent >= 0 ? label + "  " + percent + "%" : label);
        progressBar.setFraction(percent >= 0 ? percent / 100f : 1f);
    }

    private void hideProgress() {
        progressLabel.setVisibility(View.GONE);
        progressBar.setVisibility(View.GONE);
    }

    private void showText(String title, String body) {
        TextView tv = new TextView(this);
        tv.setText(body);
        tv.setTextColor(Ui.WHITE);
        tv.setTypeface(Ui.mono(false));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setTextIsSelectable(true);
        int p = Ui.dp(this, 16);
        tv.setPadding(p, p, p, p);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Ui.BLACK);
        sv.addView(tv);
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(title)
            .setView(sv)
            .setPositiveButton("OK", null)
            .show();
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
