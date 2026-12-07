#pragma once

#include "tux/runtime_layout.hpp"
#include <filesystem>
#include <string>

namespace tux::runtime {

struct WineValidation {
    bool valid = false;
    std::string error;
    unsigned char elfClass = 0;
    unsigned short machine = 0;
};

class WineRuntime {
public:
    // The selected M004 target is x86_64 Linux Wine64, executed by Box64.
    static WineValidation validateWine64(const std::filesystem::path& binary);
    static WineValidation validateInstalled(const RuntimeLayout& layout);
};

} // namespace tux::runtime
