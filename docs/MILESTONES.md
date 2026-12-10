# TUXlarped runtime milestones

## M001 — Runtime Core (prototype implemented)
- Runtime directory contract
- Required-component validation
- Hatred launch-plan construction
- POSIX child-process supervisor
- Host unit test

Acceptance: CMake build and `ctest` pass on Linux. This does not prove Android ABI compatibility.

## M002 — Runtime Installer
- App-private installation root
- Download/import of user-provided or legally distributable upstream artifacts
- SHA-256 verification
- staging directory + atomic activation + rollback
- manifest and version compatibility checks

## M003 — Box64
- Pin upstream repository commit and license
- Build for Android arm64-v8a with NDK
- Verify ELF dependencies and executable permissions
- Run a minimal x86_64 test binary on target

## M004 — Wine
- Select/build a compatible upstream Wine configuration for Android/ARM64
- Define WoW64 strategy and guest root filesystem/loader ABI
- Create and validate a 64-bit Hatred prefix
- Run a Windows console test before the game

## M005 — Graphics
- Detect Vulkan support/extensions
- Integrate a compatible Turnip build for Adreno
- Integrate DXVK only after Vulkan validation
- VKD3D remains optional unless evidence shows D3D12 is required
- Keep fallback/error reporting explicit

## M006 — Android integration
- JNI bridge for runtime core
- Android process lifecycle, logs, cancellation and foreground execution
- Storage Access Framework import for the user's Hatred installation
- Never silently claim the game is launchable if a component is missing

## M007 — Hatred bring-up
- Validate game files and executable path
- First boot with conservative settings
- Capture logcat + runtime logs
- Fix crashes in order: loader -> Wine -> graphics -> game
- Test on POCO F6

A milestone is complete only with reproducible build/test evidence and device logs where applicable.

## M008 — Android app 2.0.1 (implemented, device validation pending)
- Standalone Gradle project `id.tuxlarped`, no Winlator code
- Artifact importer (nested zip, tar.zst with symlinks), runtime layout `files/tux/`
- Embedded Termux-X11 X server, Wine prefix creation, DXVK install, Hatred launch
- TEST (self-check) and log export

Acceptance: CI builds the APK; TEST passes `box64 --version` and `box64 wine --version` on the POCO F6.
