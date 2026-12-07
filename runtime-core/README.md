# TUX Runtime Core — milestone 001

Hatred-only Android runtime foundation. This milestone is an independent runtime core, **not yet a complete Windows compatibility runtime or APK**.

## Scope
- No Winlator source, packages, classes, or runtime APIs.
- Explicit runtime layout and validation.
- Build a deterministic launch plan: Box64 -> Wine -> Hatred Win64 executable.
- Linux/Android process supervisor using `fork`/`execve`.
- Host-side unit tests.

## Runtime layout contract

The runtime is installed under the app-private files directory:

```text
files/tux-runtime/
  manifest.json
  bin/box64
  wine/bin/wine
  wine/lib/...
  prefixes/hatred/             # Wine prefix
  graphics/dxvk/               # optional DXVK deployment
  graphics/turnip/             # optional Adreno Vulkan driver deployment
  logs/
```

The exact Wine build and its required libraries are not bundled in this milestone. They must be built/integrated from upstream sources and installed into this layout in a later milestone.

## Build and test on Linux

```bash
cmake -S . -B build -DCMAKE_BUILD_TYPE=Release
cmake --build build --parallel
ctest --test-dir build --output-on-failure
```

For Android, build the same C++ sources with the Android NDK toolchain. Process creation uses POSIX `fork`/`execve`, available on Android.

## Current limitations
- `box64`, Wine, DXVK, and Turnip binaries are not included.
- This milestone does not claim Hatred can launch yet.
- `RuntimeValidator` checks required files; it does not install them.
- Wine prefix creation and graphics-driver deployment are subsequent tasks.
