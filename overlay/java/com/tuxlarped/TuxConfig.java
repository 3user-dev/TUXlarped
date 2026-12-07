package com.tuxlarped;

/**
 * Единое место для настроек TUXlarped. Всё, что хочется потюнить, правится здесь.
 */
public final class TuxConfig {
    private TuxConfig() {}

    public static final String LAUNCHER_CREDIT = "Launcher by User";
    public static final String VERSION = "0.1";

    // ---- Runtime ---------------------------------------------------------------------------
    /** Имя контейнера (Wine prefix), который лаунчер создаёт для игры. */
    public static final String CONTAINER_NAME = "TUXlarped";
    /** Разрешение виртуального экрана Wine. Hatred комфортно идёт на 1280x720. */
    public static final String SCREEN_SIZE = "1280x720";
    /** Пресет Box64: STABILITY, CONSERVATIVE, INTERMEDIATE, PERFORMANCE. */
    public static final String BOX64_PRESET = "INTERMEDIATE";

    /**
     * Версии компонентов. Пустая строка = версия по умолчанию из движка.
     * Сюда можно вписать версии из ваших архивов, например:
     * BOX64_VERSION = "0.4.5", DXVK_VERSION = "2.6.1", VKD3D_VERSION = "2.14.1", TURNIP_VERSION = "26.0.3".
     */
    public static final String BOX64_VERSION = "";
    public static final String DXVK_VERSION = "";
    public static final String VKD3D_VERSION = "";
    public static final String TURNIP_VERSION = "";

    /** Доп. аргументы запуска игры (например "-windowed"). Обычно не нужны. */
    public static final String GAME_ARGS = "";

    // ---- Игра ------------------------------------------------------------------------------
    /** Лаунчер умеет запускать ТОЛЬКО эти файлы (в нижнем регистре). */
    public static final String EXE_LAUNCHER = "hatred.exe";
    public static final String EXE_SHIPPING = "hatred-win64-shipping.exe";

    // ---- Управление ------------------------------------------------------------------------
    /** Сколько мс после старта показывается кнопка SKIP (заставки), потом режим MENU. */
    public static final long INTRO_SKIP_MS = 90_000L;
    /** Автоматически переключать меню/игра по состоянию курсора игры (ручное переключение остаётся). */
    public static final boolean AUTO_MODE = true;
    /** Автострельба, когда правый стик (прицел) отклонён сильнее порога. */
    public static final boolean AUTO_FIRE = false;
    /** Радиус курсора от центра экрана при максимальном отклонении стика прицела (доля высоты экрана). */
    public static final float AIM_RADIUS = 0.32f;
    /** Вертикальное положение персонажа на экране (0.5 = центр). */
    public static final float AIM_CENTER_Y = 0.5f;
    /** Прозрачность оверлея кнопок (0..1). */
    public static final float OVERLAY_ALPHA = 0.85f;
}
