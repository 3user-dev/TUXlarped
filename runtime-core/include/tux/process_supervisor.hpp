#pragma once

#include "tux/launch_plan.hpp"
#include <sys/types.h>

namespace tux::runtime {

struct ProcessResult {
    pid_t pid = -1;
    int exitCode = -1;
    bool started = false;
    std::string error;
};

class ProcessSupervisor {
public:
    // Starts Box64 -> Wine -> Hatred. Does not wait; caller owns the returned PID.
    static ProcessResult start(const LaunchPlan& plan);
    static ProcessResult wait(pid_t pid);
};

} // namespace tux::runtime
