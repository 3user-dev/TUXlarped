package id.tuxlarped;

import android.content.Context;

import java.io.File;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * X-сервер Termux-X11 (lorie), встроенный в это приложение.
 *
 * Сервер запускается отдельным процессом через app_process прямо из нашего APK
 * (com.termux.x11.CmdEntryPoint), так же, как это делает штатный loader Termux-X11, но без
 * проверки подписи чужого пакета: код сервера лежит в нашем же APK. Картинку показывает
 * com.termux.x11.MainActivity из этого же приложения: она сама подключается к серверу.
 *
 * Wine подключается к серверу по TCP loopback (127.0.0.1:6000), потому что гостевой glibc
 * не видит unix-сокет в app-private каталоге по пути /tmp/.X11-unix.
 */
public final class X11Server {
    private X11Server() {}

    private static Process process;

    public static synchronized boolean isRunning() {
        return process != null && process.isAlive();
    }

    public static synchronized void start(Context ctx, RuntimeDirs d) throws IOException {
        if (isRunning()) return;
        d.ensureDirs();
        if (!d.xkbReady())
            throw new IOException("rootfs has no X keyboard data (usr/share/X11/xkb): rebuild the rootfs "
                + "with the xkb-data package and import it again");

        List<String> cmd = new ArrayList<>();
        cmd.add("/system/bin/app_process");
        cmd.add("-Xnoimage-dex2oat");
        cmd.add("/");
        cmd.add("--nice-name=tuxlarped-x11");
        cmd.add("com.termux.x11.CmdEntryPoint");
        cmd.add(":" + TuxConfig.X_DISPLAY);
        cmd.add("-ac");
        cmd.add("-listen");
        cmd.add("tcp");

        Map<String, String> env = new HashMap<>();
        env.put("CLASSPATH", ctx.getPackageCodePath());
        env.put("TMPDIR", d.tmp.getAbsolutePath());
        env.put("XKB_CONFIG_ROOT", d.xkb().getAbsolutePath());

        File log = d.log("x11.log");
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.environment().putAll(env);
        // Как в штатном termux-x11: серверу не нужны библиотеки приложения.
        pb.environment().remove("LD_LIBRARY_PATH");
        pb.environment().remove("LD_PRELOAD");
        pb.redirectErrorStream(true);
        pb.redirectOutput(ProcessBuilder.Redirect.appendTo(log));
        Logs.append(log, "[tux] $ " + String.join(" ", cmd));
        process = pb.start();
    }

    /** Ждёт, пока сервер начнёт принимать TCP-подключения. */
    public static boolean waitForTcp(long timeoutMs) {
        long end = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < end) {
            synchronized (X11Server.class) {
                if (process != null && !process.isAlive()) return false;
            }
            try (Socket s = new Socket()) {
                s.connect(new InetSocketAddress("127.0.0.1", TuxConfig.X_PORT), 500);
                return true;
            } catch (IOException ignored) {
                try {
                    Thread.sleep(400);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return false;
                }
            }
        }
        return false;
    }

    public static synchronized void stop() {
        if (process != null) {
            process.destroy();
            process = null;
        }
    }
}
