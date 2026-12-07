#include "tux/box64_runtime.hpp"

#include <array>
#include <fstream>
#include <sys/stat.h>
#include <unistd.h>

namespace tux::runtime {

Box64Validation Box64Runtime::validateBinary(const std::filesystem::path& binary) {
    Box64Validation r;
    std::ifstream in(binary, std::ios::binary);
    if (!in) {
        r.error = "Cannot open Box64 binary: " + binary.string();
        return r;
    }

    std::array<unsigned char, 20> h{};
    in.read(reinterpret_cast<char*>(h.data()), static_cast<std::streamsize>(h.size()));
    if (in.gcount() != static_cast<std::streamsize>(h.size())) {
        r.error = "Box64 file is too small to contain an ELF header";
        return r;
    }
    if (h[0] != 0x7f || h[1] != 'E' || h[2] != 'L' || h[3] != 'F') {
        r.error = "Box64 file is not an ELF executable";
        return r;
    }
    r.elfClass = h[4];
    if (h[5] != 1) {
        r.error = "Only little-endian ELF binaries are supported";
        return r;
    }
    if (r.elfClass != 2) {
        r.error = "Box64 must be a 64-bit ELF executable";
        return r;
    }
    r.machine = static_cast<unsigned short>(h[18] | (static_cast<unsigned short>(h[19]) << 8));
    if (r.machine != 183) {
        r.error = "Box64 ELF machine is not AArch64 (EM_AARCH64)";
        return r;
    }
    r.valid = true;
    return r;
}

Box64Validation Box64Runtime::validateInstalled(const RuntimeLayout& layout) {
    auto r = validateBinary(layout.box64);
    if (!r.valid) return r;
    if (access(layout.box64.c_str(), X_OK) != 0) {
        r.valid = false;
        r.error = "Box64 exists but is not executable; installer must set executable permissions";
        return r;
    }
    return r;
}

} // namespace tux::runtime
