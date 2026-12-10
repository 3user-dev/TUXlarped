#include "tux/runtime_validator.hpp"
#include <filesystem>

namespace tux::runtime {
namespace fs = std::filesystem;

namespace {
void requireFile(const fs::path& p, const char* label, ValidationReport& report) {
    std::error_code ec;
    if (!fs::is_regular_file(p, ec))
        report.errors.emplace_back(std::string("Missing ") + label + ": " + p.string());
}
void requireDir(const fs::path& p, const char* label, ValidationReport& report) {
    std::error_code ec;
    if (!fs::is_directory(p, ec))
        report.errors.emplace_back(std::string("Missing ") + label + ": " + p.string());
}
} // namespace

ValidationReport RuntimeValidator::validate(const RuntimeLayout& p) {
    ValidationReport r;
    // Hatred is a Win64 title: Box64, the guest rootfs and Wine are mandatory.
    requireFile(p.box64, "Box64 executable", r);
    requireDir(p.guestRoot, "guest rootfs", r);
    requireFile(p.wine, "Wine executable", r);
    requireDir(p.xkb, "X keyboard data (rootfs must include xkb-data)", r);

    std::error_code ec;
    if (!fs::is_directory(p.prefix, ec))
        r.warnings.emplace_back("Wine prefix does not exist yet; it is created on first launch.");
    if (!fs::is_directory(p.dxvk, ec))
        r.warnings.emplace_back("DXVK directory is absent; D3D11 translation is not configured.");
    if (!fs::is_directory(p.turnip, ec))
        r.warnings.emplace_back("Turnip directory is absent; the system Vulkan driver would be used.");
    r.ready = r.errors.empty();
    return r;
}

} // namespace tux::runtime
