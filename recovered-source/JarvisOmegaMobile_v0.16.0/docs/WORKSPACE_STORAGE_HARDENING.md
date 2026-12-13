# Workspace storage hardening — v0.17 increment

Status: implemented in source; CI and device verification pending.

## Finding

The encrypted agent-harness archive is persisted in Android SharedPreferences using AES-GCM and an Android Keystore key. The previous save path then best-effort mirrored artifact bodies and metadata as plaintext under:

`filesDir/jarvis/agent_brain/`

That directory is app-private and Android backup is disabled, but this duplicate does not receive the archive's AES-GCM protection. It is unnecessary for the current runtime because the versioned archive is the source of truth and the mirror is not wired as a runtime execution surface.

## Change

- New calls to `EncryptedAgentHarnessStore.save()` no longer create or update plaintext workspace mirror files.
- The encrypted archive remains the sole source of truth.
- The legacy `verifyWorkspaceMirror()` method remains available as a read-only integrity check for installations that already have a mirror.
- No existing files or directories are deleted, overwritten, or migrated. This is intentional: automatically deleting legacy plaintext could destroy user data or exports.
- No automatic import of legacy mirror content is performed. The encrypted archive remains authoritative.

## Existing installations and owner action

Older installations may still contain plaintext files from earlier saves. This change stops future automatic mirror writes but does not remove those files. A future explicit owner-facing export/cleanup workflow should:
1. enumerate exactly which legacy files exist;
2. show the owner the affected paths and data categories;
3. offer an encrypted export/backup first;
4. request explicit confirmation for deletion;
5. verify the encrypted archive independently;
6. log the operation and preserve a recoverable backup until the owner confirms cleanup.

Until that workflow exists, legacy files remain untouched.

## Verification

The Python source-contract tests assert that the save method no longer invokes the plaintext mirror, that legacy storage deletion is absent, and that read-only verification remains available. Android unit/build CI must also pass. This is not a physical-device or forensic data-remanence test.
