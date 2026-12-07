package com.tuxlarped;

import java.io.File;
import java.util.ArrayDeque;
import java.util.Locale;

/** Поиск и проверка файлов Hatred. Лаунчер запускает только Hatred, ничего больше. */
public final class GameFinder {
    private GameFinder() {}

    private static final int MAX_DEPTH = 5;
    private static final int MAX_VISITED = 6000;

    public static boolean isHatredExe(File f) {
        if (f == null || !f.isFile()) return false;
        String n = f.getName().toLowerCase(Locale.ROOT);
        return n.equals(TuxConfig.EXE_LAUNCHER) || n.equals(TuxConfig.EXE_SHIPPING);
    }

    /** Ищет Hatred.exe (приоритет) или Hatred-Win64-Shipping.exe внутри папки. */
    public static File find(File dir) {
        if (dir == null) return null;
        if (dir.isFile()) return isHatredExe(dir) ? dir : null;
        if (!dir.isDirectory()) return null;

        File shipping = null;
        int visited = 0;
        ArrayDeque<File> queue = new ArrayDeque<>();
        ArrayDeque<Integer> depths = new ArrayDeque<>();
        queue.add(dir);
        depths.add(0);

        while (!queue.isEmpty() && visited < MAX_VISITED) {
            File d = queue.poll();
            int depth = depths.poll();
            File[] list = d.listFiles();
            if (list == null) continue;
            for (File f : list) {
                visited++;
                if (f.isDirectory()) {
                    if (depth < MAX_DEPTH) {
                        queue.add(f);
                        depths.add(depth + 1);
                    }
                }
                else {
                    String n = f.getName().toLowerCase(Locale.ROOT);
                    if (n.equals(TuxConfig.EXE_LAUNCHER)) return f;
                    if (n.equals(TuxConfig.EXE_SHIPPING) && shipping == null) shipping = f;
                }
            }
        }
        return shipping;
    }

    /**
     * Корень игры, который будет подключён в Wine как диск G:.
     * Для .../Hatred/Binaries/Win64/Hatred-Win64-Shipping.exe это папка выше "Hatred/Binaries".
     */
    public static File gameRoot(File exe) {
        String path = exe.getAbsolutePath();
        String lower = path.toLowerCase(Locale.ROOT);
        int idx = lower.indexOf("/hatred/binaries/");
        if (idx > 0) return new File(path.substring(0, idx));
        return exe.getParentFile();
    }
}
