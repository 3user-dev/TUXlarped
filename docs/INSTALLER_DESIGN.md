# Runtime Installer M002

`RuntimeInstaller::installDirectory` installs one prepared component payload into `<runtimeRoot>/<componentId>`.

Guarantees:
- component ID allowlist (`A-Z`, `a-z`, `0-9`, `_`, `-`)
- source must be a directory
- relative symlinks that stay inside the payload are kept (rootfs needs them); absolute symlinks, links leaving the payload and special files are rejected
- payload is copied into a staging directory
- caller-supplied validator must approve staged content before activation
- current component is moved to backup before activation
- failed activation attempts rollback
- failed validation leaves the currently active component unchanged

Important:
- The validator callback is the cryptographic integrity boundary. It must parse a trusted manifest and verify SHA-256 for every file before returning true.
- This module deliberately does not implement network downloads or trust arbitrary archives.
- Staging/backup directories are intentionally not auto-recovered after process death. A later recovery routine must inspect them and choose a safe action rather than guessing.
- Filesystem rename atomicity is guaranteed only within the same filesystem; staging and destination are both created under runtimeRoot.

This is a portable C++ core module. Android JNI wiring and a production SHA-256 manifest verifier are still required.
