# M005 — Parallel graphics/runtime component builds

This milestone deliberately builds independent components in parallel instead of serially waiting for one combined job.

## Start these workflows together

Open GitHub Actions and use **Run workflow** on each:

1. `Build TUXlarped Wine + glibc Guest RootFS` — Wine 11 + Debian Bookworm amd64 glibc rootfs (M004.2 workflow already in the repository).
2. `Build DXVK x64 for TUXlarped` — DXVK Windows x64 DLLs, default ref `master`.
3. `Build Mesa Turnip Android ARM64 for TUXlarped` — Mesa Turnip KGSL driver, default ref `mesa-26.3.1`.

Box64 ARM64 was built in M003 and validated on the POCO F6 by the user. Reuse that exact artifact and its recorded SHA-256; do not rebuild it unnecessarily.

The DXVK and Turnip workflows build independent targets. DXVK translates Direct3D 9/10/11 to Vulkan and is installed into a Wine prefix using its upstream `setup_dxvk.sh`. Turnip is Mesa's Freedreno Vulkan driver for Qualcomm Adreno. Sources:
- https://github.com/doitsujin/dxvk
- https://github.com/GameNative/mesa-turnip
- https://docs.mesa3d.org/android.html

## Expected artifacts

- `TUXlarped-wine-glibc-x86_64.zip`
- `TUXlarped-dxvk-win64.zip`
- `TUXlarped-turnip-arm64.zip`
- Existing Box64 ARM64 artifact from M003

## Termux archive verification

Download the first three artifacts into Download. Then run:

```sh
pkg install unzip coreutils -y
bash ~/storage/downloads/TUXlarped-runtime-bundle/scripts/verify-m005-artifacts.sh
```

Or pass a different directory as the first argument.

## Important architecture and compatibility notes

- Box64 is an Android ARM64 executable. It translates x86_64 Linux userspace programs.
- Wine is x86_64 Linux ELF and must be run through Box64 with the Debian amd64 guest rootfs and its x86_64 dynamic loader.
- DXVK contains Windows x64 DLLs. It is installed into the Wine prefix; it is not an Android driver.
- Turnip is an Android ARM64 Vulkan driver for Adreno/KGSL. The build workflow packages it but does not replace the system driver. TUXlarped must load it through a supported app-private Vulkan driver-loading mechanism; no root/vendor replacement is assumed.
- The Turnip workflow is an experimental upstream cross-build. Mesa option changes or NDK incompatibilities may require adjustments. A successful CI build still needs device-side Vulkan loader validation.
- Do not install a custom driver globally or overwrite `/vendor`. Keep it app-private and retain Android's stock driver as fallback.
- The POCO F6's Snapdragon 8s Gen 3 uses Adreno 735; Turnip support and performance must be confirmed on-device.

## First-boot acceptance gates

Do not claim Hatred runs until all these checks pass on the phone:

1. Verify archive checksums and ELF architectures.
2. Extract guest rootfs into app-private executable storage, not shared `/sdcard`.
3. Run `wine --version` through Box64 with the guest x86_64 loader.
4. Create a clean 64-bit Wine prefix.
5. Confirm Android Vulkan loader can enumerate the selected Turnip device without replacing system drivers.
6. Install DXVK into that prefix and inspect DXVK logs.
7. Launch `Hatred-Win64-Shipping.exe` from the user's legally obtained game files.
8. Capture crash logs, GPU logs and frame-time/performance data.

M005 currently adds reproducible build workflows and artifact verification. It does not yet include a complete Android APK/JNI process launcher or prove a Hatred first boot.

## M005.1 — Android SDK setup fix

The first Turnip workflow run failed before Mesa configuration. The log shows `sdkmanager` attempted to install the obsolete SDK package `tools` and returned `Warning: Failed to find package 'tools'`, then exited with code 1.

The workflow now uses `android-actions/setup-android@v4` with only `platform-tools`. Current setup-android documentation explains that Google's deprecated `tools` package is no longer served; command-line utilities including `sdkmanager` are already provided by the action. The workflow then explicitly installs and verifies NDK `28.2.13676358`.

This patch addresses the observed SDK setup failure only. It does not claim that later Mesa/Turnip configuration or compilation will necessarily succeed.

## M005.2 — Mesa upstream repository URL fix

The Turnip job failed at source checkout because the workflow pointed `actions/checkout` at `github.com/mesa3d/mesa`, which is not the official Mesa source repository. Mesa's own repository documentation identifies `https://gitlab.freedesktop.org/mesa/mesa.git` as the upstream source. The workflow now clones the requested Mesa tag directly from that official GitLab repository with a shallow clone.

The `mesa-26.3.1` tag exists in the Mesa release history. This fix addresses the observed checkout failure; Meson configuration and Android cross-compilation remain unverified until the next CI run.

## M005.3 — Clone command quoting fix

