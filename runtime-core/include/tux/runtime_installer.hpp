#pragma once

#include <filesystem>
#include <functional>
#include <string>

namespace tux::runtime {

struct InstallResult {
    bool success = false;
    std::string message;
    std::filesystem::path installedPath;
};

class RuntimeInstaller {
public:
    using Validator = std::function<bool(const std::filesystem::path&, std::string&)>;

    // Installs a prepared component directory transactionally.
    // The validator should verify the component manifest and cryptographic hashes.
    // Relative symlinks that stay inside the payload are preserved (rootfs needs them);
    // absolute symlinks and links leaving the payload are rejected.
    static InstallResult installDirectory(
        const std::filesystem::path& sourceDirectory,
        const std::filesystem::path& runtimeRoot,
        const std::string& componentId,
        const Validator& validator);
};

} // namespace tux::runtime
