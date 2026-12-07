# M003.2 — Box64 runtime integration

The runtime layout now reserves:

```text
files/tux-runtime/
  box64/
    bin/box64
```

`RuntimeLayout::box64` points to that executable. `RuntimeInstaller::installDirectory` installs a prepared payload transactionally at `<runtimeRoot>/<componentId>`, preserves file permissions, rejects symlinks/special files and requires a caller-supplied validator.

## Preparing the artifact payload

Extract the CI artifact `TUXlarped-box64-android-arm64.zip`. Its directory contains `box64`, `build-info.txt`, and `SHA256SUMS`.

For the runtime installer, stage the files in this shape:

```text
box64-payload/
  bin/
    box64
  build-info.txt
  SHA256SUMS
```

The installer must validate the SHA-256 manifest against a trusted expected digest before activating the component. Do not treat a checksum file shipped beside an untrusted binary as a trust anchor by itself; the expected digest must come from the trusted CI run/release metadata.

## Validation implemented

`Box64Runtime::validateBinary` verifies ELF magic, ELFCLASS64, little-endian encoding and `EM_AARCH64`. `validateInstalled` additionally checks execute permission.

This validates the binary format and architecture only. It does not prove that all dynamic libraries are present or that Box64 can run the Hatred guest stack.

## Android integration still required

- JNI adapter to call the C++ installer and validator from the Android app.
- A secure SHA-256 implementation (for example Android/NDK crypto provider) and trusted manifest verification.
- App-private runtime path resolution.
- Process lifecycle, stdout/stderr logging and cancellation.
- Wine/guest userspace integration before Windows executables can be launched.
