package id.tuxlarped;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Простые файловые логи. Все логи лежат в files/tux/logs/. */
public final class Logs {
    private Logs() {}

    private static final SimpleDateFormat TS = new SimpleDateFormat("HH:mm:ss", Locale.ROOT);

    public static synchronized void append(File f, String line) {
        try (FileOutputStream out = new FileOutputStream(f, true)) {
            out.write((TS.format(new Date()) + " " + line + "\n").getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            // Лог не должен ронять запуск.
        }
    }

    /** Последние maxLines строк файла (читает не больше ~512 КБ с конца). */
    public static String tail(File f, int maxLines) {
        if (f == null || !f.isFile()) return "";
        try {
            long len = f.length();
            int max = 512 * 1024;
            byte[] buf;
            try (java.io.RandomAccessFile raf = new java.io.RandomAccessFile(f, "r")) {
                int n = (int) Math.min(len, max);
                buf = new byte[n];
                raf.seek(len - n);
                raf.readFully(buf);
            }
            String s = new String(buf, StandardCharsets.UTF_8);
            String[] lines = s.split("\n");
            int from = Math.max(0, lines.length - maxLines);
            StringBuilder sb = new StringBuilder();
            for (int i = from; i < lines.length; i++) sb.append(lines[i]).append('\n');
            return sb.toString();
        } catch (IOException e) {
            return "[cannot read " + f.getName() + ": " + e + "]\n";
        }
    }

    public static List<File> files(File logsDir) {
        File[] list = logsDir.listFiles();
        if (list == null) return new ArrayList<>();
        Arrays.sort(list, (a, b) -> a.getName().compareTo(b.getName()));
        List<File> out = new ArrayList<>();
        for (File f : list) if (f.isFile()) out.add(f);
        return out;
    }

    public static void clear(File logsDir) {
        for (File f : files(logsDir)) //noinspection ResultOfMethodCallIgnored
            f.delete();
    }

    /** Складывает все логи и build-info компонентов в zip и возвращает его. */
    public static File exportZip(RuntimeDirs d, File targetDir) throws IOException {
        //noinspection ResultOfMethodCallIgnored
        targetDir.mkdirs();
        String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(new Date());
        File zip = new File(targetDir, "TUXlarped-logs-" + stamp + ".zip");
        try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(zip))) {
            for (File f : files(d.logs)) addToZip(z, "logs/" + f.getName(), f);
            File[] infos = d.info.listFiles();
            if (infos != null) for (File f : infos) if (f.isFile()) addToZip(z, "info/" + f.getName(), f);
        }
        return zip;
    }

    private static void addToZip(ZipOutputStream z, String name, File f) throws IOException {
        z.putNextEntry(new ZipEntry(name));
        Files.copy(f.toPath(), z);
        z.closeEntry();
    }
}
