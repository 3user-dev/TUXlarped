package com.tuxlarped;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.AssetManager;
import android.os.Handler;
import android.os.Looper;

import androidx.preference.PreferenceManager;

import com.winlator.container.Container;
import com.winlator.container.ContainerManager;
import com.winlator.core.DefaultVersion;
import com.winlator.core.FileUtils;
import com.winlator.core.GeneralComponents;
import com.winlator.core.TarCompressorUtils;
import com.winlator.core.WineInfo;
import com.winlator.xenvironment.RootFS;
import com.winlator.xenvironment.RootFSInstaller;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Первая установка рантайма: распаковка rootfs (Wine, glibc, Box64 и т.д.) и копирование
 * ваших компонентов (box64 / dxvk / vkd3d / wined3d / turnip) в installed_components.
 * Использует классы движка, но без интерфейса Winlator.
 */
public final class RuntimeInstaller {
    private RuntimeInstaller() {}

    public interface Listener {
        /** Вызывается в UI-потоке. percent: 0..100. */
        void onProgress(String label, int percent);
        /** Вызывается в UI-потоке. */
        void onDone(boolean success);
    }

    private static final String COMPONENTS_ASSET_DIR = "tux_components";
    private static final String[] COMPONENT_TYPES = {"box64", "turnip", "dxvk", "vkd3d", "wined3d"};

    public static boolean isRootFsReady(Context context) {
        RootFS rootFS = RootFS.find(context);
        return rootFS.isValid() && rootFS.getVersion() >= RootFSInstaller.LATEST_VERSION;
    }

    public static void installIfNeeded(final Context context, final Listener listener) {
        final Handler ui = new Handler(Looper.getMainLooper());
        Executors.newSingleThreadExecutor().execute(() -> {
            boolean ok = true;
            try {
                if (!isRootFsReady(context)) ok = installRootFs(context, ui, listener);
                if (ok) copyComponents(context, ui, listener);
            }
            catch (Throwable t) {
                t.printStackTrace();
                ok = false;
            }
            final boolean result = ok;
            ui.post(() -> listener.onDone(result));
        });
    }

    private static void post(Handler ui, final Listener l, final String label, final int percent) {
        ui.post(() -> l.onProgress(label, percent));
    }

    private static boolean installRootFs(final Context context, final Handler ui, final Listener listener) {
        RootFS rootFS = RootFS.find(context);
        File rootDir = rootFS.getRootDir();

        resetPreferenceVersions(context);
        clearRootDir(rootDir);
        post(ui, listener, "INSTALLING SYSTEM FILES", 0);

        final long contentLength = Math.max(1, TarCompressorUtils.getContentLength(
            TarCompressorUtils.Type.ZSTD, context, RootFSInstaller.FILENAME, rootDir));
        final AtomicLong total = new AtomicLong();
        final int[] last = {-1};

        boolean success = TarCompressorUtils.extract(TarCompressorUtils.Type.ZSTD, context, RootFSInstaller.FILENAME, rootDir, (file, size) -> {
            if (size > 0) {
                int progress = (int)Math.min(95, (total.addAndGet(size) * 95L) / contentLength);
                if (progress != last[0]) {
                    last[0] = progress;
                    post(ui, listener, "INSTALLING SYSTEM FILES", progress);
                }
            }
            return file;
        });

        if (success) {
            rootFS.createRFSVersionFile(RootFSInstaller.LATEST_VERSION);
            resetContainerRfsVersions(context);
        }
        return success;
    }

    private static void copyComponents(Context context, Handler ui, Listener listener) throws Exception {
        AssetManager assets = context.getAssets();
        post(ui, listener, "INSTALLING COMPONENTS", 96);

        for (String type : COMPONENT_TYPES) {
            String[] names = assets.list(COMPONENTS_ASSET_DIR + "/" + type);
            if (names == null) continue;

            File dstDir = GeneralComponents.getComponentDir(GeneralComponents.Type.valueOf(type.toUpperCase(Locale.ROOT)), context);
            dstDir.mkdirs();
            for (String name : names) {
                if (!name.endsWith(".tzst")) continue;
                File dst = new File(dstDir, name);
                if (dst.isFile() && dst.length() > 0) continue;

                File tmp = new File(dstDir, name + ".part");
                try (InputStream in = assets.open(COMPONENTS_ASSET_DIR + "/" + type + "/" + name);
                     OutputStream out = new FileOutputStream(tmp)) {
                    byte[] buf = new byte[256 * 1024];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                }
                if (!tmp.renameTo(dst)) {
                    FileUtils.delete(dst);
                    tmp.renameTo(dst);
                }
            }
        }
        post(ui, listener, "READY", 100);
    }

    // ---- helpers copied from the engine installer behaviour -----------------------------------

    private static void resetPreferenceVersions(Context context) {
        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(context);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putString("box64_version", DefaultVersion.BOX64);
        editor.remove("current_box64_version");
        editor.remove("current_graphics_driver");
        editor.apply();
    }

    private static void resetContainerRfsVersions(Context context) {
        ContainerManager manager = new ContainerManager(context);
        for (Container container : manager.getContainers()) {
            String rfsVersion = container.getExtra("rfsVersion");
            String wineVersion = container.getWineVersion();
            if (!rfsVersion.isEmpty() && WineInfo.isMainWineVersion(wineVersion) &&
                Short.parseShort(rfsVersion) <= RootFSInstaller.UPDATE_WINEPREFIX_VERSION) {
                container.putExtra("wineprefixNeedsUpdate", "t");
            }
            container.putExtra("rfsVersion", null);
            container.saveData();
        }
    }

    private static void clearRootDir(File rootDir) {
        if (rootDir.isDirectory()) {
            File[] files = rootDir.listFiles();
            if (files != null) {
                for (File file : files) {
                    if (file.isDirectory()) {
                        String name = file.getName();
                        if (name.equals("home")) continue;
                        if (name.equals("opt")) {
                            clearOptDir(file);
                            continue;
                        }
                    }
                    FileUtils.delete(file);
                }
            }
        }
        else rootDir.mkdirs();
    }

    private static void clearOptDir(File optDir) {
        File[] files = optDir.listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.getName().equals("installed-wine")) continue;
                FileUtils.delete(file);
            }
        }
    }
}
