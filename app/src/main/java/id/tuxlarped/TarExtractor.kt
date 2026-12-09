package id.tuxlarped

import android.system.Os
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream

/** Minimal streaming tar reader: regular files, directories, symlinks, hardlinks (copied), GNU long names, pax paths. */
object TarExtractor {

    fun extract(input: InputStream, dest: File) {
        dest.mkdirs()
        val header = ByteArray(512)
        val buf = ByteArray(64 * 1024)
        var longName: String? = null
        var longLink: String? = null
        var paxPath: String? = null
        var paxLink: String? = null

        while (true) {
            if (!readFully(input, header, 512)) break
            if (header.all { it == 0.toByte() }) break

            val nameField = cstr(header, 0, 100)
            val mode = parseNumber(header, 100, 8).toInt()
            val size = parseNumber(header, 124, 12)
            val type = header[156].toInt().toChar()
            val linkField = cstr(header, 157, 100)
            val magic = cstr(header, 257, 6)
            val prefix = if (magic.startsWith("ustar")) cstr(header, 345, 155) else ""
            val baseName = if (prefix.isNotEmpty()) "$prefix/$nameField" else nameField

            when (type) {
                'L' -> { longName = readText(input, size); skipPadding(input, size); continue }
                'K' -> { longLink = readText(input, size); skipPadding(input, size); continue }
                'x' -> {
                    val text = readText(input, size)
                    skipPadding(input, size)
                    for (line in text.split("\n")) {
                        val sp = line.indexOf(' ')
                        val eq = line.indexOf('=')
                        if (sp < 0 || eq < sp) continue
                        val key = line.substring(sp + 1, eq)
                        val value = line.substring(eq + 1)
                        if (key == "path") paxPath = value
                        if (key == "linkpath") paxLink = value
                    }
                    continue
                }
                'g' -> { skip(input, size); skipPadding(input, size); continue }
            }

            val name = (paxPath ?: longName ?: baseName).trimStart('/').removePrefix("./")
            val link = paxLink ?: longLink ?: linkField
            longName = null; longLink = null; paxPath = null; paxLink = null

            if (name.isEmpty() || name == ".") {
                skip(input, size); skipPadding(input, size)
                continue
            }
            val target = File(dest, name)
            if (name.split('/').any { it == ".." }) throw IOException("Unsafe path in archive: $name")

            when (type) {
                '5' -> {
                    target.mkdirs()
                    chmodSafe(target, mode or 448)
                }
                '2' -> {
                    target.parentFile?.mkdirs()
                    target.delete()
                    Os.symlink(link, target.path)
                }
                '1' -> {
                    target.parentFile?.mkdirs()
                    val src = File(dest, link.trimStart('/').removePrefix("./"))
                    if (src.exists()) src.copyTo(target, overwrite = true)
                    chmodSafe(target, mode or 384)
                }
                '0', '\u0000', '7' -> {
                    target.parentFile?.mkdirs()
                    target.delete()
                    FileOutputStream(target).use { out ->
                        var left = size
                        while (left > 0) {
                            val n = input.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
                            if (n < 0) throw IOException("Unexpected end of archive in $name")
                            out.write(buf, 0, n)
                            left -= n
                        }
                    }
                    skipPadding(input, size)
                    chmodSafe(target, mode or 384)
                    continue
                }
                else -> { /* devices, fifos: skip */ }
            }
            skip(input, size)
            skipPadding(input, size)
        }
    }

    private fun chmodSafe(f: File, mode: Int) {
        try { Os.chmod(f.path, mode and 4095) } catch (_: Exception) {}
    }

    private fun cstr(b: ByteArray, off: Int, len: Int): String {
        var end = off
        while (end < off + len && b[end].toInt() != 0) end++
        return String(b, off, end - off, Charsets.UTF_8)
    }

    private fun parseNumber(b: ByteArray, off: Int, len: Int): Long {
        if ((b[off].toInt() and 0x80) != 0) {
            var v = 0L
            for (i in 1 until len) v = (v shl 8) or (b[off + i].toLong() and 0xff)
            return v
        }
        var v = 0L
        for (i in off until off + len) {
            val c = b[i].toInt()
            if (c in 48..55) v = v * 8 + (c - 48)
            else if (v != 0L || c == 0) { if (c == 0 || c == 32) break }
        }
        return v
    }

    private fun readFully(input: InputStream, b: ByteArray, len: Int): Boolean {
        var got = 0
        while (got < len) {
            val n = input.read(b, got, len - got)
            if (n < 0) {
                if (got == 0) return false
                throw IOException("Truncated tar header")
            }
            got += n
        }
        return true
    }

    private fun readText(input: InputStream, size: Long): String {
        val data = ByteArray(size.toInt())
        var got = 0
        while (got < data.size) {
            val n = input.read(data, got, data.size - got)
            if (n < 0) throw IOException("Truncated tar record")
            got += n
        }
        return String(data, Charsets.UTF_8).trimEnd('\u0000', '\n')
    }

    private fun skip(input: InputStream, count: Long) {
        var left = count
        while (left > 0) {
            val n = input.skip(left)
            if (n > 0) {
                left -= n
            } else {
                if (input.read() < 0) throw IOException("Truncated tar data")
                left--
            }
        }
    }

    private fun skipPadding(input: InputStream, size: Long) {
        val rem = (size % 512).toInt()
        if (rem != 0) skip(input, (512 - rem).toLong())
    }
}
