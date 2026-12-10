#include "tux/box64_runtime.hpp"
#include "tux/launch_plan.hpp"
#include "tux/process_supervisor.hpp"
#include "tux/runtime_installer.hpp"
#include "tux/runtime_layout.hpp"
#include "tux/runtime_validator.hpp"
#include "tux/wine_runtime.hpp"

#include <csignal>
#include <cstdlib>
#include <filesystem>
#include <fstream>
#include <iostream>
#include <sstream>
#include <unistd.h>

// Не assert(): в Release (NDEBUG) assert вырезается, и тест превращается в пустышку.
static int g_failures = 0;
#define CHECK(cond)                                                                          \
    do {                                                                                     \
        if (!(cond)) {                                                                       \
            ++g_failures;                                                                    \
            std::cerr << "CHECK FAILED " << __FILE__ << ":" << __LINE__ << ": " #cond "\n";  \
        }                                                                                    \
    } while (0)

using namespace tux::runtime;
namespace fs = std::filesystem;

static void writeFile(const fs::path& p, const std::string& text) {
    fs::create_directories(p.parent_path());
    std::ofstream out(p, std::ios::binary | std::ios::trunc);
    out << text;
}

static void writeElfHeader(const fs::path& p, unsigned char machine) {
    unsigned char header[20] = {0x7f, 'E', 'L', 'F', 2, 1, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 2, 0, machine, 0};
    fs::create_directories(p.parent_path());
    std::ofstream out(p, std::ios::binary);
    out.write(reinterpret_cast<const char*>(header), sizeof(header));
}

static std::string readFile(const fs::path& p) {
    std::ifstream in(p);
    std::stringstream ss;
    ss << in.rdbuf();
    return ss.str();
}

