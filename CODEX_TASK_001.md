# Codex Task 001 — TUXlarped: remove Winlator dependency and establish Hatred-only runtime foundation

## Project intent

TUXlarped is an Android application dedicated exclusively to launching the user's legally obtained copy of **Hatred** (Unreal Engine 4, Windows x86-64 build) on Android. The first target device is POCO F6 (Snapdragon 8s Gen 3 / Adreno 735 / Android 16). MediaTek is explicitly experimental and is not a blocker for the first milestone.

This is **not** a universal PC emulator and must not become a fork, rebrand, overlay, or source-code derivative of Winlator or another ready-made Android PC emulator.

The project may integrate and build upstream open-source components directly (subject to their licenses and notices), including Box64, Wine, DXVK, Mesa Turnip, and supporting libraries. TUXlarped-owned code is the Android app, Hatred-specific orchestration/profile, runtime lifecycle, installation/verification, process supervision, graphics selection, input mapping, diagnostics, and packaging glue.

## Non-negotiable constraints

1. Do not fetch, vendor, import, patch, or depend on `brunodev85/winlator-app`, Winlator source code, Winlator classes, Winlator rootfs packages, or source from another ready-made Android PC emulator.
2. Do not disguise third-party code or remove required copyright/license notices. Preserve upstream licenses, notices, source references, and corresponding-source obligations.
3. Do not claim a working game runtime until a complete Wine + Box64 + graphics + guest-userland stack is actually present and validated.
4. Hatred only. Reject arbitrary executable selection. The supported game executable is `Hatred-Win64-Shipping.exe` (and only add `Hatred.exe` if the official game layout requires it).
5. Do not bundle Hatred game data or redistribute proprietary game files. The user imports their own game directory.
6. Do not make binary string substitutions in ELF files or compressed archives to rename package paths. Runtime paths must be configured at build/install time or resolved dynamically.
7. Keep Android UI and runtime engine decoupled. UI must not directly depend on runtime implementation classes.
8. All long-running install/launch/diagnostic work must be asynchronous, cancellable where safe, and report structured errors/logs.
9. Do not silently downgrade graphics backends. Record the selected backend and reason for fallback.
10. First target is Qualcomm Adreno + Vulkan/Turnip. MediaTek support is experimental and must be capability-detected; do not assume Turnip works on Mali.

## Audit findings from the supplied repository

The current repository is an overlay on Winlator, not a standalone launcher/runtime:

- `engine.lock` pins `https://github.com/brunodev85/winlator-app` at commit `f8a211ce7fd776de9a2642b45d166016876eaa86`.
- `.github/workflows/build-apk.yml` clones that repository, then runs `scripts/assemble.py` against its Android app.
- `scripts/assemble.py` copies `overlay/` into the fetched engine, patches `XServerDisplayActivity`, rebrands Winlator strings, changes the application ID, and imports component archives.
- `scripts/patch_paths.py` performs byte-level substitutions of `com.winlator` strings inside `.so` and `.tzst` payloads. This mechanism must be removed, not adapted.
- Java sources depend directly on `com.winlator.*`: `GameLauncher.java`, `RuntimeInstaller.java`, `TuxGameHooks.java`, `TuxControlsView.java`, `LauncherActivity.java`; `PreloaderDialog.java` is under `com.winlator.core` and imports `com.winlator.R`.
- `AndroidManifest.xml` declares `com.winlator` package/components and references Winlator activities/services/providers.
- Existing component archives are `box64.7z`, `dxvk.7z`, `turnip.7z`, `vkd3d.7z`, and `wined3d.7z`. They are opaque archives in the repo; their versions, hashes, architecture, provenance, and license metadata have not yet been verified.
- **No Wine source/build artifact or complete Linux guest/rootfs is declared in the repository.** The current installer expects `RootFSInstaller` and other Winlator APIs to provide it. This is a hard missing dependency for an independent runtime.
- Hatred-specific files worth reviewing/reusing after decoupling: `GameFinder.java`, `TuxConfig.java`, `TuxControlsView.java`, `Icons.java`, and portions of `LauncherActivity.java`. Reuse only code that has no Winlator-derived dependencies and is verified to be original TUXlarped code.

## Required work in this task

### A. Establish a clean standalone Android project

Create a real Gradle Android project in this repository. Do not clone or use a ready-made emulator project as the Android shell.

Suggested initial structure (adjust only with a written rationale):

```text
app/                         Android application and UI
runtime/api/                 TUX-owned runtime interfaces and data models
runtime/manager/             install, verify, configure, launch, stop, diagnostics
runtime/platform-android/     Android process, storage, Vulkan/device capability adapters
runtime/profile-hatred/      Hatred-only executable/layout/args/input/graphics profile
native/                      TUX-owned JNI/NDK bridge only where required
third_party/                 pinned upstream source references/build manifests, not emulator forks
licenses/                    third-party license texts and notices
scripts/                     reproducible build and verification scripts
.github/workflows/           CI for standalone app and static checks
```

Use a current stable Android Gradle Plugin / Gradle / JDK combination compatible with the selected Android SDK and NDK. Pin versions. Avoid deprecated APIs where practical. The app must build as an Android ARM64 APK even before the native runtime is complete.

