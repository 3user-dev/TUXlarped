cmake_minimum_required(VERSION 3.18)
project(tux_runtime_core VERSION 0.1.0 LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

add_library(tux_runtime_core
    src/runtime_layout.cpp
    src/runtime_validator.cpp
    src/launch_plan.cpp
    src/process_supervisor.cpp
    src/runtime_installer.cpp
    src/box64_runtime.cpp
    src/wine_runtime.cpp
)
target_include_directories(tux_runtime_core PUBLIC include)
target_compile_options(tux_runtime_core PRIVATE -Wall -Wextra -Wpedantic)

option(TUX_RUNTIME_BUILD_TESTS "Build host-side tests" ON)
if(TUX_RUNTIME_BUILD_TESTS)
    enable_testing()
    add_executable(tux_runtime_tests tests/runtime_tests.cpp)
    target_link_libraries(tux_runtime_tests PRIVATE tux_runtime_core)
    add_test(NAME tux_runtime_tests COMMAND tux_runtime_tests)
endif()
