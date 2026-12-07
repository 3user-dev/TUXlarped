#include "tux/launch_plan.hpp"
#include <stdexcept>

namespace tux::runtime {

LaunchPlan LaunchPlanBuilder::build(const RuntimeLayout& p, const HatredLaunchConfig& c) {
    if (c.executable.empty())
        throw std::invalid_argument("Hatred executable path is empty");

    LaunchPlan plan;
    plan.executable = p.box64.string();
    plan.arguments = {
        p.box64.string(),
        p.wine.string(),
        c.executable
    };
    if (!c.arguments.empty()) plan.arguments.push_back(c.arguments);

    plan.workingDirectory = std::filesystem::path(c.executable).parent_path().string();
    plan.environment = {
        {"WINEPREFIX", p.prefix.string()},
        {"WINEARCH", "win64"},
        {"TUX_RUNTIME_ROOT", p.root.string()},
        {"TUX_GAME_ID", "hatred"},
        {"TUX_SCREEN_SIZE", c.screenSize},
        {"BOX64_LOG", "1"}
    };
    if (c.useDxvk) plan.environment["TUX_DXVK_PATH"] = p.dxvk.string();
    if (c.useTurnip) plan.environment["TUX_TURNIP_PATH"] = p.turnip.string();
    return plan;
}

} // namespace tux::runtime