int main() {
    const auto temp = fs::temp_directory_path() / "tux-runtime-core-test";
    fs::remove_all(temp);
    fs::create_directories(temp);

    // --- раскладка совпадает с тем, что создаёт приложение ---
    auto layout = RuntimeLayout::under(temp);
    CHECK(layout.root == temp / "tux");
    CHECK(layout.box64 == temp / "tux/box64/box64");
    CHECK(layout.wine == temp / "tux/rootfs/opt/tux-wine/bin/wine");
    CHECK(layout.xkb == temp / "tux/rootfs/usr/share/X11/xkb");
    CHECK(layout.prefix == temp / "tux/prefix");

    // --- валидатор: пустая установка не готова, полная готова ---
    auto report = RuntimeValidator::validate(layout);
    CHECK(!report.ready);
    CHECK(report.errors.size() == 4);

    writeElfHeader(layout.box64, 183);                       // AArch64
    writeElfHeader(layout.wine, 62);                         // x86_64
    fs::create_directories(layout.xkb);
    fs::permissions(layout.box64, fs::perms::owner_all);
    fs::permissions(layout.wine, fs::perms::owner_all);
    report = RuntimeValidator::validate(layout);
    CHECK(report.ready);
    CHECK(!report.warnings.empty());                         // нет prefix/dxvk/turnip

    CHECK(Box64Runtime::validateInstalled(layout).valid);
    CHECK(WineRuntime::validateInstalled(layout).valid);

    // --- проверка ELF: неверная архитектура отвергается ---
    const auto wrongBox = temp / "wrong-box64";
    writeElfHeader(wrongBox, 62);
    CHECK(!Box64Runtime::validateBinary(wrongBox).valid);
    const auto wrongWine = temp / "wrong-wine";
    writeElfHeader(wrongWine, 183);
    CHECK(!WineRuntime::validateWine64(wrongWine).valid);

    // --- план запуска ---
    fs::create_directories(layout.guestRoot / "lib/x86_64-linux-gnu");
    fs::create_directories(layout.wineRoot / "lib");
    HatredLaunchConfig cfg;
    cfg.executable = "/games/Hatred/Binaries/Win64/Hatred-Win64-Shipping.exe";
    cfg.display = "127.0.0.1:0";
    auto plan = LaunchPlanBuilder::build(layout, cfg);
    CHECK(plan.executable == layout.box64.string());
    CHECK(plan.arguments.size() == 3);
    CHECK(plan.arguments[0] == layout.box64.string());
    CHECK(plan.arguments[1] == layout.wine.string());
    CHECK(plan.arguments[2] == cfg.executable);
    CHECK(plan.workingDirectory == "/games/Hatred/Binaries/Win64");
    CHECK(plan.logFile == (layout.logs / "game.log").string());
    CHECK(plan.environment.at("WINEARCH") == "win64");
    CHECK(plan.environment.at("WINEPREFIX") == layout.prefix.string());
    CHECK(plan.environment.at("DISPLAY") == "127.0.0.1:0");
    CHECK(plan.environment.count("HOME") == 1);
    CHECK(plan.environment.count("TMPDIR") == 1);
    CHECK(plan.environment.count("PATH") == 1);
    // Каталоги для гостевых библиотек: только существующие.
    const auto& ld = plan.environment.at("BOX64_LD_LIBRARY_PATH");
    CHECK(ld.find((layout.guestRoot / "lib/x86_64-linux-gnu").string()) != std::string::npos);
    CHECK(ld.find((layout.guestRoot / "lib64").string()) == std::string::npos);
    CHECK(plan.environment.at("WINEDLLOVERRIDES").find("d3d11") != std::string::npos);

    cfg.useDxvk = false;
    CHECK(LaunchPlanBuilder::build(layout, cfg).environment.at("WINEDLLOVERRIDES").find("d3d11") == std::string::npos);
    cfg.display.clear();
    CHECK(LaunchPlanBuilder::build(layout, cfg).environment.count("DISPLAY") == 0);

    // Только Hatred: другие .exe отвергаются.
    HatredLaunchConfig bad;
    bad.executable = "/games/other/notepad.exe";
    bool threw = false;
    try { LaunchPlanBuilder::build(layout, bad); } catch (const std::invalid_argument&) { threw = true; }
    CHECK(threw);
    bad.executable = "";
    threw = false;
    try { LaunchPlanBuilder::build(layout, bad); } catch (const std::invalid_argument&) { threw = true; }
    CHECK(threw);

    // --- супервизор: запуск, лог в файл, код выхода, окружение ---
    {
        fs::create_directories(layout.logs);
        LaunchPlan p;
        p.executable = "/bin/sh";
        p.arguments = {"/bin/sh", "-c", "echo out:$TUX_PROBE; echo err >&2; exit 7"};
        p.environment = {{"TUX_PROBE", "hello"}};
        p.workingDirectory = temp.string();
        p.logFile = (layout.logs / "probe.log").string();
        auto started = ProcessSupervisor::start(p);
        CHECK(started.started);
        auto done = ProcessSupervisor::wait(started.pid);
        CHECK(done.exitCode == 7);
        const auto log = readFile(p.logFile);
        CHECK(log.find("out:hello") != std::string::npos);
        CHECK(log.find("err") != std::string::npos);

        LaunchPlan missing = p;
        missing.executable = "/nonexistent/box64";
        CHECK(!ProcessSupervisor::start(missing).started);

        // Остановка всей группы: sleep запущен как лидер группы (setsid).
        LaunchPlan sleeper;
        sleeper.executable = "/bin/sh";
        sleeper.arguments = {"/bin/sh", "-c", "sleep 30"};
        sleeper.logFile = (layout.logs / "sleep.log").string();
        auto s = ProcessSupervisor::start(sleeper);
        CHECK(s.started);
        CHECK(ProcessSupervisor::stop(s.pid, SIGTERM));
        CHECK(ProcessSupervisor::wait(s.pid).exitCode == 128 + SIGTERM);
    }

    // --- установщик: откат при неудачной проверке ---
    const auto source = temp / "payload";
    const auto runtimeRoot = temp / "runtime";
    writeFile(source / "bin/box64", "component-v1");
    auto install = RuntimeInstaller::installDirectory(
        source, runtimeRoot, "box64",
        [](const fs::path& staged, std::string& error) {
            if (!fs::is_regular_file(staged / "bin/box64")) { error = "payload missing"; return false; }
            return true;
        });
    CHECK(install.success);

    writeFile(source / "bin/box64", "invalid-update");
    auto rejected = RuntimeInstaller::installDirectory(
        source, runtimeRoot, "box64",
        [](const fs::path&, std::string& error) { error = "digest mismatch"; return false; });
    CHECK(!rejected.success);
    CHECK(readFile(runtimeRoot / "box64/bin/box64") == "component-v1");

    // --- установщик: относительные симлинки внутри payload сохраняются ---
    const auto libSource = temp / "libpayload";
    writeFile(libSource / "lib/libc-2.36.so", "LIBC");
    fs::create_symlink("libc-2.36.so", libSource / "lib/libc.so.6");
    auto okLinks = RuntimeInstaller::installDirectory(
        libSource, runtimeRoot, "libs", [](const fs::path&, std::string&) { return true; });
    CHECK(okLinks.success);
    CHECK(fs::is_symlink(runtimeRoot / "libs/lib/libc.so.6"));
    CHECK(readFile(runtimeRoot / "libs/lib/libc.so.6") == "LIBC");

    // --- установщик: абсолютные симлинки и выход за payload отвергаются ---
    const auto absSource = temp / "abspayload";
    writeFile(absSource / "a.txt", "x");
    fs::create_symlink("/etc/passwd", absSource / "link");
    CHECK(!RuntimeInstaller::installDirectory(absSource, runtimeRoot, "abs",
        [](const fs::path&, std::string&) { return true; }).success);
    CHECK(!fs::exists(runtimeRoot / "abs") && !fs::exists(runtimeRoot / ".staging-abs"));

    const auto escSource = temp / "escpayload";
    writeFile(escSource / "a.txt", "x");
    fs::create_symlink("../outside", escSource / "link");
    CHECK(!RuntimeInstaller::installDirectory(escSource, runtimeRoot, "esc",
        [](const fs::path&, std::string&) { return true; }).success);

    // --- неверный идентификатор компонента ---
    CHECK(!RuntimeInstaller::installDirectory(source, runtimeRoot, "../evil",
        [](const fs::path&, std::string&) { return true; }).success);

    fs::remove_all(temp);
    if (g_failures != 0) {
        std::cerr << g_failures << " check(s) failed\n";
        return 1;
    }
    std::cout << "TUX Runtime Core tests passed\n";
    return 0;
}
