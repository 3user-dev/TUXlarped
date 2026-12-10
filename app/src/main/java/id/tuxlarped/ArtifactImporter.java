package id.tuxlarped;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.system.ErrnoException;
import android.system.Os;

import com.github.luben.zstd.ZstdInputStream;

import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Импорт артефактов из GitHub Actions в runtime. Принимает то, что скачано с вкладки Actions
 * (zip в zip, как отдаёт GitHub) или готовые файлы:
 *
 *   TUXlarped-box64-android-arm64   -> box64
 *   TUXlarped-wine-glibc-x86_64     -> rootfs (guest-rootfs.tar.zst, внутри Debian + Wine)
 *   TUXlarped-dxvk-win64            -> DXVK DLL
 *   TUXlarped-turnip-arm64          -> Turnip (пока только сохраняется)
 *
 * Распаковка потоковая, без временных копий: rootfs большой, места на телефоне жалко.
 * Контрольные суммы пока не проверяются (см. docs/ROADMAP.md).
 */
public final class ArtifactImporter {
    public interface Listener {
        void onProgress(String label, int percent);
        void onDone(boolean ok, String message);
    }

    private final Context ctx;
    private final RuntimeDirs dirs;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final File logFile;
    private final List<String> installed = new ArrayList<>();
    private final List<String> problems = new ArrayList<>();

    private Listener listener;
    private long totalBytes;
    private long readBytes;
    private long lastUiMs;
    private String label = "";

    private ArtifactImporter(Context ctx) {
        this.ctx = ctx.getApplicationContext();
        this.dirs = new RuntimeDirs(ctx);
        this.logFile = dirs.log("import.log");
    }

    public static void run(Context ctx, List<Uri> uris, Listener l) {
        Thread t = new Thread(() -> new ArtifactImporter(ctx).importAll(uris, l), "tux-import");
        t.start();
    }

    // ---------------------------------------------------------------------------------------

    private void importAll(List<Uri> uris, Listener l) {
        listener = l;
        dirs.ensureDirs();
        for (Uri uri : uris) {
            String name = displayName(uri);
            totalBytes = size(uri);
            readBytes = 0;
            label = name;
            Logs.append(logFile, "import " + name + " (" + totalBytes + " bytes)");
            try (InputStream raw = ctx.getContentResolver().openInputStream(uri)) {
                if (raw == null) throw new IOException("cannot open " + name);
                handleStream(new BufferedInputStream(new CountingStream(raw), 1 << 16), name);
            } catch (Exception e) {
                problems.add(name + ": " + e);
                Logs.append(logFile, "ERROR " + name + ": " + e);
            }
        }
        boolean ok = problems.isEmpty() && !installed.isEmpty();
        StringBuilder msg = new StringBuilder();
        if (!installed.isEmpty()) msg.append("INSTALLED: ").append(String.join(", ", installed));
        if (!problems.isEmpty()) {
            if (msg.length() > 0) msg.append("\n");
            msg.append("PROBLEMS: ").append(String.join("; ", problems));
        }
        if (msg.length() == 0) msg.append("NOTHING RECOGNISED IN THE SELECTED FILES");
        final boolean fOk = ok;
        final String fMsg = msg.toString();
        Logs.append(logFile, "done: " + fMsg);
        ui.post(() -> l.onDone(fOk, fMsg));
    }

    private void handleStream(BufferedInputStream in, String name) throws IOException {
        in.mark(8);
        byte[] m = new byte[4];
        int n = readFully(in, m);
        in.reset();
        if (n >= 4 && m[0] == 'P' && m[1] == 'K') {
            handleZip(in);
        } else if (n >= 4 && (m[0] & 0xFF) == 0x28 && (m[1] & 0xFF) == 0xB5 && (m[2] & 0xFF) == 0x2F && (m[3] & 0xFF) == 0xFD) {
            installRootfs(in);
        } else if (n >= 4 && m[0] == 0x7f && m[1] == 'E' && m[2] == 'L' && m[3] == 'F'
                && name.toLowerCase(Locale.ROOT).contains("box64")) {
            installBox64(in);
        } else {
            problems.add(name + ": unknown file type");
        }
    }

