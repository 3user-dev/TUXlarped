package id.tuxlarped;

/** Все настройки TUXlarped в одном месте. */
public final class TuxConfig {
    private TuxConfig() {}

    public static final String VERSION = "2.0.1";
    public static final String LAUNCHER_CREDIT = "Launcher by User";

    // ---- Игра: лаунчер запускает только Hatred -----------------------------------------------
    public static final String EXE_LAUNCHER = "hatred.exe";
    public static final String EXE_SHIPPING = "hatred-win64-shipping.exe";

    // ---- Графика / экран ---------------------------------------------------------------------
    /** Разрешение виртуального экрана X-сервера. */
    public static final String SCREEN_SIZE = "1280x720";

    // ---- X-сервер ----------------------------------------------------------------------------
    public static final int X_DISPLAY = 0;
    /** TCP-порт X-сервера на loopback (6000 + номер дисплея). Wine подключается сюда. */
    public static final int X_PORT = 6000 + X_DISPLAY;

    // ---- Box64 (набор «Intermediate»: баланс скорости и стабильности) ------------------------
    public static final String[][] BOX64_ENV = {
        {"BOX64_LOG", "1"},
        {"BOX64_NOBANNER", "1"},
        {"BOX64_DYNAREC_SAFEFLAGS", "1"},
        {"BOX64_DYNAREC_BIGBLOCK", "1"},
        {"BOX64_DYNAREC_FASTNAN", "1"},
        {"BOX64_DYNAREC_FASTROUND", "1"},
        {"BOX64_DYNAREC_STRONGMEM", "0"},
    };

    /** Файлы DXVK, которые копируются в system32 префикса Wine. */
    public static final String[] DXVK_DLLS = {"d3d9.dll", "d3d10core.dll", "d3d11.dll", "dxgi.dll"};

    // ---- Таймауты (мс) -----------------------------------------------------------------------
    public static final long SELFTEST_TIMEOUT_MS = 180_000L;
    public static final long WINEBOOT_TIMEOUT_MS = 600_000L;
    public static final long X_START_TIMEOUT_MS = 30_000L;
}
