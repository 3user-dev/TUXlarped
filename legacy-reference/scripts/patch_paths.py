#!/usr/bin/env python3
"""
Переименование пакета com.winlator -> id.tuxlarped внутри бинарных файлов.

В rootfs, Box64, драйверах и т.д. путь /data/data/com.winlator/... зашит прямо в бинарники,
поэтому новый идентификатор обязан иметь ТУ ЖЕ длину (12 символов): так замену можно делать
побайтово, не ломая ELF-файлы, ld.so.cache и строки внутри библиотек.
"""
import io
import os
import shutil
import subprocess
import sys
import tarfile
import tempfile

OLD = b"com.winlator"
NEW = b"id.tuxlarped"
assert len(OLD) == len(NEW)
OLD16 = OLD.decode().encode("utf-16le")
NEW16 = NEW.decode().encode("utf-16le")


def _zstd_decompress(src, dst):
    if shutil.which("zstd"):
        subprocess.run(["zstd", "-d", "-q", "-f", "-o", dst, src], check=True)
    else:  # запасной вариант: Node.js >= 22
        js = "const z=require('zlib'),f=require('fs');f.writeFileSync(process.argv[2],z.zstdDecompressSync(f.readFileSync(process.argv[1])))"
        subprocess.run(["node", "-e", js, src, dst], check=True)


def _zstd_compress(src, dst):
    if shutil.which("zstd"):
        subprocess.run(["zstd", "-12", "-T0", "-q", "-f", "-o", dst, src], check=True)
    else:
        js = ("const z=require('zlib'),f=require('fs');f.writeFileSync(process.argv[2],"
              "z.zstdCompressSync(f.readFileSync(process.argv[1]),{params:{[z.constants.ZSTD_c_compressionLevel]:12}}))")
        subprocess.run(["node", "-e", js, src, dst], check=True)


def _fix(data):
    return data.replace(OLD, NEW).replace(OLD16, NEW16)


def patch_tzst(path):
    """Возвращает число изменённых файлов внутри архива (0 = архив не тронут)."""
    with tempfile.TemporaryDirectory() as tmp:
        raw = os.path.join(tmp, "in.tar")
        out = os.path.join(tmp, "out.tar")
        _zstd_decompress(path, raw)

        with open(raw, "rb") as f:
            blob = f.read()
        found = OLD in blob or OLD16 in blob
        del blob
        if not found:
            return 0

        changed = 0
        with tarfile.open(raw, "r:") as src, tarfile.open(out, "w:", format=tarfile.PAX_FORMAT) as dst:
            for m in src:
                name = m.name.replace(OLD.decode(), NEW.decode())
                link = m.linkname.replace(OLD.decode(), NEW.decode()) if m.linkname else m.linkname
                touched = (name != m.name) or (link != m.linkname)
                m.name = name
                m.linkname = link
                if m.isreg():
                    data = src.extractfile(m).read()
                    fixed = _fix(data)
                    if fixed != data:
                        touched = True
                    dst.addfile(m, io.BytesIO(fixed))
                else:
                    dst.addfile(m)
                changed += 1 if touched else 0

        tmp_out = path + ".new"
        _zstd_compress(out, tmp_out)
        os.replace(tmp_out, path)
        return changed


def patch_plain(path):
    with open(path, "rb") as f:
        data = f.read()
    fixed = _fix(data)
    if fixed != data:
        with open(path, "wb") as f:
            f.write(fixed)
        return True
    return False


def patch_tree(root):
    total = 0
    for base, _dirs, files in os.walk(root):
        for name in files:
            p = os.path.join(base, name)
            if name.endswith(".tzst"):
                n = patch_tzst(p)
                if n:
                    print("  patched %-45s (%d entries)" % (os.path.relpath(p, root), n))
                    total += n
            elif name.endswith(".so"):
                if patch_plain(p):
                    print("  patched", os.path.relpath(p, root))
                    total += 1
    return total


if __name__ == "__main__":
    print("changed:", patch_tree(sys.argv[1]))
