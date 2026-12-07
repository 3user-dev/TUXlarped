# M004 — Wine for Hatred through Box64

## Chosen first target

Hatred's supplied executable is `Hatred-Win64-Shipping.exe`, a Windows x86_64 executable. The first implementation therefore targets **x86_64 Linux Wine64**, which Box64 can translate on ARM64. This is not ARM64 Wine.

The CI workflow builds upstream Wine from the `wine-mirror/wine` source mirror using `--enable-win64`. It records the exact source commit and packages the installed tree as a GitHub Actions artifact.

## Why not ARM64 Wine first?

Box64's current Wine guidance describes x86_64 Wine as a supported pairing. Its guidance describes ARM64 Wine WoW64 as requiring additional CPU DLL support; Arm64EC support is described as future work. For this Hatred-only project, the x86_64 Wine64 path is the narrower first target. Sources:
- https://github.com/ptitSeb/box64/blob/main/docs/WINE.md
- https://gitlab.winehq.org/wine/wine

## Workflow

1. Push the repository to GitHub.
2. Open Actions → `Build upstream Wine x86_64 for Box64`.
3. Select `Run workflow`.
4. Keep `wine_ref` at `wine-11.0` for the first build.
5. Download artifact `TUXlarped-wine-x86_64` after success.

The workflow may need dependency adjustments if upstream Wine changes its build requirements. A failed build is a build issue to diagnose; do not substitute a Wine binary from Winlator or another complete emulator.

## Install layout contract

The intended app-private runtime layout is:

```text
files/tux-runtime/
  box64/bin/box64                 # Android AArch64 executable
  wine/bin/wine64                 # Linux x86_64 ELF, launched by Box64
  wine/bin/wine                   # wrapper script
  wine/lib/...
  guest-rootfs/                   # compatible x86_64 glibc userspace
  prefixes/hatred/                # created Wine prefix
```

`RuntimeLayout::wine` now points to `wine` (the x86_64 ELF loader). Wine 11 uses a unified `wine` loader; do not require a separate `wine64` executable. `WineRuntime::validateWine64` checks ELF64, little-endian and `EM_X86_64`.

## Critical limitation: guest Linux userspace

The Wine artifact is built for x86_64 Linux and dynamically links against Linux libraries. It cannot run directly in Android's Bionic environment merely because Box64 works.

A compatible glibc guest userspace, its dynamic loader and all required shared libraries must be installed. The current milestone does not yet build or install that guest rootfs. The next sub-milestone must:
- select a reproducible minimal glibc rootfs and pin its origin/revision;
- resolve the x86_64 ELF interpreter and shared-library dependencies;
- configure Box64 to use that guest environment;
- run `wine --version` through Box64 before attempting a prefix;
- create a 64-bit prefix and run a minimal Windows x64 test executable.

## Scope

This milestone does not promise 32-bit Windows app support, a working WoW64 environment, DXVK, graphics, or Hatred launch. Hatred's x64 executable is the first acceptance target.

## M004.1 correction

The first workflow incorrectly required `bin/wine64` after installation. Wine 11 uses a unified `bin/wine` loader, so the post-install assertion failed even though `make install` had copied Wine files. M004.1 corrects the executable path and adds diagnostic listing/version output. The artifact still needs the glibc guest userspace before it can run on Android through Box64.

## M004.1.1 — incremental build cache

GitHub Actions now caches `upstream/wine/build` using the exact upstream Wine commit and the `win64-v1` build configuration in the cache key. On a cache hit, configure state and object files are restored and `make -j2` performs an incremental build. The cache is saved automatically after a successful job.

The first run after enabling the cache still performs a full build and can take a similar amount of time. Later runs with the same Wine commit and build configuration should reuse cached outputs. Changing the upstream commit or cache version causes a cold build. GitHub-hosted runner images and installed dependencies can change, so cache restoration is best-effort rather than a guarantee of zero rebuilds.
