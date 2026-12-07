# Next integration steps

1. Build a pinned upstream Box64 Android/NDK target for arm64-v8a; record source URL, commit, license and build flags.
2. Build or select a compatible upstream Wine WoW64/ARM64 configuration. Do not assume a generic desktop Wine build works on Android.
3. Produce a minimal Linux userspace/root filesystem and define its ABI and dynamic-loader contract.
4. Implement transactional component installation (download/import, checksum, staging directory, atomic rename, rollback).
5. Add Wine prefix creation and versioned migration.
6. Integrate Vulkan loader/Turnip for Qualcomm Adreno. Detect Vulkan extensions before enabling DXVK.
7. Add DXVK D3D11 deployment for this UE4 game. Keep VKD3D optional unless the game demonstrably needs D3D12.
8. Wire this C++ core into the Android app through JNI and add lifecycle-safe process supervision.
9. Test on POCO F6 and capture logs before claiming compatibility.

No binaries are vendored here. Upstream components must be pinned and their licenses/notices retained.
