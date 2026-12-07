#include "tux/wine_runtime.hpp"

#include <array>
#include <fstream>
#include <sys/stat.h>
#include <unistd.h>

namespace tux::runtime {

WineValidation WineRuntime::validateWine64(const std::filesystem::path& binary) {
    WineValidation r;
    std::ifstream in(binary, std::ios::binary);
    if (!in) {
        r.error = "Cannot open Wine64 binary: " + binary.string();
        return r;
    }

    std::array<unsigned char, 20> h{};
    in.read(reinterpret_cast<char*>(h.data()), static_cast<std::streamsize>(h.size()));
    if (in.gcount() != static_cast<std::streamsize>(h.size())) {
        r.error = "Wine64 file is too small to contain an ELF header";
        return r;
    }
    if (h[0] != 0x7f || h[1] != 'E' || h[2] != 'L' || h[3] != 'F') {
        r.error = "Wine64 target must be an ELF executable";
        return r;
    }
    r.elfClass = h[4];
    if (h[5] != 1 || r.elfClass != 2) {
        r.error = "Wine64 must be a little-endian ELF64 executable";
        return r;
    }
    r.machine = static_cast<unsigned short>(h[18] | (static_cast<unsigned short>(h[19]) << 8));
    if (r.machine != 62) {
        r.error = "Wine64 ELF machine is not x86_64 (EM_X86_64)";
        return r;
    }
    r.valid = true;
    return r;
}

WineValidation WineRuntime::validateInstalled(const RuntimeLayout& layout) {
    auto r = validateWine64(layout.wine);
    if (!r.valid) return r;
    if (access(layout.wine.c_str(), X_OK) != 0) {
        r.valid = false;
        r.error = "Wine64 exists but is not executable";
        return r;
    }
    if (!std::filesystem::is_directory(layout.guestRoot)) {
        r.valid = false;
        r.error = "Guest glibc root filesystem is not installed";
        return r;
    }
    return r;
}

} // namespace tux::runtime
