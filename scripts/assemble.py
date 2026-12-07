#!/usr/bin/env python3
"""
Собирает проект TUXlarped из:
  1) движка Winlator (клон brunodev85/winlator-app на зафиксированном коммите),
  2) нашего кода из overlay/,
  3) ваших компонентов из components/*.7z.

Использование:  python3 scripts/assemble.py <папка_с_движком> [<папка_с_репозиторием>]
Любая не найденная точка патча = ошибка сборки (так мы сразу видим, что движок изменился).
"""
import os
import re
import shutil
import subprocess
import sys
import tempfile

ENGINE = os.path.abspath(sys.argv[1])
REPO = os.path.abspath(sys.argv[2]) if len(sys.argv) > 2 else os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MAIN = os.path.join(ENGINE, "app", "src", "main")
OVERLAY = os.path.join(REPO, "overlay")
COMPONENTS = os.path.join(REPO, "components")
TYPES = ("box64", "turnip", "dxvk", "vkd3d", "wined3d")


def fail(msg):
    print("ERROR: " + msg, file=sys.stderr)
    sys.exit(1)


def patch_once(path, old, new, regex=False):
    with open(path, encoding="utf-8") as f:
        src = f.read()
    if regex:
        found = re.findall(old, src, flags=re.S)
        if len(found) != 1:
            fail("patch anchor (regex) matched %d times in %s: %s" % (len(found), path, old[:60]))
        src = re.sub(old, lambda m: new, src, count=1, flags=re.S)
    else:
        if src.count(old) != 1:
            fail("patch anchor found %d times in %s: %r" % (src.count(old), path, old[:60]))
        src = src.replace(old, new)
    with open(path, "w", encoding="utf-8") as f:
        f.write(src)


def copy_overlay():
    for root, _dirs, files in os.walk(OVERLAY):
        rel = os.path.relpath(root, OVERLAY)
        for name in files:
            src = os.path.join(root, name)
            dst = os.path.join(MAIN, rel, name)
            os.makedirs(os.path.dirname(dst), exist_ok=True)
            shutil.copyfile(src, dst)
    print("overlay copied")


def patch_engine():
    act = os.path.join(MAIN, "java", "com", "winlator", "XServerDisplayActivity.java")

    # 1) наше управление поверх X-сервера
    patch_once(
        act,
        "        rootView.addView(inputControlsView);\n",
        "        rootView.addView(inputControlsView);\n"
        "        com.tuxlarped.TuxGameHooks.attach(this, rootView, xServer, touchpadView, xServerView);\n",
    )

    # 2) кнопка Back -> наше меню паузы вместо бокового меню Winlator
    patch_once(
        act,
        r"    @Override\n    public void onBackPressed\(\) \{.*?\n    \}\n",
        "    @Override\n    public void onBackPressed() {\n"
        "        if (environment != null) com.tuxlarped.TuxGameHooks.onBackPressed(this);\n"
        "    }\n\n"
        "    public void tuxExit() {\n        exit();\n    }\n",
        regex=True,
    )

    # 3) жест "4 пальца" -> тоже наше меню
    patch_once(
        act,
        "        touchpadView.setFourFingersTapCallback(() -> {\n"
        "            if (!drawerLayout.isDrawerOpen(GravityCompat.START)) drawerLayout.openDrawer(GravityCompat.START);\n"
        "        });\n",
        "        touchpadView.setFourFingersTapCallback(() -> com.tuxlarped.TuxGameHooks.onBackPressed(this));\n",
    )

    # 4) память для Gradle (R8 + нативка)
    props = os.path.join(ENGINE, "gradle.properties")
    with open(props, "a", encoding="utf-8") as f:
        f.write("\norg.gradle.jvmargs=-Xmx4g -Dfile.encoding=UTF-8\n")
    print("engine patched")


