package id.tuxlarped;

import android.content.Context;

import java.io.File;

/**
 * Раскладка runtime внутри app-private каталога. Всё лежит в files/tux/:
 *
 *   box64/box64                       Box64 (Android ARM64)
 *   rootfs/                           Debian amd64 glibc + Wine (opt/tux-wine)
 *   dxvk/x64/*.dll                    DXVK (Windows x64)
 *   turnip/lib/arm64-v8a/*.so         Mesa Turnip (опционально, пока не используется)
 *   prefix/                           Wine prefix для Hatred
 *   home/, tmp/                       HOME и TMPDIR для процессов
 *   logs/                             логи (X-сервер, Wine, DXVK, self-test)
 */
public final class RuntimeDirs {
    public final File base;
    public final File box64Dir;
    public final File box64;
    public final File rootfs;
    public final File dxvk;
    public final File turnip;
    public final File prefix;
    public final File home;
    public final File tmp;
    public final File logs;
    public final File info;

    public RuntimeDirs(Context ctx) {
        base = new File(ctx.getFilesDir(), "tux");
        box64Dir = new File(base, "box64");
        box64 = new File(box64Dir, "box64");
        rootfs = new File(base, "rootfs");
        dxvk = new File(base, "dxvk");
        turnip = new File(base, "turnip");
        prefix = new File(base, "prefix");
        home = new File(base, "home");
        tmp = new File(base, "tmp");
        logs = new File(base, "logs");
        info = new File(base, "info");
    }

    public void ensureDirs() {
        for (File f : new File[]{base, box64Dir, home, tmp, logs, info, new File(tmp, ".X11-unix")})
            //noinspection ResultOfMethodCallIgnored
            f.mkdirs();
    }

    public File wine() { return new File(rootfs, "opt/tux-wine/bin/wine"); }
    public File wineserver() { return new File(rootfs, "opt/tux-wine/bin/wineserver"); }
    public File xkb() { return new File(rootfs, "usr/share/X11/xkb"); }
    public File log(String name) { return new File(logs, name); }

    public boolean box64Ready() { return box64.isFile() && box64.canExecute(); }
    public boolean wineReady() { return wine().isFile(); }
    public boolean xkbReady() { return new File(xkb(), "rules/evdev").exists(); }
    public boolean dxvkReady() {
        for (String n : TuxConfig.DXVK_DLLS)
            if (!new File(dxvk, "x64/" + n).isFile()) return false;
        return true;
    }
    public boolean turnipReady() { return new File(turnip, "lib/arm64-v8a/libvulkan_freedreno.so").isFile(); }

    /** Минимум, без которого игру не запустить. */
    public boolean readyToPlay() { return box64Ready() && wineReady() && xkbReady(); }
}
