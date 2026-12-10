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
    // Запускает Box64 -> Wine -> Hatred и сразу возвращается; вызывающий владеет PID.
    // Процесс становится лидером новой группы (setpgid), stdout/stderr уходят в plan.logFile.
    // Всё, что требует выделения памяти, готовится до fork(): между fork и execve
    // выполняются только async-signal-safe вызовы (важно в многопоточном процессе, например JVM).
    static ProcessResult start(const LaunchPlan& plan);
    static ProcessResult wait(pid_t pid);
    // Останавливает всю группу процессов (Wine порождает wineserver и др.).
    static bool stop(pid_t pid, int signal);
};

} // namespace tux::runtime
