package com.tuxlarped;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Environment;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.preference.PreferenceManager;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Locale;

/**
 * Простой чёрно-белый выбор игры. Показывает только папки и файлы Hatred,
 * поэтому выбрать что-то другое нельзя.
 */
public class GamePickerActivity extends Activity {
    private static final String PREF_LAST_DIR = "tux_last_dir";

    private SharedPreferences prefs;
    private File current;
    private TextView pathText;
    private TextView emptyText;
    private final ArrayList<File> items = new ArrayList<>();
    private Adapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = PreferenceManager.getDefaultSharedPreferences(this);
        setContentView(buildUi());

        File start = new File(prefs.getString(PREF_LAST_DIR, Environment.getExternalStorageDirectory().getAbsolutePath()));
        if (!start.isDirectory()) start = Environment.getExternalStorageDirectory();
        navigate(start);
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideSystemUi();
    }

    @SuppressWarnings("deprecation")
    private void hideSystemUi() {
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION |
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
            View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    private View buildUi() {
        int pad = Ui.dp(this, 20);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BLACK);
        root.setPadding(pad, Ui.dp(this, 12), pad, Ui.dp(this, 12));

        TextView title = new TextView(this);
        title.setText("SELECT HATRED");
        title.setTextColor(Ui.WHITE);
        title.setTypeface(Ui.mono(true));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setLetterSpacing(0.2f);
        root.addView(title);

        pathText = new TextView(this);
        pathText.setTextColor(Ui.GRAY);
        pathText.setTypeface(Ui.mono(false));
        pathText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        pathText.setSingleLine(true);
        pathText.setEllipsize(android.text.TextUtils.TruncateAt.START);
        LinearLayout.LayoutParams pathLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pathLp.topMargin = Ui.dp(this, 4);
        pathLp.bottomMargin = Ui.dp(this, 8);
        root.addView(pathText, pathLp);

        ListView list = new ListView(this);
        list.setDivider(new ColorDrawable(0xFF2A2A2A));
        list.setDividerHeight(1);
        list.setSelector(new ColorDrawable(0x33FFFFFF));
        adapter = new Adapter();
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) -> onItem(items.get(position)));
        LinearLayout.LayoutParams listLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(list, listLp);

        emptyText = new TextView(this);
        emptyText.setTextColor(Ui.GRAY);
        emptyText.setTypeface(Ui.mono(false));
        emptyText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        emptyText.setGravity(Gravity.CENTER);
        emptyText.setVisibility(View.GONE);
        root.addView(emptyText, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        barLp.topMargin = Ui.dp(this, 8);
        root.addView(bar, barLp);

        TextView up = Ui.blockButton(this, "UP", false);
        up.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        up.setOnClickListener(v -> goUp());
        TextView use = Ui.blockButton(this, "USE THIS FOLDER", true);
        use.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        use.setOnClickListener(v -> useFolder());
        TextView cancel = Ui.blockButton(this, "CANCEL", false);
        cancel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        cancel.setOnClickListener(v -> finish());

        LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        LinearLayout.LayoutParams b2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 2f);
        LinearLayout.LayoutParams b3 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        b1.rightMargin = Ui.dp(this, 10);
        b2.rightMargin = Ui.dp(this, 10);
        bar.addView(up, b1);
        bar.addView(use, b2);
        bar.addView(cancel, b3);
        return root;
    }

    private void navigate(File dir) {
        current = dir;
        prefs.edit().putString(PREF_LAST_DIR, dir.getAbsolutePath()).apply();
        pathText.setText(dir.getAbsolutePath());

        items.clear();
        File[] files = dir.listFiles();
        if (files == null) {
            emptyText.setText("ACCESS DENIED OR FOLDER IS UNREADABLE");
            emptyText.setVisibility(View.VISIBLE);
        }
        else {
            ArrayList<File> dirs = new ArrayList<>();
            ArrayList<File> exes = new ArrayList<>();
            for (File f : files) {
                if (f.getName().startsWith(".")) continue;
                if (f.isDirectory()) dirs.add(f);
                else if (GameFinder.isHatredExe(f)) exes.add(f);
            }
            Comparator<File> byName = (a, b) -> a.getName().toLowerCase(Locale.ROOT).compareTo(b.getName().toLowerCase(Locale.ROOT));
            File[] d = dirs.toArray(new File[0]);
            Arrays.sort(d, byName);
            items.addAll(Arrays.asList(d));
            items.addAll(exes);
            emptyText.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
            emptyText.setText("NO FOLDERS HERE");
        }
        adapter.notifyDataSetChanged();
    }

    private void onItem(File f) {
        if (f.isDirectory()) navigate(f);
        else finishWith(f);
    }

    private void goUp() {
        File parent = current.getParentFile();
        if (parent != null) navigate(parent);
    }

    private void useFolder() {
        File exe = GameFinder.find(current);
        if (exe == null) {
            Toast.makeText(this, "HATRED NOT FOUND IN THIS FOLDER", Toast.LENGTH_LONG).show();
            return;
        }
        finishWith(exe);
    }

    private void finishWith(File exe) {
        if (!GameFinder.isHatredExe(exe)) {
            Toast.makeText(this, "ONLY HATRED IS SUPPORTED", Toast.LENGTH_LONG).show();
            return;
        }
        setResult(RESULT_OK, new Intent().putExtra("path", exe.getAbsolutePath()));
        finish();
    }

    @Override
    public void onBackPressed() {
        File parent = current != null ? current.getParentFile() : null;
        if (parent != null && !current.equals(Environment.getExternalStorageDirectory())) navigate(parent);
        else finish();
    }

    private final class Adapter extends BaseAdapter {
        @Override
        public int getCount() {
            return items.size();
        }

        @Override
        public Object getItem(int position) {
            return items.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            TextView t = convertView instanceof TextView ? (TextView)convertView : new TextView(GamePickerActivity.this);
            File f = items.get(position);
            boolean dir = f.isDirectory();
            t.setText((dir ? ">  " : "#  ") + f.getName() + (dir ? "/" : ""));
            t.setTextColor(dir ? Ui.WHITE : Ui.BLACK);
            t.setBackgroundColor(dir ? Ui.BLACK : Ui.WHITE);
            t.setTypeface(Ui.mono(!dir));
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            t.setSingleLine(true);
            int p = Ui.dp(GamePickerActivity.this, 12);
            t.setPadding(p, p, p, p);
            return t;
        }
    }
}
