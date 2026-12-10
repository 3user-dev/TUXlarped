#include "tux/launch_plan.hpp"

#include <algorithm>
#include <cctype>
#include <stdexcept>

namespace tux::runtime {
namespace fs = std::filesystem;

namespace {

std::string lower(std::string s) {
    std::transform(s.begin(), s.end(), s.begin(), [](unsigned char c) { return std::tolower(c); });
    return s;
}

// Только существующие каталоги: Box64 не любит несуществующие элементы в путях.
std::string joinExisting(const std::vector<fs::path>& dirs) {
    std::string out;
    std::error_code ec;
    for (const auto& d : dirs) {
        if (!fs::is_directory(d, ec)) continue;
        if (!out.empty()) out += ':';
        out += d.string();
    }
    return out;
}

} // namespace

std::map<std::string, std::string> LaunchPlanBuilder::environment(
    const RuntimeLayout& p, const std::string& display, bool useDxvk) {
    const fs::path root = p.guestRoot;
    std::map<std::string, std::string> e;

    e["HOME"] = p.home.string();
    e["TMPDIR"] = p.tmp.string();
    e["XDG_RUNTIME_DIR"] = p.tmp.string();
    e["PATH"] = "/system/bin:/system/xbin";

    e["BOX64_LD_LIBRARY_PATH"] = joinExisting({
        root / "lib/x86_64-linux-gnu", root / "usr/lib/x86_64-linux-gnu",
        root / "lib64", root / "usr/lib64", p.wineRoot / "lib", p.wineRoot / "lib64"});
    e["BOX64_PATH"] = joinExisting({p.wineRoot / "bin", root / "usr/bin", root / "bin"});
    e["BOX64_LOG"] = "1";
    e["BOX64_NOBANNER"] = "1";
    e["BOX64_DYNAREC_SAFEFLAGS"] = "1";
    e["BOX64_DYNAREC_BIGBLOCK"] = "1";
    e["BOX64_DYNAREC_FASTNAN"] = "1";
    e["BOX64_DYNAREC_FASTROUND"] = "1";
    e["BOX64_DYNAREC_STRONGMEM"] = "0";

    e["WINEPREFIX"] = p.prefix.string();
    e["WINEARCH"] = "win64";
    e["WINESERVER"] = p.wineServer.string();
    e["WINEDEBUG"] = "err+all,fixme-all";
    e["WINEDLLOVERRIDES"] = useDxvk
        ? "mscoree,mshtml,winemenubuilder.exe=d;d3d9,d3d10core,d3d11,dxgi=n"
        : "mscoree,mshtml,winemenubuilder.exe=d";

    e["DXVK_LOG_LEVEL"] = "info";
    e["DXVK_LOG_PATH"] = p.logs.string();
    e["DXVK_STATE_CACHE_PATH"] = p.prefix.string();

    if (!display.empty()) e["DISPLAY"] = display;
    return e;
}

LaunchPlan LaunchPlanBuilder::buildWine(const RuntimeLayout& p, const std::vector<std::string>& wineArgs,
                                        const std::string& display, bool useDxvk) {
    LaunchPlan plan;
    plan.executable = p.box64.string();
    plan.arguments = {p.box64.string(), p.wine.string()};
    plan.arguments.insert(plan.arguments.end(), wineArgs.begin(), wineArgs.end());
    plan.workingDirectory = p.home.string();
    plan.environment = environment(p, display, useDxvk);
    plan.logFile = (p.logs / "wine.log").string();
    return plan;
}

LaunchPlan LaunchPlanBuilder::build(const RuntimeLayout& p, const HatredLaunchConfig& c) {
    if (c.executable.empty())
        throw std::invalid_argument("Hatred executable path is empty");

    // Лаунчер запускает только Hatred.
    const std::string name = lower(fs::path(c.executable).filename().string());
    if (name != "hatred.exe" && name != "hatred-win64-shipping.exe")
        throw std::invalid_argument("Not a Hatred executable: " + c.executable);

    std::vector<std::string> wineArgs{c.executable};
    wineArgs.insert(wineArgs.end(), c.arguments.begin(), c.arguments.end());

    LaunchPlan plan = buildWine(p, wineArgs, c.display, c.useDxvk);
    plan.workingDirectory = fs::path(c.executable).parent_path().string();
    plan.logFile = (p.logs / "game.log").string();
    return plan;
}

} // namespace tux::runtime
