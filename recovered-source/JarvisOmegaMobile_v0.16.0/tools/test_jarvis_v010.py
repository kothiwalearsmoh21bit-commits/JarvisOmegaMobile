import pathlib
import unittest
ROOT = pathlib.Path(__file__).resolve().parents[1]
class JarvisV010Tests(unittest.TestCase):
    def read(self, rel): return (ROOT / rel).read_text()
    def test_room_dependencies_remain_present(self):
        g = self.read("app/build.gradle.kts")
        self.assertIn('androidx.room:room-runtime:2.6.1', g)
        self.assertIn('androidx.room:room-ktx:2.6.1', g)
        self.assertIn('androidx.room:room-runtime:2.6.1', g)
        self.assertIn('androidx.room:room-ktx:2.6.1', g)
    def test_room_has_encrypted_payload_tables(self):
        s = self.read("app/src/main/java/com/brahma/omega/evolution/JarvisBrainDatabase.kt")
        for table in ["agent_artifacts", "change_proposals", "telemetry_events", "memory_facts", "skill_executions", "approval_receipts", "rejected_candidates", "brain_migration_state"]:
            self.assertIn(f'@Entity(tableName = "{table}")', s)
        self.assertIn("encryptedPayload: ByteArray", s)
    def test_payload_crypto_uses_keystore_and_gcm(self):
        s = self.read("app/src/main/java/com/brahma/omega/evolution/BrainPayloadCipher.kt")
        self.assertIn('KeyStore.getInstance("AndroidKeyStore")', s)
        self.assertIn('AES/GCM/NoPadding', s)
        self.assertIn('cipher.updateAAD', s)
    def test_migration_is_transactional_and_non_destructive(self):
        s = self.read("app/src/main/java/com/brahma/omega/evolution/JarvisBrainRepository.kt")
        self.assertIn("db.withTransaction", s)
        self.assertIn("cipher.decrypt(row.encryptedPayload", s)
        self.assertIn("approvalReceiptCount()", s)
        self.assertIn("rejectedCandidateCount()", s)
        self.assertIn("verifyExistingPayloads(snapshot)", s)
        self.assertIn("archiveSha256", s)
        self.assertIn("Legacy encrypted SharedPreferences archive", self.read("RELEASE_NOTES.txt"))
        self.assertIn("migrateLegacyArchive", self.read("app/src/main/java/com/brahma/omega/MainActivity.kt"))
    def test_memory_requires_approval_and_encrypts(self):
        s = self.read("app/src/main/java/com/brahma/omega/evolution/JarvisBrainRepository.kt")
        self.assertIn("require(ownerApproved)", s)
        self.assertIn('cipher.encrypt(json.toByteArray(), "memory:${fact.id}")', s)
        self.assertIn("softDeleteMemoryFact", s)
    def test_startup_migration_status_is_visible(self):
        s = self.read("app/src/main/java/com/brahma/omega/MainActivity.kt")
        self.assertIn("BRAIN CHECKING", s)
        self.assertIn("BRAIN SYNCED", s)
        self.assertIn("BRAIN MIGRATION ERROR", s)
        self.assertIn("BRAIN SYNCED", s)
    def test_package_identity_preserved(self):
        g = self.read("app/build.gradle.kts")
        self.assertIn('applicationId = "com.brahma.omega"', g)
if __name__ == "__main__": unittest.main(verbosity=2)
