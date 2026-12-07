# TUXlarped — Hatred-only Android Runtime workspace

This bundle combines the standalone TUX Runtime Core milestone with a preserved source snapshot of the previous TUXlarped project for reference.

## Important status

This is a development workspace, **not a ready-to-install APK and not yet a working Hatred runtime**. The C++ core and installer tests have passed on the host (1/1 test target). Real Box64, Wine, DXVK and Turnip builds still need to be sourced, pinned, built for Android ARM64, integrated and tested on the POCO F6.

The old implementation is in `legacy-reference/`. It still contains Winlator-derived dependencies and is retained only to help migrate useful Hatred-specific UI/input code. Do not treat it as the new runtime or copy its Winlator engine into the new runtime.

## Layout

- `runtime-core/` — independent C++17 runtime layout, validation, launch-plan, process supervision and transactional component installer prototype.
- `docs/` — architecture, dependency policy and milestone plan.
- `scripts/` — Termux GitHub upload helper.
- `legacy-reference/` — previous source snapshot for migration/reference only.

## Runtime direction

Hatred is the only supported game. Target device: POCO F6 / Snapdragon 8s Gen 3 / Adreno 735 / Android 16. MediaTek is experimental and not a current acceptance target.

The intended stack is:
- Box64 (x86_64 userspace translation)
- a compatible upstream Wine build
- DXVK for Direct3D 9/10/11 to Vulkan, if supported by the game/runtime combination
- Mesa Turnip for Qualcomm Adreno Vulkan, subject to Android driver integration and compatibility
- VKD3D only if testing shows a D3D12 requirement; do not include it by default

No Winlator or other ready-made PC emulator source is part of the new runtime design. Upstream components must be independently built and their licenses/notices retained.

## M007.2 DXVK Windows x64 build

DXVK is built independently via `Build DXVK Windows x64 for TUXlarped`. It packages Windows x64 PE DLLs for later installation into the Hatred Wine prefix. This does not solve Android Vulkan bridging. See `docs/M0072_DXVK_BUILD.md`.

## M007.1 Debian glibc RootFS integration

The uploaded Wine package is x86_64 and expects a glibc guest userspace that it does not bundle. Build the Debian 12 amd64 RootFS with the `Build Debian x86_64 glibc RootFS for TUXlarped` workflow, then install it alongside Wine and Box64 using `scripts/m0071-install-rootfs.sh`. See `docs/M0071_ROOTFS_INTEGRATION.md`.

## M007 Hatred First Boot

See `docs/M007_HATRED_FIRST_BOOT.md`. First validate Wine through the existing Box64 build and investigate the stock Android Vulkan path; custom Turnip is no longer a blocker for the first CPU/runtime smoke tests.

## M006 Turnip workflow audit

The Turnip CI workflow has been consolidated and aligned with Mesa's official Android cross-build recipe. See `docs/M005_PARALLEL_BUILDS.md`. CI and device validation are pending.

## M005.2 Mesa upstream source fix

The Turnip workflow now clones Mesa from the official GitLab upstream (`gitlab.freedesktop.org/mesa/mesa.git`) rather than a nonexistent GitHub repository.

## M005.1 Android SDK setup fix

The Turnip workflow now uses setup-android v4 and installs only platform-tools before installing the pinned NDK. See `docs/M005_PARALLEL_BUILDS.md`.

## M005 parallel component builds

See `docs/M005_PARALLEL_BUILDS.md`. Build Wine+glibc, DXVK x64 and Turnip ARM64 in parallel; reuse the already validated Box64 artifact.

## Combined Wine + glibc Guest RootFS (M004.2)

See `docs/WINE_M0042.md`. The workflow builds upstream Wine and packages it with a Debian amd64 glibc guest rootfs. Android Box64 execution remains a separate device-validation step.

## Wine for Hatred (M004)

See `docs/WINE_M004.md`. The planned Wine build is x86_64 Linux Wine 11 unified `wine` loader executed through Box64. A compatible glibc guest userspace is still required.

## Box64 runtime integration

See `docs/BOX64_INTEGRATION_M0032.md` for the installed path, payload shape and ELF validation.

## Build Box64 for Android ARM64

See `docs/BOX64_M003.md`. GitHub Actions builds upstream Box64 with Android NDK r26b and uploads an AArch64 artifact. This is not yet a complete Windows game runtime.

## Host tests

```sh
cmake -S runtime-core -B runtime-core/build -DCMAKE_BUILD_TYPE=Release
cmake --build runtime-core/build --parallel
ctest --test-dir runtime-core/build --output-on-failure
```

## Upload this repository from Android using Termux

See `docs/TERMUX_GITHUB_UPLOAD.md`. Never paste a GitHub token into chat or commit it to the repository.

## M008 — Android launcher APK

The first native Kotlin launcher shell and touch-control profile editor are included under `app/`. This milestone provides the Hatred-only launcher UI, executable selection, runtime file status, and saved profiles for Menu, Cutscene, On Foot, and Vehicle. It does **not** yet launch the game or inject live in-game controls; Box64/Wine execution, runtime import, game-state detection, and Vulkan bridging remain separate milestones. See `docs/M008_ANDROID_LAUNCHER.md`.

Run `Build TUXlarped Android APK` in GitHub Actions. The debug APK is uploaded as `TUXlarped-android-debug-apk`.
