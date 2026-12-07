#pragma once

#include <filesystem>

namespace tux::runtime {

struct RuntimeLayout {
    std::filesystem::path root;
    std::filesystem::path manifest;
    std::filesystem::path box64Component;
    std::filesystem::path box64;
    std::filesystem::path wine;
    std::filesystem::path wineWrapper;
    std::filesystem::path guestRoot;
    std::filesystem::path wineServer;
    std::filesystem::path prefix;
    std::filesystem::path dxvk;
    std::filesystem::path turnip;
    std::filesystem::path logs;

    static RuntimeLayout under(const std::filesystem::path& appFilesDir);
};

} // namespace tux::runtime
