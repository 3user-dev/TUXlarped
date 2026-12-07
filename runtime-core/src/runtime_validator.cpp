#include "tux/runtime_validator.hpp"
#include <filesystem>

namespace tux::runtime {
namespace {
void requireExecutable(const std::filesystem::path& p, const char* label,
                       ValidationReport& report) {
    std::error_code ec;
    if (!std::filesystem::is_regular_file(p, ec)) {
        report.errors.emplace_back(std::string("Missing ") + label + ": " + p.string());
        return;
    }
    // X_OK is checked by access() in the Android/Linux process layer; regular-file
    // validation remains portable for host tests and package inspection.
}
}

ValidationReport RuntimeValidator::validate(const RuntimeLayout& p) {
    ValidationReport r;
    if (!std::filesystem::is_regular_file(p.manifest))
        r.errors.emplace_back("Missing runtime manifest: " + p.manifest.string());
    requireExecutable(p.box64, "Box64 executable", r);
    requireExecutable(p.wine, "Wine executable", r);
    if (!std::filesystem::is_directory(p.prefix))
        r.errors.emplace_back("Missing Hatred Wine prefix: " + p.prefix.string());
    if (!std::filesystem::is_directory(p.dxvk))
        r.warnings.emplace_back("DXVK directory is absent; D3D11 translation is not configured.");
    if (!std::filesystem::is_directory(p.turnip))
        r.warnings.emplace_back("Turnip directory is absent; system Vulkan driver will be used.");
    r.ready = r.errors.empty();
    return r;
}

} // namespace tux::runtime
