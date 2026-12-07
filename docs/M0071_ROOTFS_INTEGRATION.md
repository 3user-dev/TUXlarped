# M007.1 — Debian glibc RootFS integration

## What the uploaded Wine artifact actually contains

The uploaded `TUXlarped-wine-x86_64.zip` is a ZIP containing another ZIP. The inner archive has 2,924 entries and about 961 MB uncompressed. It contains Wine 11.0 x86_64 (`bin/wine`, `bin/wineserver`, Wine Unix libraries), but it does not contain `/lib64/ld-linux-x86-64.so.2` or `libc.so.6`. Its build-info explicitly expects a compatible glibc guest userspace. Therefore it is not a self-contained runnable Wine environment.

## Build the missing RootFS

Run GitHub Actions workflow **Build Debian x86_64 glibc RootFS for TUXlarped** manually. It creates a Debian 12 Bookworm amd64 minbase RootFS with glibc and common Wine runtime dependencies, validates the x86_64 dynamic loader and uploads `TUXlarped-debian12-amd64-rootfs` as an Actions artifact.

This workflow builds the RootFS on an x86_64 Ubuntu runner. It does not execute x86_64 guest code on the Android phone during packaging.

## Install on the phone

Download the RootFS artifact ZIP from the completed Actions run and extract it. It should contain `TUXlarped-debian12-amd64-rootfs.tar.zst`.

Keep the existing Wine ZIP and locate the Box64 executable. Then run:

```sh
bash scripts/m0071-install-rootfs.sh   /path/to/TUXlarped-debian12-amd64-rootfs.tar.zst   /path/to/TUXlarped-wine-x86_64.zip   /absolute/path/to/box64
```

The installer unpacks the nested Wine archive, places Wine under `/opt/tuxlarped/wine` inside the Debian RootFS, creates an isolated Hatred prefix directory and attempts `box64 wine --version`.

## Important runtime caveats

- The RootFS and Wine payload are x86_64 userspace files; Box64 on ARM64 is the translation layer.
- This is a first smoke-test integration. A successful `wine --version` does not prove that the graphics stack or Hatred works.
- Box64 builds differ in their rootfs and library path behavior. If the smoke test fails, preserve `~/tuxlarped/m0071-wine-test.log`; do not randomly copy host Android libraries into the guest.
- Do not use `proot-distro`'s normal ARM64 Debian rootfs for this purpose: Wine in this artifact is x86_64 and requires x86_64 glibc.
- No system/vendor Android files are modified.
