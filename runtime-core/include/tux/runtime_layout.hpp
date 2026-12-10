#pragma once

#include <filesystem>

namespace tux::runtime {

// Раскладка совпадает с тем, что делает Android-приложение (app/.../RuntimeDirs.java):
//
//   <filesDir>/tux/
//     box64/box64                          Box64 (Android ARM64)
//     rootfs/                              Debian amd64 glibc rootfs
//       opt/tux-wine/bin/wine              Wine x86_64 (запускается через Box64)
//       usr/share/X11/xkb/                 данные клавиатуры для X-сервера
//     prefix/                              Wine prefix для Hatred
//     dxvk/x64/*.dll                       DXVK (Windows x64)
//     turnip/lib/arm64-v8a/*.so            Mesa Turnip (опционально)
//     home/, tmp/, logs/
struct RuntimeLayout {
    std::filesystem::path root;
    std::filesystem::path box64Component;
    std::filesystem::path box64;
    std::filesystem::path guestRoot;
    std::filesystem::path wineRoot;
    std::filesystem::path wine;
    std::filesystem::path wineServer;
    std::filesystem::path xkb;
    std::filesystem::path prefix;
    std::filesystem::path dxvk;
    std::filesystem::path turnip;
    std::filesystem::path home;
    std::filesystem::path tmp;
    std::filesystem::path logs;

    static RuntimeLayout under(const std::filesystem::path& appFilesDir);
};

} // namespace tux::runtime
