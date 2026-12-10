#include "tux/process_supervisor.hpp"

#include <cerrno>
#include <csignal>
#include <cstring>
#include <fcntl.h>
#include <vector>
#include <unistd.h>
#include <sys/wait.h>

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

    // --- подготовка до fork: после него выделять память нельзя ---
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

    const char* cwd = plan.workingDirectory.empty() ? nullptr : plan.workingDirectory.c_str();
    const char* logPath = plan.logFile.empty() ? nullptr : plan.logFile.c_str();
    const char* exe = plan.executable.c_str();

    pid_t child = fork();
    if (child < 0) {
        result.error = std::string("fork failed: ") + std::strerror(errno);
        return result;
    }
    if (child == 0) {
        setpgid(0, 0);   // новая группа процессов: stop() убивает Wine целиком
        if (logPath) {
            int fd = open(logPath, O_WRONLY | O_CREAT | O_APPEND, 0644);
            if (fd >= 0) {
                dup2(fd, STDOUT_FILENO);
                dup2(fd, STDERR_FILENO);
                if (fd > STDERR_FILENO) close(fd);
            }
        }
        if (cwd && chdir(cwd) != 0) _exit(126);   // 126: рабочий каталог недоступен
        execve(exe, argv.data(), envp.data());
        _exit(127);
    }
    // Дублируем setpgid в родителе, иначе stop() сразу после start() может не найти группу.
    setpgid(child, child);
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
    pid_t got;
    do {
        got = waitpid(pid, &status, 0);
    } while (got < 0 && errno == EINTR);
    if (got < 0) {
        r.error = std::string("waitpid failed: ") + std::strerror(errno);
        return r;
    }
    r.started = true;
    r.pid = pid;
    if (WIFEXITED(status)) r.exitCode = WEXITSTATUS(status);
    else if (WIFSIGNALED(status)) r.exitCode = 128 + WTERMSIG(status);
    return r;
}

bool ProcessSupervisor::stop(pid_t pid, int sig) {
    if (pid <= 0) return false;
    // Отрицательный pid: вся группа, лидером которой стал дочерний процесс (setsid).
    return kill(-pid, sig) == 0;
}

} // namespace tux::runtime
