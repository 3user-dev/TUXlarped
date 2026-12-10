package id.tuxlarped;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Запуск Hatred: X-сервер -> экран X11 -> инициализация префикса Wine -> DXVK -> игра.
 * Каждый шаг пишет в лог; при любой ошибке показывается понятная причина и путь к логу.
 */
public final class GameSession {
    public interface Listener {
        void onStatus(String text);
        void onFinished(boolean ok, String message);
    }

    private static volatile boolean running;

    private GameSession() {}

    public static boolean isRunning() { return running; }

    public static void start(Activity activity, File exe, Listener l) {
        if (running) return;
        running = true;
        Context app = activity.getApplicationContext();
        Handler ui = new Handler(Looper.getMainLooper());
        Thread t = new Thread(() -> {
            RuntimeDirs d = new RuntimeDirs(app);
            File log = d.log("session.log");
            String result;
            boolean ok = false;
            try {
                result = runSession(activity, app, d, exe, log, s -> ui.post(() -> l.onStatus(s)));
                ok = result == null;
                if (ok) result = "GAME EXITED";
            } catch (Exception e) {
                Logs.append(log, "FATAL " + e);
                result = e.getMessage() != null ? e.getMessage() : e.toString();
            } finally {
                running = false;
                app.stopService(new Intent(app, KeepAliveService.class));
            }
            final boolean fOk = ok;
            final String fMsg = result;
            ui.post(() -> l.onFinished(fOk, fMsg));
        }, "tux-session");
        t.start();
    }

    /** Возвращает null при нормальном завершении игры, иначе текст ошибки. */
    private static String runSession(Activity activity, Context app, RuntimeDirs d, File exe, File log,
                                     StatusSink status) throws IOException {
        d.ensureDirs();
        Logs.append(log, "=== TUXlarped " + TuxConfig.VERSION + " session ===");
        if (!d.readyToPlay()) return missingMessage(d);
        if (!GameFinder.isHatredExe(exe)) return "Not a Hatred executable: " + exe;

        app.startForegroundService(new Intent(app, KeepAliveService.class));
        LoriePrefs.applyDefaults(app);

        status.set("STARTING DISPLAY");
        X11Server.start(app, d);
        activity.runOnUiThread(() -> {
            Intent i = new Intent();
            i.setClassName(app.getPackageName(), "com.termux.x11.MainActivity");
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            app.startActivity(i);
        });
        if (!X11Server.waitForTcp(TuxConfig.X_START_TIMEOUT_MS))
            return "X server did not start. See logs/x11.log";

        Map<String, String> env = WineEnv.build(d, true);

        File system32 = new File(d.prefix, "drive_c/windows/system32");
        if (!system32.isDirectory()) {
            status.set("CREATING WINE PREFIX (FIRST RUN, MAY TAKE MINUTES)");
            int rc = ProcessRunner.run(WineEnv.wineCommand(d, "wineboot", "--init"), env, d.home,
                d.log("wineboot.log"), TuxConfig.WINEBOOT_TIMEOUT_MS);
            Logs.append(log, "wineboot exit " + rc);
            if (!system32.isDirectory())
                return "Wine prefix was not created (exit " + rc + "). See logs/wineboot.log";
        }

        if (d.dxvkReady()) {
            status.set("INSTALLING DXVK");
            for (String n : TuxConfig.DXVK_DLLS) {
                Files.copy(new File(d.dxvk, "x64/" + n).toPath(), new File(system32, n).toPath(),
                    StandardCopyOption.REPLACE_EXISTING);
            }
        } else {
            Logs.append(log, "DXVK not installed: Direct3D will use Wine's own implementation");
        }

        status.set("RUNNING HATRED");
        List<String> cmd = WineEnv.wineCommand(d, exe.getAbsolutePath());
        File gameLog = d.log("game.log");
        int rc = ProcessRunner.run(cmd, env, exe.getParentFile(), gameLog, Long.MAX_VALUE / 4);
        Logs.append(log, "game exit " + rc);
        stopWine(d, env);
        if (rc != 0) return "Game exited with code " + rc + ". See logs/game.log";
        return null;
    }

    /** Корректно останавливает wineserver, чтобы не оставлять процессы. */
    private static void stopWine(RuntimeDirs d, Map<String, String> env) {
        List<String> cmd = new ArrayList<>();
        cmd.add(d.box64.getAbsolutePath());
        cmd.add(d.wineserver().getAbsolutePath());
        cmd.add("-k");
        ProcessRunner.run(cmd, env, d.home, d.log("session.log"), 20_000);
    }

    private static String missingMessage(RuntimeDirs d) {
        StringBuilder sb = new StringBuilder("Runtime is incomplete:");
        if (!d.box64Ready()) sb.append(" box64");
        if (!d.wineReady()) sb.append(" wine+rootfs");
        else if (!d.xkbReady()) sb.append(" rootfs-without-xkb-data");
        sb.append(". Use IMPORT RUNTIME.");
        return sb.toString();
    }

    private interface StatusSink { void set(String s); }
}
