package id.tuxlarped

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.system.Os
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Collections
import java.util.zip.GZIPInputStream

/** Downloads the TUXlarped runtime on first launch and runs Box64/Wine from inside the app. */
object RuntimeManager {
    const val BASE_URL = "https://github.com/3user-dev/TUXlarped/releases/download/runtime-v1/"
    private const val APP_ID = "id.tuxlarped"

    @Volatile var running = false
        private set
    @Volatile var statusText = ""
        private set
    @Volatile var percent = 0
        private set
    var listener: (() -> Unit)? = null

    private val ui = Handler(Looper.getMainLooper())

    class Paths(ctx: Context) {
        val root = File(ctx.filesDir, "tux-runtime")
        val glibc = File(root, "glibc")
        val rootfs = File(root, "rootfs")
        val gpu = File(root, "gpu")
        val dxvk = File(root, "dxvk")
        val marker = File(root, ".tux-installed")
        val data = File(ctx.filesDir, "tux-data")
        val prefix = File(data, "prefix")
        val home = File(data, "home")
        val tmp = File(ctx.cacheDir, "tux-tmp")
        val downloads = File(ctx.cacheDir, "runtime-dl")
        val box64 = File(glibc, "bin/box64")
        val wine = File(rootfs, "opt/tuxlarped/wine/bin/wine")
    }

    fun isInstalled(ctx: Context) = Paths(ctx).marker.exists()

    private fun report(text: String, pct: Int) {
        statusText = text
        percent = pct
        ui.post { listener?.invoke() }
    }

    // ---------- install ----------

    fun install(ctx: Context) {
        if (running) return
        running = true
        val app = ctx.applicationContext
        Thread {
            try {
                doInstall(app)
                report("RUNTIME READY", 100)
            } catch (e: Exception) {
                report("INSTALL FAILED: ${e.message}", 0)
            } finally {
                running = false
                ui.post { listener?.invoke() }
            }
        }.also { it.name = "tux-runtime-install"; it.start() }
    }

    private fun doInstall(ctx: Context) {
        val p = Paths(ctx)
        p.downloads.mkdirs()
        report("Fetching manifest...", 0)
        val manifest = JSONObject(String(httpGetBytes(BASE_URL + "runtime-manifest.json"), Charsets.UTF_8))
        val parts = manifest.getJSONArray("parts")
        var totalBytes = 0L
        for (i in 0 until parts.length()) totalBytes += parts.getJSONObject(i).getLong("size")

        val files = ArrayList<File>()
        var doneBytes = 0L
        for (i in 0 until parts.length()) {
            val part = parts.getJSONObject(i)
            val name = part.getString("name")
            val size = part.getLong("size")
            val sha = part.getString("sha256")
            val file = File(p.downloads, name)
            files.add(file)
            val verified = File(p.downloads, "$name.ok")
            if (!(verified.exists() && file.length() == size)) {
                download(BASE_URL + name, file, size) { got ->
                    val pct = ((doneBytes + got) * 70L / totalBytes).toInt()
                    report("Downloading ${i + 1}/${parts.length()}: ${(doneBytes + got) / 1048576} / ${totalBytes / 1048576} MB", pct)
                }
                report("Verifying ${i + 1}/${parts.length()}...", (doneBytes * 70L / totalBytes).toInt())
                if (!sha256(file).equals(sha, ignoreCase = true)) {
                    file.delete()
                    throw IOException("Checksum mismatch in $name, press INSTALL again")
                }
                verified.writeText("ok")
            }
            doneBytes += size
        }

        report("Preparing...", 70)
        val tmpRoot = File(ctx.filesDir, "tux-runtime.tmp")
        rmrf(tmpRoot)
        rmrf(p.root)
        val streams = Collections.enumeration(files.map { FileInputStream(it) as InputStream })
        val counting = CountingInputStream(BufferedInputStream(java.io.SequenceInputStream(streams), 256 * 1024))
        val gz = GZIPInputStream(counting, 256 * 1024)
        val progressThread = Thread {
            try {
                while (!Thread.currentThread().isInterrupted) {
                    val pct = 70 + (counting.count * 29L / totalBytes).toInt()
                    report("Extracting: ${counting.count / 1048576} / ${totalBytes / 1048576} MB", pct.coerceAtMost(99))
                    Thread.sleep(700)
                }
            } catch (_: InterruptedException) {
            }
        }
        progressThread.start()
        try {
            TarExtractor.extract(gz, tmpRoot)
        } finally {
            progressThread.interrupt()
            gz.close()
        }
        if (!tmpRoot.renameTo(p.root)) throw IOException("Cannot move runtime into place")
        p.marker.writeText(manifest.optString("version", "1"))
        for (f in files) {
            f.delete()
            File(f.path + ".ok").delete()
        }
    }

