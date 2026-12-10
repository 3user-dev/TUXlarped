#pragma once

#include "tux/runtime_layout.hpp"
#include <map>
#include <string>
#include <vector>

namespace tux::runtime {

struct HatredLaunchConfig {
    std::string executable;          // путь к Hatred-Win64-Shipping.exe или Hatred.exe
    std::vector<std::string> arguments;
    std::string display;             // например "127.0.0.1:0"; пусто = без X11
    bool useDxvk = true;             // добавить переопределения DLL для DXVK
};

struct LaunchPlan {
    std::string executable;                          // что запускаем: Box64
    std::vector<std::string> arguments;              // argv, включая argv[0]
    std::map<std::string, std::string> environment;  // полное окружение процесса
    std::string workingDirectory;
    std::string logFile;                             // stdout+stderr дописываются сюда
};

class LaunchPlanBuilder {
public:
    // Строит запуск Box64 -> Wine -> Hatred. Бросает std::invalid_argument для пустого пути
    // или для файла, который не является исполняемым файлом Hatred.
    static LaunchPlan build(const RuntimeLayout& layout, const HatredLaunchConfig& config);
    // Запуск самого Wine (wineboot, --version и т.п.), без игры.
    static LaunchPlan buildWine(const RuntimeLayout& layout, const std::vector<std::string>& wineArgs,
                                const std::string& display, bool useDxvk);
    // Окружение Box64/Wine. Повторяет app/.../WineEnv.java.
    static std::map<std::string, std::string> environment(const RuntimeLayout& layout,
                                                          const std::string& display, bool useDxvk);
};

} // namespace tux::runtime
