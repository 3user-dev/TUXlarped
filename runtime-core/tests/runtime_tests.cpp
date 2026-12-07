#include "tux/launch_plan.hpp"
#include "tux/runtime_layout.hpp"
#include "tux/runtime_validator.hpp"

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

    std::filesystem::remove_all(temp);
    std::cout << "TUX Runtime Core tests passed\n";
    return 0;
}