    private class CountingInputStream(input: InputStream) : FilterInputStream(input) {
        @Volatile var count = 0L
        override fun read(): Int {
            val b = super.read()
            if (b >= 0) count++
            return b
        }
        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val n = super.read(b, off, len)
            if (n > 0) count += n
            return n
        }
    }

    private fun httpGetBytes(url: String): ByteArray {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 30000
        c.instanceFollowRedirects = true
        if (c.responseCode != 200) throw IOException("HTTP ${c.responseCode} for $url")
        return c.inputStream.use { it.readBytes() }
    }

    private fun download(url: String, dest: File, expected: Long, onProgress: (Long) -> Unit) {
        var attempt = 0
        while (true) {
            try {
                val have = if (dest.exists()) dest.length() else 0L
                if (have == expected) return
                if (have > expected) dest.delete()
                val start = if (dest.exists()) dest.length() else 0L
                val c = URL(url).openConnection() as HttpURLConnection
                c.connectTimeout = 15000
                c.readTimeout = 30000
                c.instanceFollowRedirects = true
                if (start > 0) c.setRequestProperty("Range", "bytes=$start-")
                val code = c.responseCode
                if (code != 200 && code != 206) throw IOException("HTTP $code")
                val append = code == 206 && start > 0
                RandomAccessFile(dest, "rw").use { raf ->
                    if (append) raf.seek(start) else raf.setLength(0)
                    var got = if (append) start else 0L
                    val buf = ByteArray(256 * 1024)
                    c.inputStream.use { ins ->
                        while (true) {
                            val n = ins.read(buf)
                            if (n < 0) break
                            raf.write(buf, 0, n)
                            got += n
                            onProgress(got)
                        }
                    }
                }
                if (dest.length() != expected) throw IOException("Incomplete download")
                return
            } catch (e: IOException) {
                attempt++
                if (attempt >= 6) throw e
                Thread.sleep(2000L * attempt)
            }
        }
    }

    private fun sha256(f: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        FileInputStream(f).use { ins ->
            val buf = ByteArray(1024 * 1024)
            while (true) {
                val n = ins.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun rmrf(f: File) {
        if (!f.exists() && !isSymlink(f)) return
        try {
            ProcessBuilder("rm", "-rf", f.path).start().waitFor()
        } catch (_: Exception) {
            f.deleteRecursively()
        }
    }

    private fun isSymlink(f: File) = try {
        android.system.Os.lstat(f.path); true
    } catch (_: Exception) {
        false
    }

    // ---------- run ----------

    fun buildEnv(ctx: Context): Map<String, String> {
        val p = Paths(ctx)
        p.prefix.mkdirs(); p.home.mkdirs(); p.tmp.mkdirs()
        val r = p.rootfs.path
        val icd = File(p.root, "turnip_icd.json")
        val gpuLib = File(p.gpu, "lib")
        icd.writeText(
            "{\"file_format_version\":\"1.0.0\",\"ICD\":{\"library_path\":\"${gpuLib.path}/libvulkan_freedreno.so\",\"api_version\":\"1.3.0\"}}"
        )
        return linkedMapOf(
            "LD_LIBRARY_PATH" to "${gpuLib.path}:${File(p.glibc, "lib").path}",
            "BOX64_LD_LIBRARY_PATH" to "$r/lib/x86_64-linux-gnu:$r/usr/lib/x86_64-linux-gnu:$r/lib64:$r/usr/lib64:$r/opt/tuxlarped/wine/lib:${File(p.glibc, "lib/box64-x86_64-linux-gnu").path}",
            "BOX64_PATH" to "$r/opt/tuxlarped/wine/bin:$r/usr/bin:$r/bin",
            "BOX64_LOG" to "0",
            "WINEPREFIX" to p.prefix.path,
            "HOME" to p.home.path,
            "TMPDIR" to p.tmp.path,
            "WINEDEBUG" to "-all",
            "WINEDLLOVERRIDES" to "mscoree,mshtml=;d3d9,d3d10core,d3d11,dxgi=n",
            "VK_ICD_FILENAMES" to icd.path,
            "VK_DRIVER_FILES" to icd.path,
            "MESA_VK_WSI_DEBUG" to "sw",
            "TU_DEBUG" to "noconform"
        )
    }

    /** Runs box64 + wine with the given arguments, returns combined output (last ~200 lines) and exit code. */
    fun runWine(ctx: Context, args: List<String>, timeoutSec: Long = 120, extraEnv: Map<String, String> = emptyMap()): Pair<Int, String> {
        val p = Paths(ctx)
        if (!p.marker.exists()) return Pair(-1, "Runtime is not installed.")
        if (!p.box64.exists()) return Pair(-1, "Missing ${p.box64.path}")
        fixExec(p)
        val env0 = buildEnv(ctx) + extraEnv
        val libPath = env0["LD_LIBRARY_PATH"] ?: ""

        fun builder(viaLoader: Boolean): ProcessBuilder {
            val cmd = ArrayList<String>()
            if (viaLoader) {
                cmd.add(File(p.glibc, "lib/ld-linux-aarch64.so.1").path)
                cmd.add("--library-path")
                cmd.add(libPath)
            }
            cmd.add(p.box64.path)
            cmd.add(p.wine.path)
            cmd.addAll(args)
            val pb = ProcessBuilder(cmd)
            pb.redirectErrorStream(true)
            pb.directory(p.home)
            val env = pb.environment()
            env.remove("LD_PRELOAD")
            env.putAll(env0)
            return pb
        }

        var started: Process? = null
        var firstError = ""
        try {
            started = builder(false).start()
        } catch (e: Exception) {
            firstError = e.message ?: ""
        }
        if (started == null) {
            try {
                started = builder(true).start()
            } catch (e: Exception) {
                return Pair(-2, "Cannot start runtime.\nDirect start: $firstError\nVia loader: ${e.message}\n\n" + diagnose(ctx))
            }
        }
        val proc: Process = started ?: return Pair(-2, "Cannot start runtime.")
        val lines = ArrayList<String>()
        val reader = Thread {
            try {
                proc.inputStream.bufferedReader().forEachLine { l ->
                    if (!l.contains("fontconfig", ignoreCase = true) &&
                        !l.contains("Error initializing native") &&
                        !l.contains("failed to determine number of CPUs")
                    ) {
                        synchronized(lines) {
                            lines.add(l)
                            if (lines.size > 200) lines.removeAt(0)
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }
        reader.start()
        val finished = proc.waitFor(timeoutSec, java.util.concurrent.TimeUnit.SECONDS)
        if (!finished) proc.destroyForcibly()
        reader.join(2000)
        val text = synchronized(lines) { lines.joinToString("\n") }
        return Pair(if (finished) proc.exitValue() else -3, text)
    }

    private fun fixExec(p: Paths) {
        val dirs = listOf(File(p.glibc, "bin"), File(p.rootfs, "opt/tuxlarped/wine/bin"))
        for (d in dirs) {
            d.listFiles()?.forEach { f ->
                if (f.isFile) try { Os.chmod(f.path, 493) } catch (_: Exception) {}
            }
        }
        File(p.glibc, "lib").listFiles()?.forEach { f ->
            if (f.name.startsWith("ld-")) try { Os.chmod(f.path, 493) } catch (_: Exception) {}
        }
    }

    /** Reads the PT_INTERP string of an ELF64 file (little endian). */
    private fun readInterp(f: File): String? = try {
        RandomAccessFile(f, "r").use { raf ->
            val hdr = ByteArray(64)
            raf.readFully(hdr)
            val h = java.nio.ByteBuffer.wrap(hdr).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            val phoff = h.getLong(32)
            val phentsize = h.getShort(54).toInt() and 0xffff
            val phnum = h.getShort(56).toInt() and 0xffff
            var result: String? = null
            for (i in 0 until phnum) {
                raf.seek(phoff + i.toLong() * phentsize)
                val ph = ByteArray(56)
                raf.readFully(ph)
                val b = java.nio.ByteBuffer.wrap(ph).order(java.nio.ByteOrder.LITTLE_ENDIAN)
                if (b.getInt(0) == 3) {
                    val off = b.getLong(8)
                    val sz = b.getLong(32).toInt()
                    raf.seek(off)
                    val str = ByteArray(sz)
                    raf.readFully(str)
                    result = String(str).trimEnd('\u0000')
                    break
                }
            }
            result
        }
    } catch (e: Exception) {
        "error: ${e.message}"
    }

    private fun tryExec(ctx: Context, cmd: List<String>): String {
        return try {
            val pb = ProcessBuilder(cmd)
            pb.redirectErrorStream(true)
            pb.environment().remove("LD_PRELOAD")
            pb.environment().putAll(buildEnv(ctx))
            val pr = pb.start()
            val done = pr.waitFor(20, java.util.concurrent.TimeUnit.SECONDS)
            if (!done) {
                pr.destroyForcibly()
                "timeout"
            } else {
                "exit=${pr.exitValue()} " + pr.inputStream.bufferedReader().readText().trim().take(160).replace("\n", " | ")
            }
        } catch (e: Exception) {
            "FAIL: ${e.message}"
        }
    }

    /** Tries several ways of starting box64 and reports which ones Android allows. */
    fun execDiagnostics(ctx: Context): String {
        val p = Paths(ctx)
        fixExec(p)
        val sb = StringBuilder()
        sb.append(diagnose(ctx)).append("\n")
        val interp = readInterp(p.box64)
        sb.append("box64 PT_INTERP: ").append(interp).append("\n")
        if (interp != null && !interp.startsWith("error")) {
            val f = File(interp)
            sb.append("  interp exists=${f.exists()} canExec=${f.canExecute()}\n")
        }
        val ld = File(p.glibc, "lib/ld-linux-aarch64.so.1").path
        val libPath = buildEnv(ctx)["LD_LIBRARY_PATH"] ?: ""
        sb.append("\n1) direct box64: ").append(tryExec(ctx, listOf(p.box64.path, "--version"))).append("\n")
        sb.append("2) loader + box64: ").append(tryExec(ctx, listOf(ld, "--library-path", libPath, p.box64.path, "--version"))).append("\n")
        sb.append("3) loader alone: ").append(tryExec(ctx, listOf(ld, "--version"))).append("\n")
        sb.append("4) via sh: ").append(tryExec(ctx, listOf("/system/bin/sh", "-c", "${p.box64.path} --version 2>&1"))).append("\n")
        return sb.toString()
    }

    /** Human-readable report for "cannot execute" problems. */
    fun diagnose(ctx: Context): String {
        val p = Paths(ctx)
        val sb = StringBuilder()
        sb.append("targetSdk=${ctx.applicationInfo.targetSdkVersion}  android=${Build.VERSION.SDK_INT}  ${Build.MANUFACTURER} ${Build.MODEL}\n")
        try {
            sb.append("selinux: ${File("/proc/self/attr/current").readText().trim()}\n")
        } catch (e: Exception) {
            sb.append("selinux: unreadable\n")
        }
        val ld = File(p.glibc, "lib/ld-linux-aarch64.so.1")
        for (f in listOf(p.box64, ld, p.wine)) {
            sb.append(f.path.removePrefix(p.root.path)).append(": exists=").append(f.exists())
                .append(" canExec=").append(f.canExecute())
            try {
                sb.append(" mode=").append(Integer.toOctalString(Os.stat(f.path).st_mode))
            } catch (_: Exception) {
            }
            sb.append("\n")
        }
        try {
            val pr = ProcessBuilder("ls", "-ldZ", p.box64.path, ld.path, p.root.path).redirectErrorStream(true).start()
            sb.append(pr.inputStream.bufferedReader().readText())
            pr.waitFor()
        } catch (_: Exception) {
        }
        return sb.toString()
    }

    /** Creates the Wine prefix on first use and copies DXVK DLLs into it. */
    fun preparePrefix(ctx: Context): String {
        val p = Paths(ctx)
        val marker = File(p.data, ".prefix-ready")
        if (marker.exists()) return "Prefix ready."
        val (code, out) = runWine(ctx, listOf("wineboot", "--init"), 240)
        val sys32 = File(p.prefix, "drive_c/windows/system32")
        if (!sys32.exists()) {
            val (c2, o2) = runWine(ctx, listOf("wineboot", "--init"), 240, mapOf("BOX64_LOG" to "2"))
            val keep = Regex("exec|loader|error|cannot|not found|failed|sig|preload|permission|denied|enoent|eacces|box64path", RegexOption.IGNORE_CASE)
            val tail = o2.lines()
                .filter { keep.containsMatchIn(it) && !it.contains("Using native") && !it.contains("Using emulated") }
                .takeLast(30).joinToString("\n")
            return "Prefix creation failed (exit $code):\n$out\n\n--- Box64 log (exit $c2) ---\n$tail"
        }
        val dll = File(p.dxvk, "x64")
        var copied = 0
        for (name in listOf("d3d9.dll", "d3d10core.dll", "d3d11.dll", "dxgi.dll")) {
            val src = File(dll, name)
            if (src.exists()) {
                src.copyTo(File(sys32, name), overwrite = true)
                copied++
            }
        }
        marker.parentFile?.mkdirs()
        marker.writeText("dxvk=$copied")
        return "Prefix created, DXVK files installed: $copied/4."
    }
}