Use a new package namespace such as `id.tuxlarped`. Do not retain `com.winlator` packages, imports, class names, resources, manifest declarations, paths, or build dependencies.

### B. Define the TUX Runtime API (interfaces only in this task)

Create explicit interfaces/models for:

- `RuntimeInstallManager`: install/update/verify runtime components; progress and cancellation.
- `RuntimeManifest`: schema/version, component IDs, versions, ABI, hashes, source URLs/commit IDs, license IDs, install paths, required/optional status.
- `RuntimeComponent`: metadata and validation result.
- `GameProfile`: immutable Hatred-only executable/layout/working-directory/arguments/environment requirements.
- `GameLocator`: locate and validate the user's Hatred installation without copying proprietary game data.
- `RuntimeConfig`: Wine prefix, Box64 preset, screen size, graphics backend, DXVK version, environment variables.
- `RuntimeLauncher`: prepare prefix, launch process, stream logs, stop process, expose exit status.
- `DeviceCapabilities`: ABI, Vulkan availability/version/extensions, GPU vendor/device, Android API level, memory budget.
- `GraphicsBackendSelector`: select supported backend from detected capabilities; Adreno/Turnip primary, other GPUs experimental.

Use typed result/error objects, not generic `boolean` results or swallowed exceptions. Persist configuration using app-private storage. Do not request broad storage permissions; use Android Storage Access Framework for user-selected game folder access and persist URI permissions.

### C. Runtime engineering plan and honest component boundaries

Create `docs/RUNTIME_ARCHITECTURE.md` describing the real execution chain and dependencies:

- Android ARM64 host app.
- TUX-owned runtime manager / process supervisor.
- A compatible Linux guest userspace (glibc and required libraries) and Wine build suitable for the selected Box64 execution model.
- Box64 x86-64 user-mode translation.
- Wine Windows API implementation.
- DXVK for Direct3D 9/10/11 to Vulkan (Hatred's expected D3D11 path is the first target; verify from game/runtime evidence rather than assuming).
- Mesa Turnip Vulkan driver for supported Qualcomm Adreno devices, with Android Vulkan loader/driver integration designed carefully.
- VKD3D-Proton only if a real Direct3D 12 requirement is discovered; do not package it by default for a D3D11-only target.
- WineD3D is an optional diagnostic/fallback backend, not assumed faster.
- Audio, display/window surface, input translation, filesystem mapping, environment, process signals, crash/log collection.

Explicitly identify that Box64 alone is not a Windows runtime, and DXVK/Turnip do not replace Wine or the guest userspace. Document the missing Wine + guest rootfs work as a blocker; do not create fake placeholder downloads or mark runtime ready.

### D. Remove old Winlator pipeline

Remove the old Winlator fetch/overlay/patch workflow and scripts from the active build path. Delete obsolete files only after migrating any verified TUX-owned logic. Remove `engine.lock`, `scripts/assemble.py`, `scripts/patch_paths.py`, and `overlay/` once the new app has its own replacements. Do not leave dead Winlator imports or hidden runtime dependencies.

### E. CI and acceptance checks

Add CI checks that:

1. Build the standalone Android debug APK.
2. Fail if source/build/manifest/workflow files contain `com.winlator`, `brunodev85/winlator-app`, `XServerDisplayActivity`, `ContainerManager`, `RootFSInstaller`, or `winlator-app` (exclude historical docs only if explicitly labelled as migration history; preferably no active references).
3. Verify runtime manifest schema and required hashes/metadata.
4. Verify that only the Hatred profile is registered and arbitrary executables are rejected.
5. Do not require downloading multi-gigabyte game files in CI.
6. Do not claim the game launches in CI; this task establishes the clean app shell and contracts only.

## Deliverables

1. Standalone Android project that builds an APK.
2. New TUX Runtime interfaces/data models and a nonfunctional-but-honest runtime status screen (e.g. `Runtime not installed / Wine guest missing`), with no false Play success.
3. `docs/RUNTIME_ARCHITECTURE.md` explaining dependencies, blockers, and first Adreno target.
4. `docs/UPSTREAM_COMPONENTS.md` listing upstream repositories, exact pinned commits/releases to be selected later, licenses, build inputs, hashes, and status. Do not invent version/hash values.
5. `docs/MIGRATION_REPORT.md` listing what was reused, rewritten, removed, and any unresolved dependency.
6. CI build and Winlator-reference guard.
7. A concise final report: changed files, build result, tests run, unresolved blockers, and exact next task.

## Out of scope for Task 001

- Do not yet build Wine, Box64, DXVK, or Mesa from source.
- Do not yet implement a complete Linux rootfs.
- Do not yet claim Hatred boots or renders.
- Do not import Winlator's X server, container manager, rootfs installer, or runtime classes.
- Do not add support for any other game.

## Definition of done

Task 001 is complete only when the standalone APK builds without fetching any Winlator repository, all active Winlator imports/references are gone, the Hatred-only profile and runtime contracts exist, CI enforces those constraints, and documentation clearly states that Wine + guest userspace are still required before the game can launch.
