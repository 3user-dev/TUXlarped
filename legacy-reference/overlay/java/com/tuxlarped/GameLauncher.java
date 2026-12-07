package com.tuxlarped;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;

import androidx.preference.PreferenceManager;

import com.winlator.XServerDisplayActivity;
import com.winlator.container.Container;
import com.winlator.container.ContainerManager;
import com.winlator.container.GraphicsDrivers;
import com.winlator.core.AppUtils;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;

/**
 * Подготавливает контейнер (Wine prefix) под Hatred и запускает игру через движок.
 * Должен вызываться из UI-потока.
 */
public final class GameLauncher {
    private GameLauncher() {}

    public interface Result {
        void onError(String message);
    }

    public static void play(final Activity activity, final File exe, final Result result) {
        if (!GameFinder.isHatredExe(exe)) {
            result.onError("THIS IS NOT HATRED");
            return;
        }

        final ContainerManager manager = new ContainerManager(activity);
        Container existing = null;
        for (Container c : manager.getContainers()) {
            if (TuxConfig.CONTAINER_NAME.equals(c.getName())) {
                existing = c;
                break;
            }
        }

        if (existing != null) {
            start(activity, existing, exe, result);
            return;
        }

        try {
            JSONObject data = new JSONObject();
            data.put("name", TuxConfig.CONTAINER_NAME);
            data.put("screenSize", TuxConfig.SCREEN_SIZE);
            data.put("dxwrapper", "dxvk");
            data.put("box64Preset", TuxConfig.BOX64_PRESET);
            data.put("graphicsDriver", pickGraphicsDriver(activity));
            manager.createContainerAsync(data, (container) -> {
                if (container == null) result.onError("CANNOT CREATE CONTAINER");
                else start(activity, container, exe, result);
            });
        }
        catch (JSONException e) {
            result.onError("CONFIG ERROR");
        }
    }

    private static String pickGraphicsDriver(Activity activity) {
        try {
            return GraphicsDrivers.getDefaultDriver(activity);
        }
        catch (Throwable t) {
            return GraphicsDrivers.VORTEK + "," + GraphicsDrivers.DEFAULT_OPENGL_DRIVER;
        }
    }

    private static void start(Activity activity, Container container, File exe, Result result) {
        // Всё, что влияет на запуск, переписываем перед каждым стартом: путь к игре мог измениться.
        File root = GameFinder.gameRoot(exe);
        String drives = "G:" + root.getAbsolutePath()
            + "D:" + AppUtils.DIRECTORY_DOWNLOADS
            + "E:" + AppUtils.INTERNAL_STORAGE;
        container.setDrives(drives);
        container.setScreenSize(TuxConfig.SCREEN_SIZE);
        container.setBox64Preset(TuxConfig.BOX64_PRESET);
        container.setDXWrapper("dxvk");
        container.setGraphicsDriver(pickGraphicsDriver(activity));

        String dxvk = TuxConfig.DXVK_VERSION.isEmpty() ? "" : "version=" + TuxConfig.DXVK_VERSION;
        String vkd3d = TuxConfig.VKD3D_VERSION.isEmpty() ? "" : "version=" + TuxConfig.VKD3D_VERSION;
        container.setDXWrapperConfig(dxvk.isEmpty() && vkd3d.isEmpty() ? "" : dxvk + "|" + vkd3d);

        String turnip = TuxConfig.TURNIP_VERSION.isEmpty() ? "" : "version=" + TuxConfig.TURNIP_VERSION;
        container.setGraphicsDriverConfig(turnip.isEmpty() ? "" : turnip + "|");
        container.saveData();

        if (!TuxConfig.BOX64_VERSION.isEmpty()) {
            SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
            prefs.edit().putString("box64_version", TuxConfig.BOX64_VERSION).apply();
        }

        String execPath = exe.getAbsolutePath();
        if (!TuxConfig.GAME_ARGS.isEmpty()) execPath += " " + TuxConfig.GAME_ARGS;

        Intent intent = new Intent(activity, XServerDisplayActivity.class);
        intent.putExtra("container_id", container.id);
        intent.putExtra("exec_path", execPath);
        activity.startActivity(intent);
    }
}
