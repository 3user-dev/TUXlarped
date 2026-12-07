# M007.2 — DXVK Windows x64 build

This stage builds DXVK's Windows x64 PE DLLs independently of the Android Wine RootFS, so it can proceed in parallel with M007.1.

## Workflow

Run GitHub Actions workflow **Build DXVK Windows x64 for TUXlarped** manually. The default source ref is `master`; for reproducible builds, enter a release tag or commit supported by the upstream repository.

The workflow:
- checks out the official `doitsujin/dxvk` repository;
- installs MinGW-w64, Meson, Ninja and glslang;
- configures DXVK with its upstream `build-win64.txt` cross file;
- builds and stages the Windows x64 targets;
- packages `d3d9.dll`, `d3d10core.dll`, `d3d11.dll`, and `dxgi.dll`;
- validates that each artifact is PE32+ and uploads `TUXlarped-dxvk-win64`.

## Important integration boundary

This artifact contains Windows x64 DXVK DLLs only. It is not a Linux Vulkan driver and does not itself provide Android Vulkan access. Installing these DLLs into Wine does not guarantee that DXVK can reach the phone's system Vulkan driver. TUXlarped still needs a compatible Vulkan loader/bridge path between x86_64 Wine/DXVK and Android ARM64/Bionic Vulkan. Therefore this stage can build in parallel, but actual game rendering remains gated on that bridge and a working Wine prefix.

## After build

Download the Actions artifact and inspect its contents. Do not copy these DLLs into the Android system or vendor directories. Later install them into the isolated Hatred Wine prefix using `setup_dxvk` or explicit DLL overrides once the prefix and Vulkan path are validated.

## M007.3 — Vulkan-Headers build dependency fix

The DXVK configure step correctly detected the Windows x64 MinGW toolchain, then stopped because `vulkan/vulkan.h` was unavailable. DXVK needs the Khronos Vulkan-Headers during compilation. These headers are architecture-neutral declarations; the build host package `libvulkan-dev` supplies `/usr/include/vulkan/vulkan.h` and does not mean the Windows DLLs will link against or bundle the host Linux Vulkan loader. The workflow now installs `libvulkan-dev` and explicitly checks that the header exists before configuring Meson, so a missing package fails early with a clear message.

This fixes the observed configure blocker only. It does not solve runtime Vulkan bridging between x86_64 Wine/DXVK and Android ARM64/Bionic.

## M007.4 — Stage Vulkan-Headers into the MinGW sysroot

M007.3 installed the Ubuntu Vulkan development package, but DXVK is configured with the Windows x64 MinGW cross compiler. The Meson `has_header()` probe uses that compiler's include search paths, so the host `/usr/include/vulkan` directory may not be visible to it.

The workflow now copies the architecture-neutral Khronos Vulkan headers from `/usr/include/vulkan` into `/usr/x86_64-w64-mingw32/include/vulkan`, MinGW's standard include tree. Before Meson runs, it compiles a minimal C and C++ translation unit including `<vulkan/vulkan.h>` with the actual MinGW compilers. This makes the dependency check explicit and fails early if either compiler cannot see the headers.

This stages header declarations only. It does not copy or link the Ubuntu host Vulkan loader into the Windows DXVK DLLs and does not provide Android Vulkan runtime bridging.

## M007.5 — Include the Vulkan video headers

The MinGW probe now gets past `vulkan/vulkan.h` but fails because that header includes sibling files under `vk_video/`, such as `vulkan_video_codec_h264std.h`. M007.4 copied only `/usr/include/vulkan`, omitting the sibling directory. The workflow now stages both `/usr/include/vulkan` and `/usr/include/vk_video` into the MinGW include tree, preserving their directory layout. It also uses `printf '%s\\n'` to emit a clean one-line C/C++ include probe.

The two MinGW compiler probes run before Meson. If they pass, the complete header tree is visible to both C and C++ cross-compilers. This still validates build-time headers only, not Android Vulkan runtime compatibility.

## M007.6 — SPIRV-Headers dependency

The Vulkan header probe now passes. Meson next reports `Missing SPIRV-Headers` because it cannot find `spirv/unified1/spirv.hpp` in the MinGW cross-compiler include path. The workflow now installs Ubuntu's `spirv-headers` development package, stages `/usr/include/spirv` into the MinGW include tree, and runs an explicit MinGW C++ syntax check for `<spirv/unified1/spirv.hpp>` before Meson configuration.

This addresses the newly observed configure-time dependency only. Further missing headers or libraries, if any, will be handled from the next concrete build log. Runtime Vulkan bridging to Android remains a separate integration task.

## M007.7 — Initialize nested DXVK Git submodules

The compile error is not a missing system SPIRV-Headers package. `dxbc-spirv/spirv/spirv_types.h` includes a repository-relative vendored path:
`../submodules/spirv_headers/include/spirv/unified1/spirv.hpp`.
The DXVK checkout was cloned without recursively initializing Git submodules, leaving that path absent. The workflow now runs `git submodule sync --recursive` and `git submodule update --init --recursive --depth 1`, prints the recursive submodule status, and verifies the exact expected header exists before configuring Meson. This should populate the vendored dependency required by the source include. The earlier system header installation remains harmless but is not what fixes this particular error.
