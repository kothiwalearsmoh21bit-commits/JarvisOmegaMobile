import pathlib
import unittest
import xml.etree.ElementTree as ET

ROOT = pathlib.Path(__file__).resolve().parents[1]

class JarvisV016ReleasePipelineTests(unittest.TestCase):
    def read(self, rel):
        return (ROOT / rel).read_text(encoding="utf-8")

    def test_release_version_and_package_identity(self):
        gradle = self.read("app/build.gradle.kts")
        self.assertIn('applicationId = "com.brahma.omega"', gradle)
        self.assertIn('versionCode = 17', gradle)
        self.assertIn('versionName = "0.16.0"', gradle)
        self.assertIn('minSdk = 30', gradle)

    def test_manifest_is_well_formed(self):
        ET.parse(ROOT / "app/src/main/AndroidManifest.xml")

    def test_ci_workflow_is_project_named_and_least_privilege(self):
        workflow = self.read(".github/workflows/android.yml")
        self.assertIn("JARVIS Omega Mobile Android CI", workflow)
        self.assertIn("contents: read", workflow)
        self.assertNotIn("contents: write", workflow)
        self.assertNotIn("Brahma Omega 0.8.0", workflow)

    def test_ci_runs_full_python_regression_suite(self):
        workflow = self.read(".github/workflows/android.yml")
        self.assertIn("python -m unittest discover -s tools -p 'test_*.py' -v", workflow)

    def test_ci_compiles_and_runs_android_unit_tests(self):
        workflow = self.read(".github/workflows/android.yml")
        self.assertIn("gradle --no-daemon testDebugUnitTest", workflow)
        self.assertIn("gradle --no-daemon assembleDebug", workflow)

    def test_ci_uploads_only_debug_apk_artifact(self):
        workflow = self.read(".github/workflows/android.yml")
        self.assertIn("app/build/outputs/apk/debug/app-debug.apk", workflow)
        self.assertIn("retention-days: 14", workflow)

    def test_ci_is_triggered_manually_and_on_relevant_main_changes(self):
        workflow = self.read(".github/workflows/android.yml")
        self.assertIn("workflow_dispatch:", workflow)
        self.assertIn("branches: [ main ]", workflow)
        self.assertIn("'app/**'", workflow)

if __name__ == "__main__":
    unittest.main(verbosity=2)