The prior workflow emitted a literal backslash as a separate argument in the shell command, so Git interpreted `\\` as the repository argument and failed with `fatal: repository '\\' does not exist`. The Mesa clone is now a single shell line, avoiding line-continuation escaping entirely. This addresses the observed shell parsing error; Mesa checkout and subsequent build stages still need a fresh CI run.

## M005.4 — Meson minimum version fix

The Turnip job reached Meson configuration but failed because Ubuntu's packaged Meson was 1.3.2 while the checked-out Mesa source requires Meson >= 1.5.0. The workflow now upgrades the user-installed Meson to a version >=1.5.0 and <2.0, prepends `$HOME/.local/bin` to PATH in the installation step, prints the selected executable/version, and asserts the Python package version. This addresses the reported version mismatch; later Mesa configuration options may still need adjustment.

## M005.5 — Meson version-check correction

The Meson installation succeeded and selected Meson 1.12.1. The workflow then failed only because it tried to read `mesonbuild.__version__`, which is not exposed by the installed Python package. The check now obtains the version from the actual executable (`meson --version`) and compares its major/minor components against the required minimum 1.5.0. It also prints `pip show meson` for diagnostics. This fixes the observed validation-script error; Mesa configuration and compilation are still pending.

## M006 — Turnip workflow audit

This revision replaces the previous Turnip job with a smaller workflow aligned to Mesa's documented Android Meson cross-build recipe.

Changes:
- Keeps the official Mesa GitLab upstream and the fixed one-line clone syntax.
- Installs Meson, Ninja, Mako and PyYAML explicitly through pip; validates actual executables.
- Installs and verifies the pinned Android NDK compiler and LLVM archiver.
- Uses the documented Android cross-build options: Android platform, SDK level, android-stub, disabled android-libbacktrace/EGL, no Gallium drivers, Freedreno Vulkan and KGSL.
- Removes unverified/unused Meson options from the old invocation (`shared-glapi`, `build-tests`) and removes the fragile Python `mesonbuild.__version__` check.
- Uses `meson compile`, locates the output shared object instead of assuming one build-tree path, then validates ELF64/AArch64 before packaging.

This is a workflow/configuration audit, not a claim that CI has passed. The first run after this change is the test of Mesa tag availability and its exact Meson configuration. If Mesa 26.3.1 changes required dependencies/options, the configure log will identify the next specific issue.

## M006.1 — Missing glslangValidator dependency

The M006 Meson configuration now reaches Mesa 26.3.1 but fails because the build-host program `glslangValidator` is not installed. This is a host-side shader-tool dependency, not an Android NDK compiler issue. The workflow now installs Ubuntu packages `glslang-tools` and `spirv-tools` and verifies `glslangValidator` and `spirv-as` before configuring Mesa. This addresses the exact missing-program error; subsequent Mesa dependency checks may reveal further required host tools.

## M006.2 — Android libarchive OpenSSL cross-build fix

The first actual Ninja compilation started (844 build steps were generated) and failed at bundled `libarchive-3.7.2/libarchive/archive_cryptor.c`: `openssl/evp.h` was missing. The compile command shows an Android NDK compiler but host include paths such as `/usr/include/libxml2`, indicating the bundled subproject detected host-side dependencies during this cross-build. The OpenSSL crypto feature is optional for the Turnip driver build and is not required by the Vulkan driver itself.

The workflow now inspects generated config headers under `build-turnip/subprojects`, and only in libarchive's generated `config.h` changes `HAVE_LIBCRYPTO` from enabled to undefined before compilation. It fails safely if no matching config is found or if the match is outside libarchive. This prevents libarchive from including host OpenSSL headers or compiling its OpenSSL-specific crypto path. It does not remove OpenSSL from Wine or from the Android system; it disables only optional libarchive archive-encryption support in this Mesa build.

The earlier log's `lxml or rnc2rng missing, skipping validation` message is informational and was not the build-stopping error. The actual fatal error was the missing OpenSSL header. Next CI run must confirm that the generated config header is found and that Ninja proceeds past libarchive.

## M006.3 — Disable libarchive OpenSSL backend macros

The previous M006.2 patch disabled only `HAVE_LIBCRYPTO`, but the next log still shows `archive_digest.c` including `archive_openssl_evp_private.h`. That means libarchive's per-algorithm OpenSSL backend macros (for example `ARCHIVE_CRYPTO_*_OPENSSL`) remained enabled in its generated config. M006.3 now scans only generated `config.h` files under the bundled libarchive build directory and comments out `HAVE_LIBCRYPTO`, `HAVE_OPENSSL_*`, and `ARCHIVE_CRYPTO_*_OPENSSL` definitions. It fails safely if no generated config or no matching OpenSSL feature macros are found, and verifies that none remain enabled. This disables only optional libarchive OpenSSL crypto support for the Android cross-build; it does not affect Wine's OpenSSL or the Android system.
