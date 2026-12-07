# M004.2 — Combined Wine + glibc Guest RootFS

## What this workflow produces

One GitHub Actions workflow builds upstream Wine x86_64 and creates a Debian amd64 glibc guest filesystem. It packages both into one artifact:

`TUXlarped-wine-glibc-x86_64.zip`

Inside:
- `guest-rootfs.tar.zst` — Debian amd64 minbase root filesystem, with glibc runtime libraries and Wine installed at `/opt/tux-wine`
- `build-info.txt` — upstream Wine commit, Debian suite and build configuration
- `SHA256SUMS` — checksum for the rootfs archive

The rootfs is built with `debootstrap` and its runtime packages are installed from Debian repositories. Wine is smoke-tested with `wine --version` inside an x86_64 chroot on the GitHub-hosted x86_64 runner.

## Build

1. Push the updated project.
2. Open Actions → `Build TUXlarped Wine + glibc Guest RootFS`.
3. Run workflow with `wine_ref=wine-11.0`, `debian_suite=bookworm`.
4. Download `TUXlarped-wine-glibc-x86_64`.

The first build remains long. The workflow caches the Wine build tree keyed by the exact upstream Wine commit and build configuration. The rootfs is recreated on each run.

## Inspect on POCO F6

Install Termux tools:

```sh
pkg update -y
pkg install unzip zstd coreutils tar -y
```

Download the artifact ZIP to Download and run:

```sh
bash ~/storage/downloads/TUXlarped-runtime-bundle/scripts/inspect_wine_guest.sh
```

If the script is not present in the extracted source tree, pass the artifact path to the script after downloading the project ZIP.

The script verifies the SHA-256 checksum and zstd archive integrity. It does not execute Wine.

## Critical Android limitation

The Debian rootfs is an x86_64 glibc filesystem. The phone is ARM64 Android/Bionic. Box64 must be configured to execute the x86_64 Wine loader with the guest rootfs's x86_64 dynamic loader and libraries. Merely extracting the archive or running `wine --version` on the GitHub runner does not prove that the Android/Box64 combination works.

Before app integration, the next device test must:
1. Extract the rootfs into app-private storage (not shared `/sdcard` for execution).
2. Confirm the guest ELF interpreter exists at `lib64/ld-linux-x86-64.so.2` or the path reported by `readelf -l`.
3. Launch the guest Wine loader through the already-tested Android Box64 binary using a verified Box64 rootfs/loader configuration.
4. Capture stdout/stderr and Android logcat.
5. Run `wine --version`, then create a clean 64-bit prefix.
6. Only after these pass, try a minimal Windows x64 test executable.

Do not run the rootfs directly from shared storage: Android scoped-storage and mount `noexec` behavior can prevent execution. Use the Android app's private files directory for the eventual runtime.

## Not included / not claimed

- No Android APK or JNI bridge yet.
- No proof that Wine runs through Box64 on the POCO F6.
- No DXVK, Turnip or VKD3D integration.
- No Hatred launch claim.
- No 32-bit Windows compatibility claim.
