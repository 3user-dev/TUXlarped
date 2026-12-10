package id.tuxlarped;

import android.os.Build;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Самопроверка без игры и без X-сервера: что установлено, отвечает ли Box64, запускается ли Wine
 * под Box64, что есть у телефона по Vulkan. Результат пишется в logs/selftest.log и возвращается
 * как текст для показа.
 */
public final class SelfTest {
    private SelfTest() {}

    public static String run(RuntimeDirs d) {
        d.ensureDirs();
        File log = d.log("selftest.log");
        StringBuilder r = new StringBuilder();

        r.append("TUXlarped ").append(TuxConfig.VERSION).append('\n');
        r.append("Device: ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL)
            .append(" / Android ").append(Build.VERSION.RELEASE).append(" (API ").append(Build.VERSION.SDK_INT).append(")\n");
        r.append("ABI: ").append(String.join(",", Build.SUPPORTED_ABIS)).append('\n');
        r.append("SoC: ").append(prop("ro.soc.model")).append(" / ").append(prop("ro.board.platform")).append('\n');
        r.append("Vulkan HAL: ").append(prop("ro.hardware.vulkan")).append('\n');
        r.append("Vulkan libs: ").append(exists("/system/lib64/libvulkan.so")).append(" system, ")
            .append(exists("/vendor/lib64/hw/vulkan." + prop("ro.hardware.vulkan") + ".so")).append(" vendor\n\n");

        r.append("box64:  ").append(flag(d.box64Ready())).append('\n');
        r.append("wine:   ").append(flag(d.wineReady())).append('\n');
        r.append("xkb:    ").append(flag(d.xkbReady())).append('\n');
        r.append("dxvk:   ").append(flag(d.dxvkReady())).append('\n');
        r.append("turnip: ").append(flag(d.turnipReady())).append(" (not used yet)\n\n");

        if (!d.box64Ready()) {
            r.append("Box64 is missing: IMPORT RUNTIME first.\n");
            return finish(log, r);
        }

        Map<String, String> env = WineEnv.build(d, false);

        r.append("[box64 --version]\n");
        r.append(runCapture(d, log, cmd(d.box64.getAbsolutePath(), "--version"), env, 20_000)).append('\n');

        if (!d.wineReady()) {
            r.append("Wine is missing: import TUXlarped-wine-glibc-x86_64.\n");
            return finish(log, r);
        }

        r.append("[box64 wine --version]\n");
        r.append(runCapture(d, log, WineEnv.wineCommand(d, "--version"), env, TuxConfig.SELFTEST_TIMEOUT_MS)).append('\n');
        return finish(log, r);
    }

    private static String runCapture(RuntimeDirs d, File log, List<String> cmd, Map<String, String> env, long timeoutMs) {
        File out = d.log("selftest-step.log");
        //noinspection ResultOfMethodCallIgnored
        out.delete();
        int rc = ProcessRunner.run(cmd, env, d.home, out, timeoutMs);
        String text = Logs.tail(out, 40);
        Logs.append(log, "$ " + String.join(" ", cmd) + " -> " + rc);
        Logs.append(log, text);
        String verdict = rc == 0 ? "PASS" : rc == ProcessRunner.TIMEOUT ? "TIMEOUT" : "FAIL (exit " + rc + ")";
        return text + "=> " + verdict + "\n";
    }

    private static String finish(File log, StringBuilder r) {
        Logs.append(log, "----- report -----\n" + r);
        return r.toString();
    }

    private static List<String> cmd(String... parts) {
        List<String> l = new ArrayList<>();
        for (String p : parts) l.add(p);
        return l;
    }

    private static String flag(boolean ok) { return ok ? "OK" : "MISSING"; }
    private static String exists(String path) { return new File(path).exists() ? "yes" : "no"; }

    private static String prop(String name) {
        try {
            Process p = new ProcessBuilder("/system/bin/getprop", name).redirectErrorStream(true).start();
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[256];
            int n;
            java.io.InputStream in = p.getInputStream();
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            p.waitFor();
            String s = bo.toString().trim();
            return s.isEmpty() ? "?" : s;
        } catch (Exception e) {
            return "?";
        }
    }
}
