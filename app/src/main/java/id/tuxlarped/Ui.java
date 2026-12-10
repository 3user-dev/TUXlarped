package id.tuxlarped;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.TextView;

/** Мелкие помощники для чёрно-белого интерфейса, который строится кодом (без XML). */
public final class Ui {
    private Ui() {}

    public static final int BLACK = Color.BLACK;
    public static final int WHITE = Color.WHITE;
    public static final int GRAY = 0xFF8A8A8A;
    public static final int DARK = 0xFF141414;

    public static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    public static float dpf(Context c, float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics());
    }

    public static Typeface mono(boolean bold) {
        return Typeface.create(Typeface.MONOSPACE, bold ? Typeface.BOLD : Typeface.NORMAL);
    }

    public static GradientDrawable rect(int fill, int stroke, int strokeWidthPx) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(fill);
        if (strokeWidthPx > 0) d.setStroke(strokeWidthPx, stroke);
        return d;
    }

    /** Плоская кнопка с жёсткой "тенью" со смещением (брутализм). */
    public static Drawable blockBackground(Context c, boolean filled, boolean enabled) {
        int line = enabled ? WHITE : 0xFF4A4A4A;
        int fill = filled && enabled ? WHITE : BLACK;
        int shadow = enabled ? 0xFF5A5A5A : 0xFF222222;
        int off = dp(c, 5);
        GradientDrawable shadowRect = rect(shadow, shadow, 0);
        GradientDrawable face = rect(fill, line, dp(c, 2));
        LayerDrawable ld = new LayerDrawable(new Drawable[]{shadowRect, face});
        ld.setLayerInset(0, off, off, 0, 0);
        ld.setLayerInset(1, 0, 0, off, off);
        return ld;
    }

    public static TextView blockButton(Context c, String text, boolean filled) {
        return blockButton(c, text, filled, 18);
    }

    public static TextView blockButton(Context c, String text, boolean filled, float textSp) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTypeface(mono(true));
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSp);
        t.setLetterSpacing(0.18f);
        t.setGravity(Gravity.CENTER);
        t.setAllCaps(true);
        t.setClickable(true);
        t.setFocusable(true);
        setBlockState(c, t, filled, true);
        return t;
    }

    public static void setBlockState(Context c, TextView t, boolean filled, boolean enabled) {
        t.setBackground(blockBackground(c, filled, enabled));
        int textColor = !enabled ? 0xFF4A4A4A : (filled ? BLACK : WHITE);
        t.setTextColor(textColor);
        int p = dp(c, 5);
        t.setPadding(dp(c, 16), dp(c, 12), dp(c, 16) + p, dp(c, 12) + p);
    }
}
