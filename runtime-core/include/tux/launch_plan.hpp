#pragma once

#include "tux/runtime_layout.hpp"
#include <map>
#include <string>
#include <vector>

namespace tux::runtime {

struct HatredLaunchConfig {
    std::string executable;
    std::string arguments;
    std::string screenSize = "1280x720";
    bool useDxvk = true;
    bool useTurnip = true;
};

struct LaunchPlan {
    std::string executable;
    std::vector<std::string> arguments;
    std::map<std::string, std::string> environment;
    std::string workingDirectory;
};

class LaunchPlanBuilder {
public:
    static LaunchPlan build(const RuntimeLayout& layout, const HatredLaunchConfig& config);
};

} // namespace tux::runtime
