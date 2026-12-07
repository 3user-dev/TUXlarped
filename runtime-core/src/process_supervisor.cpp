#include "tux/process_supervisor.hpp"

#include <cerrno>
#include <cstring>
#include <vector>
#include <unistd.h>
#include <sys/wait.h>

extern char** environ;

namespace tux::runtime {

ProcessResult ProcessSupervisor::start(const LaunchPlan& plan) {
    ProcessResult result;
    if (plan.executable.empty() || plan.arguments.empty()) {
        result.error = "Launch plan is incomplete";
        return result;
    }
    if (access(plan.executable.c_str(), X_OK) != 0) {
        result.error = "Box64 is not executable: " + plan.executable + " (" + std::strerror(errno) + ")";
        return result;
    }

    pid_t child = fork();
    if (child < 0) {
        result.error = std::string("fork failed: ") + std::strerror(errno);
        return result;
    }
    if (child == 0) {
        if (!plan.workingDirectory.empty())
            (void)chdir(plan.workingDirectory.c_str());

        std::vector<std::string> envStrings;
        envStrings.reserve(plan.environment.size());
        for (const auto& item : plan.environment)
            envStrings.push_back(item.first + "=" + item.second);

        std::vector<char*> argv;
        argv.reserve(plan.arguments.size() + 1);
        for (const auto& arg : plan.arguments)
            argv.push_back(const_cast<char*>(arg.c_str()));
        argv.push_back(nullptr);

        std::vector<char*> envp;
        envp.reserve(envStrings.size() + 1);
        for (auto& item : envStrings)
            envp.push_back(item.data());
        envp.push_back(nullptr);

        execve(plan.executable.c_str(), argv.data(), envp.data());
        _exit(127);
    }
    result.pid = child;
    result.started = true;
    return result;
}

ProcessResult ProcessSupervisor::wait(pid_t pid) {
    ProcessResult r;
    if (pid <= 0) {
        r.error = "Invalid child PID";
        return r;
    }
    int status = 0;
    if (waitpid(pid, &status, 0) < 0) {
        r.error = std::string("waitpid failed: ") + std::strerror(errno);
        return r;
    }
    r.started = true;
    r.pid = pid;
    if (WIFEXITED(status)) r.exitCode = WEXITSTATUS(status);
    else if (WIFSIGNALED(status)) r.exitCode = 128 + WTERMSIG(status);
    return r;
}

} // namespace tux::runtime
