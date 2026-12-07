#include "tux/launch_plan.hpp"
#include "tux/runtime_layout.hpp"
#include "tux/runtime_validator.hpp"
#include "tux/runtime_installer.hpp"
#include "tux/box64_runtime.hpp"
#include "tux/wine_runtime.hpp"

#include <cassert>
#include <filesystem>
#include <fstream>
#include <iostream>

using namespace tux::runtime;

int main() {
    const auto temp = std::filesystem::temp_directory_path() / "tux-runtime-core-test";
    std::filesystem::remove_all(temp);
    std::filesystem::create_directories(temp);

    auto layout = RuntimeLayout::under(temp);
    assert(layout.root == temp / "tux-runtime");
    assert(layout.box64.filename() == "box64");
    assert(layout.wine.filename() == "wine");
    assert(layout.prefix.filename() == "hatred");

    HatredLaunchConfig cfg;
    cfg.executable = "/games/Hatred/Binaries/Win64/Hatred-Win64-Shipping.exe";
    auto plan = LaunchPlanBuilder::build(layout, cfg);
    assert(plan.executable == layout.box64.string());
    assert(plan.arguments.size() == 3);
    assert(plan.arguments[1] == layout.wine.string());
    assert(plan.arguments[2] == cfg.executable);
    assert(plan.environment.at("WINEARCH") == "win64");
    assert(plan.environment.at("TUX_GAME_ID") == "hatred");

    auto report = RuntimeValidator::validate(layout);
    assert(!report.ready);
    assert(!report.errors.empty());

    // Verify ELF header validation for AArch64 Box64 artifact.
    const auto elf = temp / "box64-test";
    {
        unsigned char header[20] = {
            0x7f, 'E', 'L', 'F', 2, 1, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0,
            2, 0, 183, 0
        };
        std::ofstream out(elf, std::ios::binary);
        out.write(reinterpret_cast<const char*>(header), sizeof(header));
    }
    auto elfCheck = Box64Runtime::validateBinary(elf);
    assert(elfCheck.valid);
    assert(elfCheck.elfClass == 2);
    assert(elfCheck.machine == 183);

    const auto wrongElf = temp / "wrong-arch";
    {
        unsigned char header[20] = {
            0x7f, 'E', 'L', 'F', 2, 1, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0,
            2, 0, 62, 0
        };
        std::ofstream out(wrongElf, std::ios::binary);
        out.write(reinterpret_cast<const char*>(header), sizeof(header));
    }
    assert(!Box64Runtime::validateBinary(wrongElf).valid);

    // Wine must be an x86_64 Linux ELF; it is executed through Box64.
    const auto wineElf = temp / "wine64-test";
    {
        unsigned char header[20] = {
            0x7f, 'E', 'L', 'F', 2, 1, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0,
            2, 0, 62, 0
        };
        std::ofstream out(wineElf, std::ios::binary);
        out.write(reinterpret_cast<const char*>(header), sizeof(header));
    }
    auto wineCheck = WineRuntime::validateWine64(wineElf);
    assert(wineCheck.valid);
    assert(wineCheck.machine == 62);
    assert(layout.wine.filename() == "wine64");
    assert(layout.wineWrapper.filename() == "wine");
    assert(layout.guestRoot.filename() == "guest-rootfs");

    // Transactional installer: failed update must preserve active component.
    const auto source = temp / "payload";
    const auto runtimeRoot = temp / "runtime";
    std::filesystem::create_directories(source / "bin");
    {
        std::ofstream payload(source / "bin" / "box64");
        payload << "component-v1";
    }
    auto install = RuntimeInstaller::installDirectory(
        source, runtimeRoot, "box64",
        [](const std::filesystem::path& staged, std::string& error) {
            if (!std::filesystem::is_regular_file(staged / "bin" / "box64")) {
                error = "box64 payload missing";
                return false;
            }
            return true;
        });
    assert(install.success);

    {
        std::ofstream payload(source / "bin" / "box64", std::ios::trunc);
        payload << "invalid-update";
    }
    auto rejected = RuntimeInstaller::installDirectory(
        source, runtimeRoot, "box64",
        [](const std::filesystem::path&, std::string& error) {
            error = "test digest mismatch";
            return false;
        });
    assert(!rejected.success);
    {
        std::ifstream active(runtimeRoot / "box64" / "bin" / "box64");
        std::string value;
        active >> value;
        assert(value == "component-v1");
    }

    std::filesystem::remove_all(temp);
    std::cout << "TUX Runtime Core tests passed\\n";
    return 0;
}
