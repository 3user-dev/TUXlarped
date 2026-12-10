#include "tux/runtime_installer.hpp"

#include <algorithm>
#include <cctype>
#include <system_error>
#include <vector>

namespace tux::runtime {
namespace fs = std::filesystem;

static bool validId(const std::string& id) {
    return !id.empty() && id.size() <= 64 &&
        std::all_of(id.begin(), id.end(), [](unsigned char c) {
            return std::isalnum(c) || c == '-' || c == '_';
        });
}

static bool copyPayload(const fs::path& source, const fs::path& stage, std::string& error) {
    std::error_code ec;
    fs::create_directories(stage, ec);
    if (ec) { error = "Cannot create staging directory: " + ec.message(); return false; }

    for (fs::recursive_directory_iterator it(source, fs::directory_options::none, ec), end;
         it != end; it.increment(ec)) {
        if (ec) { error = "Cannot enumerate component payload: " + ec.message(); return false; }

        const auto status = it->symlink_status(ec);
        if (ec) { error = "Cannot inspect payload entry: " + ec.message(); return false; }

        // Лексически: fs::relative() раскрывает симлинки и дал бы путь целевого файла вместо самой ссылки.
        const auto relative = it->path().lexically_relative(source);
        if (relative.empty() || *relative.begin() == "..") {
            error = "Invalid relative path in component payload";
            return false;
        }
        const auto target = stage / relative;

        if (fs::is_symlink(status)) {
            // Симлинки нужны rootfs (libc.so.6 -> libc-2.36.so), но только относительные и только
            // внутри payload: иначе компонент мог бы выйти за пределы своей папки.
            const auto linkTarget = fs::read_symlink(it->path(), ec);
            if (ec) { error = "Cannot read symlink: " + ec.message(); return false; }
            if (linkTarget.is_absolute()) {
                error = "Absolute symlinks are not allowed in runtime component payloads";
                return false;
            }
            const auto resolved = (it->path().parent_path() / linkTarget).lexically_normal();
            const auto inside = resolved.lexically_relative(source.lexically_normal());
            if (inside.empty() || *inside.begin() == "..") {
                error = "Symlink escapes the component payload";
                return false;
            }
            fs::create_directories(target.parent_path(), ec);
            if (ec) { error = "Cannot create payload parent: " + ec.message(); return false; }
            fs::create_symlink(linkTarget, target, ec);
            if (ec) { error = "Cannot create symlink: " + ec.message(); return false; }
        } else if (fs::is_directory(status)) {
            fs::create_directories(target, ec);
            if (ec) { error = "Cannot create payload directory: " + ec.message(); return false; }
        } else if (fs::is_regular_file(status)) {
            fs::create_directories(target.parent_path(), ec);
            if (ec) { error = "Cannot create payload parent: " + ec.message(); return false; }
            fs::copy_file(it->path(), target, fs::copy_options::overwrite_existing, ec);
            if (ec) { error = "Cannot copy payload file: " + ec.message(); return false; }
            const auto permissions = fs::status(it->path(), ec).permissions();
            if (ec) { error = "Cannot read payload permissions: " + ec.message(); return false; }
            fs::permissions(target, permissions, fs::perm_options::replace, ec);
            if (ec) { error = "Cannot preserve payload permissions: " + ec.message(); return false; }
        } else {
            error = "Unsupported special file in component payload";
            return false;
        }
    }
    return true;
}

InstallResult RuntimeInstaller::installDirectory(
    const fs::path& source, const fs::path& runtimeRoot,
    const std::string& componentId, const Validator& validator) {

    InstallResult result;
    if (!validId(componentId)) {
        result.message = "Invalid component ID";
        return result;
    }

    std::error_code ec;
    if (!fs::is_directory(source, ec) || ec) {
        result.message = "Component source directory does not exist";
        return result;
    }

    fs::create_directories(runtimeRoot, ec);
    if (ec) {
        result.message = "Cannot create runtime root: " + ec.message();
        return result;
    }

    const fs::path destination = runtimeRoot / componentId;
    const fs::path stage = runtimeRoot / (".staging-" + componentId);
    const fs::path backup = runtimeRoot / (".backup-" + componentId);

    // Refuse to overwrite an unfinished transaction; recover explicitly rather than
    // guessing which copy is authoritative.
    if (fs::exists(stage) || fs::exists(backup)) {
        result.message = "An unfinished installation transaction exists; inspect staging/backup directories";
        return result;
    }

    if (!copyPayload(source, stage, result.message)) {
        fs::remove_all(stage, ec);
        return result;
    }

    if (validator) {
        std::string validationError;
        if (!validator(stage, validationError)) {
            fs::remove_all(stage, ec);
            result.message = validationError.empty() ? "Component validation failed" : validationError;
            return result;
        }
    } else {
        fs::remove_all(stage, ec);
        result.message = "A component validator is required";
        return result;
    }

    const bool hadPrevious = fs::exists(destination);
    if (hadPrevious) {
        fs::rename(destination, backup, ec);
        if (ec) {
            fs::remove_all(stage, ec);
            result.message = "Cannot move current component to backup";
            return result;
        }
    }

    fs::rename(stage, destination, ec);
    if (ec) {
        const std::string activationError = ec.message();
        if (hadPrevious) {
            std::error_code rollbackError;
            fs::rename(backup, destination, rollbackError);
            if (rollbackError) {
                result.message = "Activation failed and rollback failed; backup retained at " + backup.string();
                return result;
            }
        }
        fs::remove_all(stage, ec);
        result.message = "Cannot activate staged component: " + activationError;
        return result;
    }

    if (hadPrevious) {
        fs::remove_all(backup, ec);
        if (ec) {
            result.message = "Component installed, but old backup could not be removed: " + backup.string();
            result.installedPath = destination;
            return result;
        }
    }

    result.success = true;
    result.message = "Component installed and activated";
    result.installedPath = destination;
    return result;
}

} // namespace tux::runtime
