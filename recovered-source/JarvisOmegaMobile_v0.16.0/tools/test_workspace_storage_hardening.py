import pathlib
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]
APP = ROOT / "app/src/main/java/com/brahma/omega"


class WorkspaceStorageHardeningTests(unittest.TestCase):
    def test_encrypted_archive_save_does_not_create_plaintext_mirror(self):
        source = (APP / "evolution/EncryptedAgentHarnessStore.kt").read_text(encoding="utf-8")
        save_body = source.split("@Synchronized fun save(snapshot: AgentHarnessSnapshot)", 1)[1]
        save_body = save_body.split("@Synchronized fun verifyWorkspaceMirror()", 1)[0]
        self.assertNotIn("AgentBrainWorkspace(appContext).mirror(", save_body)
        self.assertIn("encrypted SharedPreferences archive", save_body)

    def test_legacy_workspace_is_not_deleted_by_storage_hardening(self):
        workspace = (APP / "evolution/AgentBrainWorkspace.kt").read_text(encoding="utf-8")
        self.assertNotIn("deleteRecursively(", workspace)
        self.assertNotIn("active.delete(", workspace)
        self.assertNotIn("versions.delete(", workspace)

    def test_legacy_mirror_verification_remains_available_read_only(self):
        source = (APP / "evolution/EncryptedAgentHarnessStore.kt").read_text(encoding="utf-8")
        self.assertIn("fun verifyWorkspaceMirror(): Boolean", source)
        self.assertIn("AgentBrainWorkspace(appContext).verifyManifest()", source)


if __name__ == "__main__":
    unittest.main(verbosity=2)
