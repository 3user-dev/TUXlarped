package id.tuxlarped;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Настройки встроенного экрана X11 (Termux-X11) по умолчанию для Hatred: фиксированное
 * разрешение, полный экран, без лишней панели клавиш. Записываются один раз; дальше
 * пользовательские изменения в настройках экрана не перетираются.
 */
final class LoriePrefs {
    private LoriePrefs() {}

    private static final String MARK = "tux_defaults_v1";

    static void applyDefaults(Context ctx) {
        // Тот же файл, который читает com.termux.x11 через PreferenceManager.getDefaultSharedPreferences().
        SharedPreferences sp = ctx.getSharedPreferences(ctx.getPackageName() + "_preferences", Context.MODE_PRIVATE);
        if (sp.getBoolean(MARK, false)) return;
        sp.edit()
            .putString("displayResolutionMode", "custom")
            .putString("displayResolutionCustom", TuxConfig.SCREEN_SIZE)
            .putBoolean("fullscreen", true)
            .putBoolean("hideCutout", true)
            .putBoolean("showAdditionalKbd", false)
            .putBoolean(MARK, true)
            .apply();
    }
}