    private void handleZip(InputStream in) throws IOException {
        ZipInputStream z = new ZipInputStream(in);
        ZipEntry e;
        while ((e = z.getNextEntry()) != null) {
            if (e.isDirectory()) continue;
            String path = e.getName().replace('\\', '/');
            String base = path.substring(path.lastIndexOf('/') + 1);
            String lower = base.toLowerCase(Locale.ROOT);
            String parent = path.contains("/") ? path.substring(0, path.lastIndexOf('/')) : "";
            String parentName = parent.substring(parent.lastIndexOf('/') + 1).toLowerCase(Locale.ROOT);
            InputStream es = new NoClose(z);

            if (lower.endsWith(".zip")) {
                handleZip(new BufferedInputStream(es, 1 << 16));
            } else if (lower.endsWith(".tar.zst")) {
                installRootfs(new BufferedInputStream(es, 1 << 16));
            } else if (lower.equals("box64")) {
                installBox64(es);
            } else if (isDxvkDll(lower) && parentName.equals("x64")) {
                installFile(es, new File(dirs.dxvk, "x64/" + lower), false);
                note("dxvk");
            } else if (lower.equals("libvulkan_freedreno.so")) {
                installFile(es, new File(dirs.turnip, "lib/arm64-v8a/libvulkan_freedreno.so"), false);
                note("turnip");
            } else if (lower.equals("build-info.txt")) {
                saveBuildInfo(es);
            }
        }
    }

    private static boolean isDxvkDll(String lower) {
        for (String n : TuxConfig.DXVK_DLLS) if (n.equals(lower)) return true;
        return false;
    }

    private void note(String what) {
        if (!installed.contains(what)) installed.add(what);
    }

    // ---- Отдельные компоненты ----------------------------------------------------------------

    private void installBox64(InputStream in) throws IOException {
        installFile(in, dirs.box64, true);
        note("box64");
    }

    private void installFile(InputStream in, File target, boolean executable) throws IOException {
        //noinspection ResultOfMethodCallIgnored
        target.getParentFile().mkdirs();
        File tmp = new File(target.getPath() + ".part");
        Files.copy(in, tmp.toPath(), StandardCopyOption.REPLACE_EXISTING);
        Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
        try {
            Os.chmod(target.getAbsolutePath(), executable ? 0755 : 0644);
        } catch (ErrnoException e) {
            throw new IOException("chmod " + target + ": " + e.getMessage());
        }
    }

    private void saveBuildInfo(InputStream in) throws IOException {
        byte[] data = readAll(in, 64 * 1024);
        String text = new String(data, StandardCharsets.UTF_8);
        String component = "component";
        for (String line : text.split("\n")) {
            if (line.startsWith("component=")) component = line.substring(10).trim().replaceAll("[^A-Za-z0-9_.-]", "_");
        }
        Files.write(new File(dirs.info, component + ".txt").toPath(), data);
    }

    // ---- rootfs ------------------------------------------------------------------------------

    private void installRootfs(InputStream compressed) throws IOException {
        File stage = new File(dirs.base, "rootfs.new");
        File old = new File(dirs.base, "rootfs.old");
        deleteTree(stage);
        deleteTree(old);
        //noinspection ResultOfMethodCallIgnored
        stage.mkdirs();

        int entries;
        try {
            entries = extractTar(new ZstdInputStream(new NoClose(compressed)), stage);
        } catch (IOException | RuntimeException e) {
            deleteTree(stage);
            throw e;
        }

        File wine = new File(stage, "opt/tux-wine/bin/wine");
        if (!wine.isFile()) {
            deleteTree(stage);
            throw new IOException("rootfs has no opt/tux-wine/bin/wine: import TUXlarped-wine-glibc-x86_64, "
                + "not the plain Debian rootfs");
        }

        if (dirs.rootfs.exists() && !dirs.rootfs.renameTo(old))
            throw new IOException("cannot move the old rootfs aside");
        if (!stage.renameTo(dirs.rootfs)) {
            //noinspection ResultOfMethodCallIgnored
            old.renameTo(dirs.rootfs);
            throw new IOException("cannot activate the new rootfs");
        }
        deleteTree(old);
        Logs.append(logFile, "rootfs installed: " + entries + " entries");
        note("rootfs");
    }

    /** Распаковывает tar. Симлинки сохраняются; абсолютные цели переписываются в относительные внутри dest. */
    private int extractTar(InputStream in, File dest) throws IOException {
        Path root = dest.toPath().toAbsolutePath().normalize();
        int count = 0;
        try (TarArchiveInputStream tar = new TarArchiveInputStream(new BufferedInputStream(in, 1 << 16))) {
            TarArchiveEntry e;
            while ((e = tar.getNextTarEntry()) != null) {
                String name = e.getName();
                while (name.startsWith("./")) name = name.substring(2);
                while (name.startsWith("/")) name = name.substring(1);
                if (name.isEmpty() || name.equals(".")) continue;

                Path target = root.resolve(name).normalize();
                if (!target.startsWith(root)) {
                    Logs.append(logFile, "skip (escapes root): " + e.getName());
                    continue;
                }
                int mode = e.getMode() & 07777;

                if (e.isDirectory()) {
                    Files.createDirectories(target);
                    chmod(target, (mode | 0700) & 0777);
                } else if (e.isSymbolicLink()) {
                    makeSymlink(root, target, e.getLinkName());
                } else if (e.isLink()) {
                    makeHardLink(root, target, e.getLinkName());
                } else if (e.isFile()) {
                    Files.createDirectories(target.getParent());
                    Files.deleteIfExists(target);
                    Files.copy(tar, target);
                    chmod(target, (mode | 0600) & 0777);
                }
                // устройства, fifo и пр. пропускаем: на Android они не нужны и недоступны
                count++;
            }
        }
        return count;
    }

