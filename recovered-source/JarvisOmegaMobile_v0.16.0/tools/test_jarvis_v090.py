import pathlib
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]

class JarvisV090Tests(unittest.TestCase):
    def read(self, rel):
        return (ROOT / rel).read_text()

    def test_product_identity_and_upgrade_compatibility(self):
        manifest = self.read("app/src/main/AndroidManifest.xml")
        gradle = self.read("app/build.gradle.kts")
        settings = self.read("settings.gradle.kts")
        self.assertIn('android:label="JARVIS Ω"', manifest)
        self.assertIn('applicationId = "com.brahma.omega"', gradle)
        self.assertIn('applicationId = "com.brahma.omega"', gradle)
        self.assertIn('rootProject.name = "JarvisOmegaMobile"', settings)

    def test_workspace_is_data_only_and_private(self):
        source = self.read("app/src/main/java/com/brahma/omega/evolution/AgentBrainWorkspace.kt")
        self.assertIn('File(context.filesDir, "jarvis/agent_brain")', source)
        self.assertIn("never loads or executes code", source)
        self.assertIn("safeChild", source)
        self.assertIn("canonicalPath", source)

    def test_workspace_hashes_and_atomic_writes(self):
        source = self.read("app/src/main/java/com/brahma/omega/evolution/AgentBrainWorkspace.kt")
        self.assertIn("MessageDigest.getInstance", source)
        self.assertIn("stream.fd.sync()", source)
        self.assertIn("StandardCopyOption.ATOMIC_MOVE", source)
        self.assertIn("verifyManifest()", source)
        self.assertIn("StandardCopyOption.ATOMIC_MOVE", source)
        self.assertIn("if (artifact.active)", source)

    def test_encrypted_archive_remains_authoritative(self):
        source = self.read("app/src/main/java/com/brahma/omega/evolution/EncryptedAgentHarnessStore.kt")
        save_body = source.split("@Synchronized fun save(snapshot: AgentHarnessSnapshot)", 1)[1]
        save_body = save_body.split("@Synchronized fun verifyWorkspaceMirror()", 1)[0]
        self.assertIn("encrypted SharedPreferences archive", save_body)
        self.assertNotIn("AgentBrainWorkspace(appContext).mirror(", save_body)
        self.assertIn("verifyWorkspaceMirror()", source)
        self.assertIn("AgentBrainWorkspace(appContext).verifyManifest()", source)

    def test_workspace_has_explicit_bounds(self):
        source = self.read("app/src/main/java/com/brahma/omega/evolution/AgentBrainWorkspace.kt")
        self.assertIn("MAX_ARTIFACT_BYTES", source)
        self.assertIn("MAX_MANIFEST_BYTES", source)
        self.assertIn("AgentHarnessPolicy.MAX_ARTIFACTS", source)

if __name__ == "__main__":
    unittest.main(verbosity=2)
