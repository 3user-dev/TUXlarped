# M007 — Hatred First Boot (system Vulkan first)

## Goal

Reach the earliest real Android device milestone without blocking on a custom Mesa Turnip build:

1. Run the existing ARM64 Box64 binary on Android.
2. Run the M004.2 x86_64 Wine loader against its Debian glibc guest libraries.
3. Confirm Wine responds to `--version`.
4. Inspect the phone's existing Vulkan implementation.
5. Only then add DXVK and attempt Hatred.

This is not yet a Hatred launcher and does not claim the game boots.

## Why system Vulkan first?

The POCO F6 already ships with a Qualcomm Android Vulkan driver. M007 will test the stock driver path first, without replacing system/vendor libraries or installing a custom driver globally. Turnip remains an optional later experiment. The stock driver may not be usable directly by a Wine/DXVK process without an Android-side Vulkan loader/bridge; the device test determines what integration work is required.

## Required inputs

- Existing Box64 ARM64 Android binary from the earlier milestone.
- M004.2 artifact `TUXlarped-wine-glibc-x86_64.zip`.
- Termux with `readelf` available (`pkg install binutils`).
- RootFS extracted into Termux-private storage, not shared `/sdcard`.

## Extract the guest rootfs

Download the Wine artifact from GitHub Actions, copy it into Termux's private home, then:

```sh
pkg update -y
pkg install unzip zstd binutils -y
mkdir -p "$HOME/tuxlarped/rootfs"
unzip -o "$HOME/storage/downloads/TUXlarped-wine-glibc-x86_64.zip" -d "$HOME/tuxlarped/artifact"
zstd -dc "$HOME/tuxlarped/artifact/TUXlarped-wine-glibc-x86_64/guest-rootfs.tar.zst" | tar -xf - -C "$HOME/tuxlarped/rootfs"
```

If the artifact's internal folder name differs, inspect it with `unzip -l` and adjust the path.

## Run the first smoke test

Find the existing Box64 executable path; do not assume it is in PATH. Then:

```sh
bash scripts/m007-wine-smoke-test.sh /absolute/path/to/box64 "$HOME/tuxlarped/rootfs"
```

The script checks the Wine ELF interpreter, prepares Box64 library search paths, creates an isolated Hatred prefix directory and runs `wine --version`. It saves output to `$HOME/tuxlarped-m007-wine.log`.

Important: Box64's exact rootfs/library setup varies by build. The script is a diagnostic first attempt, not a universal chroot implementation. If it fails, use the log to adjust the loader path or launch mechanism rather than guessing.

## Stock Vulkan diagnostics

Install `vulkan-tools` in Termux if available for the device/Termux repository, then run `vulkaninfo --summary`. If unavailable, use an Android Vulkan capability app or a small native Vulkan probe APK. Record:
- Vulkan API version
- Physical device name
- Driver name and version
- Supported extensions

Do not overwrite `/vendor`, `/system`, or the stock Qualcomm driver. Do not copy an Android driver into the Debian x86_64 guest rootfs.

## Next gates

- Gate A: `box64 --version` works.
- Gate B: Wine `--version` works under Box64.
- Gate C: stock Android Vulkan can be enumerated from an Android-native process.
- Gate D: establish a supported way for the x86_64 Wine/DXVK process to reach Android Vulkan.
- Gate E: install DXVK into a clean 64-bit prefix and inspect logs.
- Gate F: launch the user's legally obtained Hatred executable and capture logs.

Do not skip Gate D: Android's system Vulkan driver is ARM64/Bionic and cannot simply be loaded as an ordinary Linux/glibc library by the x86_64 Wine process. An Android-native Vulkan bridge/loader integration may be required. This is the main architectural risk in the stock-driver-first route.

## Dynamic controls note

The proposed context-sensitive controls (menu, cutscene, on-foot, vehicle) are a separate input-engine milestone. Hatred-specific context detection requires reliable game-state signals or explicit manual switching; it cannot be assumed from Wine alone.