    private void makeSymlink(Path root, Path target, String link) throws IOException {
        Path parent = target.getParent();
        Path resolved = link.startsWith("/")
            ? root.resolve(link.substring(1)).normalize()
            : parent.resolve(link).normalize();
        if (!resolved.startsWith(root)) {
            Logs.append(logFile, "skip symlink leaving rootfs: " + target + " -> " + link);
            return;
        }
        String rel = parent.relativize(resolved).toString();
        if (rel.isEmpty()) rel = ".";
        Files.createDirectories(parent);
        Files.deleteIfExists(target);
        try {
            Os.symlink(rel, target.toString());
        } catch (ErrnoException ex) {
            throw new IOException("symlink " + target + ": " + ex.getMessage());
        }
    }

    private void makeHardLink(Path root, Path target, String linkName) throws IOException {
        String ln = linkName;
        while (ln.startsWith("./")) ln = ln.substring(2);
        while (ln.startsWith("/")) ln = ln.substring(1);
        Path src = root.resolve(ln).normalize();
        if (!src.startsWith(root) || !Files.exists(src)) {
            Logs.append(logFile, "skip hardlink without source: " + target + " -> " + linkName);
            return;
        }
        Files.createDirectories(target.getParent());
        Files.deleteIfExists(target);
        try {
            Os.link(src.toString(), target.toString());
        } catch (ErrnoException ex) {
            Files.copy(src, target);
        }
    }

    private static void chmod(Path p, int mode) {
        try {
            Os.chmod(p.toString(), mode);
        } catch (ErrnoException ignored) {
            // права не критичны для чтения; исполняемость проверит запуск
        }
    }

    // ---- утилиты -----------------------------------------------------------------------------

    /** Рекурсивное удаление без перехода по симлинкам. */
    static void deleteTree(File f) {
        if (f == null || !Files.exists(f.toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS)) return;
        try {
            Files.walkFileTree(f.toPath(), new SimpleFileVisitor<Path>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                    Files.delete(file);
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult postVisitDirectory(Path dir, IOException exc) throws IOException {
                    Files.delete(dir);
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException ignored) {
            // остатки уберёт следующая установка
        }
    }

    private static int readFully(InputStream in, byte[] b) throws IOException {
        int n = 0;
        while (n < b.length) {
            int r = in.read(b, n, b.length - n);
            if (r < 0) break;
            n += r;
        }
        return n;
    }

    private static byte[] readAll(InputStream in, int max) throws IOException {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int r;
        while ((r = in.read(buf)) > 0 && out.size() < max) out.write(buf, 0, r);
        return out.toByteArray();
    }

    private String displayName(Uri uri) {
        try (Cursor c = ctx.getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (i >= 0) return c.getString(i);
            }
        } catch (RuntimeException ignored) {
            // ниже вернём последний сегмент
        }
        String s = uri.getLastPathSegment();
        return s != null ? s : "file";
    }

    private long size(Uri uri) {
        try (Cursor c = ctx.getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int i = c.getColumnIndex(OpenableColumns.SIZE);
                if (i >= 0 && !c.isNull(i)) return c.getLong(i);
            }
        } catch (RuntimeException ignored) {
            // размер неизвестен: прогресс будет без процентов
        }
        return -1;
    }

    private void progress(long delta) {
        readBytes += delta;
        long now = System.currentTimeMillis();
        if (now - lastUiMs < 250) return;
        lastUiMs = now;
        final int percent = totalBytes > 0 ? (int) Math.min(99, readBytes * 100 / totalBytes) : -1;
        final String text = label + (percent < 0 ? "  " + (readBytes >> 20) + " MB" : "");
        ui.post(() -> listener.onProgress(text, percent));
    }

    /** Считает байты исходного файла для прогресса. */
    private final class CountingStream extends FilterInputStream {
        CountingStream(InputStream in) { super(in); }

        @Override
        public int read() throws IOException {
            int b = super.read();
            if (b >= 0) progress(1);
            return b;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            int n = super.read(b, off, len);
            if (n > 0) progress(n);
            return n;
        }
    }

    /** Не даёт вложенным потокам закрыть внешний ZipInputStream. */
    private static final class NoClose extends FilterInputStream {
        NoClose(InputStream in) { super(in); }

        @Override
        public void close() {
            // намеренно пусто
        }
    }
}
