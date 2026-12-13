import pathlib
import unittest
ROOT = pathlib.Path(__file__).resolve().parents[1]
class JarvisV011Tests(unittest.TestCase):
    def read(self, rel): return (ROOT / rel).read_text()
    def test_fixed_registry_has_only_three_capabilities(self):
        s = self.read("app/src/main/java/com/brahma/omega/evolution/CapabilityRegistry.kt")
        self.assertIn("OPEN_INSTALLED_APP", s)
        self.assertIn("OPEN_HTTPS_URL", s)
        self.assertIn("OPEN_TIMER_UI", s)
        self.assertIn("Unknown capability ID", s)
        self.assertEqual(s.count("CapabilitySpec(CapabilityId."), 3)
    def test_dispatch_requires_confirmation_and_registry_match(self):
        s = self.read("app/src/main/java/com/brahma/omega/evolution/SkillExecutionEngine.kt")
        self.assertIn("require(ownerConfirmed)", s)
        self.assertIn("spec.id == prepared.capabilityId", s)
        self.assertIn("validateHttps", s)
        self.assertIn("1..86400", s)
    def test_viewmodel_routes_through_engine(self):
        s = self.read("app/src/main/java/com/brahma/omega/evolution/EvolutionViewModel.kt")
        self.assertIn("skillEngine.prepare(it)", s)
        self.assertIn("skillEngine.dispatch(prepared, ownerConfirmed)", s)
        self.assertIn("skill.steps.map { skillEngine.prepare(it) }", s)
        self.assertIn("preparedSteps.forEachIndexed", s)
        self.assertNotIn("AlarmClock.ACTION_SET_TIMER", s)
    def test_execution_records_are_encrypted(self):
        s = self.read("app/src/main/java/com/brahma/omega/evolution/JarvisBrainRepository.kt")
        self.assertIn("recordSkillExecution", s)
        self.assertIn('cipher.encrypt(payload.toByteArray(), "skill-execution:$id")', s)
        vm = self.read("app/src/main/java/com/brahma/omega/evolution/EvolutionViewModel.kt")
        self.assertIn("brainRepository.recordSkillExecution", vm)
    def test_dialog_passes_explicit_confirmation(self):
        s = self.read("app/src/main/java/com/brahma/omega/evolution/EvolutionLab.kt")
        self.assertIn("ownerConfirmed = true", s)
    def test_release_version(self):
        s = self.read("app/build.gradle.kts")
        self.assertRegex(s, r'versionName = "0\.[0-9]+\.0"')
        self.assertRegex(s, r"versionCode = 1[0-9]+")
if __name__ == "__main__": unittest.main(verbosity=2)
