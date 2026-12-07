#pragma once

#include "tux/runtime_layout.hpp"
#include <string>
#include <vector>

namespace tux::runtime {

struct ValidationReport {
    bool ready = false;
    std::vector<std::string> errors;
    std::vector<std::string> warnings;
};

class RuntimeValidator {
public:
    // Hatred is a Win64 title: both Box64 and a working Wine installation are mandatory.
    static ValidationReport validate(const RuntimeLayout& layout);
};

} // namespace tux::runtime
