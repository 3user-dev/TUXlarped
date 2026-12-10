package id.tuxlarped;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/** Запуск процессов: всегда с логом в файл, с таймаутом и без потери кода выхода. */
public final class ProcessRunner {
    private ProcessRunner() {}

    public static final int TIMEOUT = -999;
    public static final int START_FAILED = -998;

    /** Запускает процесс и ждёт завершения (или таймаута). Вывод дописывается в log. */
    public static int run(List<String> cmd, Map<String, String> env, File cwd, File log, long timeoutMs) {
        Process p = null;
        try {
            p = start(cmd, env, cwd, log);
            if (p.waitFor(timeoutMs, TimeUnit.MILLISECONDS)) return p.exitValue();
            p.destroy();
            if (!p.waitFor(3, TimeUnit.SECONDS)) p.destroyForcibly();
            return TIMEOUT;
        } catch (IOException e) {
            Logs.append(log, "[tux] cannot start " + cmd.get(0) + ": " + e);
            return START_FAILED;
        } catch (InterruptedException e) {
            if (p != null) p.destroyForcibly();
            Thread.currentThread().interrupt();
            return TIMEOUT;
        }
    }

    /** Запускает процесс и сразу возвращает управление. */
    public static Process start(List<String> cmd, Map<String, String> env, File cwd, File log) throws IOException {
        ProcessBuilder pb = new ProcessBuilder(cmd);
        if (cwd != null) pb.directory(cwd);
        if (env != null) {
            Map<String, String> e = pb.environment();
            for (Map.Entry<String, String> kv : env.entrySet()) e.put(kv.getKey(), kv.getValue());
        }
        pb.redirectErrorStream(true);
        pb.redirectOutput(ProcessBuilder.Redirect.appendTo(log));
        Logs.append(log, "[tux] $ " + String.join(" ", cmd));
        return pb.start();
    }
}
