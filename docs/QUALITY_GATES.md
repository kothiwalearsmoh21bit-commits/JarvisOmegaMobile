# Quality Gates

| Gate | Required evidence |
|---|---|
| Format/static checks | Clean, reproducible tool output on the target commit |
| Unit tests | All required tests pass; skipped tests are explained |
| Android compilation | Debug and release variants compile |
| APK validation | Package, SDK levels, manifest and signature inspected |
| Security checks | Dependency/license inventory, secret scan, permission review, network policy review |
| CI | Required jobs pass on exact commit |
| Device acceptance | Install, upgrade, uninstall, offline, lifecycle, permissions, network failure, cancellation and recovery tested on physical hardware |
| Release | Signed artifact, provenance, checksums, release notes and rollback instructions |

A passing source-contract test does not prove the Android app compiles. A successful build does not prove real-device behavior. A debug APK is not a production release.
