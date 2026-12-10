# Upstream dependency policy

The new runtime may consume upstream open-source components, but must not import Winlator or another complete Android PC-emulator project.

| Component | Upstream project | Purpose | Status |
|---|---|---|---|
| Box64 | https://github.com/ptitSeb/box64 | x86_64 userspace translation | CI build; ref `main`, not pinned |
| Wine | https://gitlab.winehq.org/wine/wine | Windows API implementation | CI build, `wine-11.0` |
| DXVK | https://github.com/doitsujin/dxvk | D3D9/10/11 to Vulkan | CI build; ref `master`, not pinned |
| Mesa | https://gitlab.freedesktop.org/mesa/mesa | Vulkan drivers incl. Turnip | CI build, `mesa-26.3.1`; not used by the app yet |
| VKD3D-Proton | https://github.com/HansKristian-Work/vkd3d-proton | D3D12 to Vulkan | Optional; not assumed needed |

Before integrating any component:
1. Pin an exact commit/tag and record it in `deps.lock`.
2. Record license, notices and patches.
3. Build from upstream source for the intended ABI.
4. Verify all ELF dependencies and Android compatibility.
5. Add a smoke test and retain build logs.

Do not download arbitrary prebuilt runtime bundles or copy files from Winlator.
| Termux-X11 | https://github.com/termux/termux-x11 | X server and display (GPL-3) | embedded in the APK; commit pinned in `deps.lock` |
