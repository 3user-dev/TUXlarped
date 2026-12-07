#pragma once

#include "tux/runtime_layout.hpp"
#include <filesystem>
#include <string>

namespace tux::runtime {

struct Box64Validation {
    bool valid = false;
    std::string error;
    unsigned char elfClass = 0;
    unsigned short machine = 0;
};

class Box64Runtime {
public:
    // Validates a 64-bit little-endian AArch64 ELF executable.
    static Box64Validation validateBinary(const std::filesystem::path& binary);
    // Checks the installed Box64 executable and that it is executable by this process.
    static Box64Validation validateInstalled(const RuntimeLayout& layout);
};

} // namespace tux::runtime