def rebrand():
    """Убирает слово Winlator из всего, что видит пользователь (уведомления, папки, строки)."""
    import glob
    for f in glob.glob(os.path.join(MAIN, "res", "values*", "strings.xml")):
        with open(f, encoding="utf-8") as fh:
            t = fh.read()
        t2 = t.replace("Winlator", "TUXlarped")
        if t2 != t:
            with open(f, "w", encoding="utf-8") as fh:
                fh.write(t2)
    java = os.path.join(MAIN, "java", "com", "winlator")
    for rel in ("services/NotificationUtils.java", "services/ForegroundService.java",
                "widget/LogView.java", "inputcontrols/InputControlsManager.java"):
        f = os.path.join(java, rel)
        with open(f, encoding="utf-8") as fh:
            t = fh.read()
        t2 = t.replace('"Winlator', '"TUXlarped').replace('Winlator is running', 'TUXlarped is running')
        with open(f, "w", encoding="utf-8") as fh:
            fh.write(t2)
    print("rebranded")


def rename_package():
    """applicationId com.winlator -> id.tuxlarped (той же длины) + замена зашитых путей."""
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    import patch_paths

    patch_once(os.path.join(ENGINE, "app", "build.gradle"), "applicationId 'com.winlator'", "applicationId 'id.tuxlarped'")
    patch_once(os.path.join(MAIN, "java", "com", "winlator", "core", "AppUtils.java"),
               '"/data/data/com.winlator/storage"', '"/data/data/id.tuxlarped/storage"')
    for rel in ("gladiorenderer/include/gladio.h", "vortekrenderer/include/vortek.h", "winlator/include/winlator.h"):
        patch_once_text(os.path.join(MAIN, "cpp", rel))

    n = patch_paths.patch_tree(MAIN)
    if n == 0:
        fail("no binary files were patched, rename_package did nothing")
    print("package renamed, patched entries:", n)


def patch_once_text(path):
    with open(path, encoding="utf-8") as f:
        t = f.read()
    if "/data/data/com.winlator" not in t:
        fail("no path to patch in " + path)
    with open(path, "w", encoding="utf-8") as f:
        f.write(t.replace("/data/data/com.winlator", "/data/data/id.tuxlarped"))


def import_components():
    dst_root = os.path.join(MAIN, "assets", "tux_components")
    shutil.rmtree(dst_root, ignore_errors=True)
    os.makedirs(dst_root, exist_ok=True)

    archives = []
    if os.path.isdir(COMPONENTS):
        archives = sorted(os.path.join(COMPONENTS, n) for n in os.listdir(COMPONENTS) if n.lower().endswith(".7z"))
    if not archives:
        print("WARNING: components/*.7z not found, only built-in engine components will be used")
        return

    sevenzip = shutil.which("7z") or shutil.which("7zz") or shutil.which("7za")
    if not sevenzip:
        fail("7z is not installed (apt-get install p7zip-full)")

    count = 0
    with tempfile.TemporaryDirectory() as tmp:
        for i, archive in enumerate(archives):
            out = os.path.join(tmp, str(i))
            os.makedirs(out)
            subprocess.run([sevenzip, "x", "-y", "-o" + out, archive], check=True, stdout=subprocess.DEVNULL)
            for root, _dirs, files in os.walk(out):
                for name in files:
                    if not name.endswith(".tzst"):
                        continue
                    ctype = name.split("-", 1)[0].lower()
                    if ctype not in TYPES:
                        print("skip unknown component:", name)
                        continue
                    dst = os.path.join(dst_root, ctype)
                    os.makedirs(dst, exist_ok=True)
                    shutil.copyfile(os.path.join(root, name), os.path.join(dst, name))
                    count += 1
    print("components imported: %d" % count)


if __name__ == "__main__":
    if not os.path.isdir(MAIN):
        fail("engine not found at " + MAIN)
    copy_overlay()
    patch_engine()
    rebrand()
    import_components()
    rename_package()
    print("assemble done")
