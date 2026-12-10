package id.tuxlarped;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Окружение и командная строка для Box64 -> Wine. Повторяет то, что уже проверено smoke-тестом
 * (scripts/m007-wine-smoke-test.sh): пути гостевых библиотек задаются через BOX64_LD_LIBRARY_PATH.
 */
public final class WineEnv {
    private WineEnv() {}

    public static Map<String, String> build(RuntimeDirs d, boolean withDisplay) {
        String root = d.rootfs.getAbsolutePath();
        String wineRoot = root + "/opt/tux-wine";
        Map<String, String> e = new LinkedHashMap<>();

        e.put("HOME", d.home.getAbsolutePath());
        e.put("TMPDIR", d.tmp.getAbsolutePath());
        e.put("XDG_RUNTIME_DIR", d.tmp.getAbsolutePath());
        e.put("PATH", "/system/bin:/system/xbin");

        e.put("BOX64_LD_LIBRARY_PATH", join(
            root + "/lib/x86_64-linux-gnu",
            root + "/usr/lib/x86_64-linux-gnu",
            root + "/lib64",
            root + "/usr/lib64",
            wineRoot + "/lib",
            wineRoot + "/lib64"));
        e.put("BOX64_PATH", join(wineRoot + "/bin", root + "/usr/bin", root + "/bin"));
        for (String[] kv : TuxConfig.BOX64_ENV) e.put(kv[0], kv[1]);

        e.put("WINEPREFIX", d.prefix.getAbsolutePath());
        e.put("WINEARCH", "win64");
        e.put("WINESERVER", d.wineserver().getAbsolutePath());
        e.put("WINEDEBUG", "err+all,fixme-all");
        // Без Mono/Gecko: их установщик в Wine на телефоне только мешает.
        StringBuilder ov = new StringBuilder("mscoree,mshtml,winemenubuilder.exe=d");
        if (d.dxvkReady()) ov.append(";d3d9,d3d10core,d3d11,dxgi=n");
        e.put("WINEDLLOVERRIDES", ov.toString());

        e.put("DXVK_LOG_LEVEL", "info");
        e.put("DXVK_LOG_PATH", d.logs.getAbsolutePath());
        e.put("DXVK_STATE_CACHE_PATH", d.prefix.getAbsolutePath());

        if (withDisplay) e.put("DISPLAY", "127.0.0.1:" + TuxConfig.X_DISPLAY);
        return e;
    }

    /** box64 <wine> args... */
    public static List<String> wineCommand(RuntimeDirs d, String... args) {
        List<String> cmd = new ArrayList<>();
        cmd.add(d.box64.getAbsolutePath());
        cmd.add(d.wine().getAbsolutePath());
        for (String a : args) cmd.add(a);
        return cmd;
    }

    private static String join(String... parts) {
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (!new File(p).isDirectory()) continue;
            if (sb.length() > 0) sb.append(':');
            sb.append(p);
        }
        return sb.toString();
    }
}
