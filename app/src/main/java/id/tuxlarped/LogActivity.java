package id.tuxlarped;

import android.app.Activity;
import android.os.Bundle;
import android.os.Environment;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;

/** Просмотр логов и их выгрузка одним zip-файлом в Download. */
public class LogActivity extends Activity {
    private TextView text;
    private RuntimeDirs dirs;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        dirs = new RuntimeDirs(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BLACK);
        root.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 10));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        addButton(bar, "BACK", false, v -> finish());
        addButton(bar, "REFRESH", false, v -> reload());
        addButton(bar, "EXPORT ZIP", true, v -> export());
        addButton(bar, "CLEAR", false, v -> {
            Logs.clear(dirs.logs);
            reload();
        });

        ScrollView scroll = new ScrollView(this);
        text = new TextView(this);
        text.setTextColor(Ui.WHITE);
        text.setTypeface(Ui.mono(false));
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        text.setTextIsSelectable(true);
        scroll.addView(text);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        lp.topMargin = Ui.dp(this, 12);
        root.addView(scroll, lp);

        setContentView(root);
        reload();
    }

    private void addButton(LinearLayout bar, String label, boolean filled, View.OnClickListener l) {
        TextView t = Ui.blockButton(this, label, filled, 12);
        t.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.rightMargin = Ui.dp(this, 10);
        bar.addView(t, lp);
    }

    private void reload() {
        StringBuilder sb = new StringBuilder();
        for (File f : Logs.files(dirs.logs)) {
            sb.append("===== ").append(f.getName()).append(" =====\n");
            sb.append(Logs.tail(f, 120)).append('\n');
        }
        if (sb.length() == 0) sb.append("No logs yet.");
        text.setText(sb.toString());
    }

    private void export() {
        try {
            File zip = Logs.exportZip(dirs, Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS));
            Toast.makeText(this, "SAVED: " + zip.getAbsolutePath(), Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "EXPORT FAILED: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }
}
