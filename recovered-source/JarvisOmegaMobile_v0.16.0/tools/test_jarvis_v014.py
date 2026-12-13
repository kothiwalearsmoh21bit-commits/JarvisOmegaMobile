import pathlib
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]

class JarvisV014Tests(unittest.TestCase):
    def read(self, rel):
        return (ROOT / rel).read_text()

    def test_version_increment(self):
        gradle = self.read("app/build.gradle.kts")
        self.assertRegex(gradle, r"versionCode = 1[0-9]+")
        self.assertRegex(gradle, r'versionName = "0\.[0-9]+\.0"')

    def test_camera_capture_can_be_selected_for_chat(self):
        source = self.read("app/src/main/java/com/brahma/omega/MainActivity.kt")
        self.assertIn("capturedImagePath != null", source)
        self.assertIn('CAMERA IMAGE', source)
        self.assertIn("loadProviderImageFile(File(cameraPath!!))", source)

    def test_camera_upload_requires_same_explicit_provider_consent(self):
        source = self.read("app/src/main/java/com/brahma/omega/MainActivity.kt")
        self.assertIn('Send image to ${state.provider}?', source)
        self.assertIn("Nothing is sent unless you confirm.", source)
        self.assertIn('Text("Confirm and send")', source)
        self.assertIn("vm.sendImage(prompt, image)", source)

    def test_camera_file_reader_is_jpeg_and_bounded(self):
        source = self.read("app/src/main/java/com/brahma/omega/MainActivity.kt")
        self.assertIn('ProviderImage("image/jpeg", bytes)', source)
        self.assertIn('file.length() in 1..(6L * 1024L * 1024L)', source)
        self.assertIn('total <= 6 * 1024 * 1024', source)

    def test_camera_remains_foreground_only(self):
        source = self.read("app/src/main/java/com/brahma/omega/MainActivity.kt")
        self.assertIn("provider?.bindToLifecycle(lifecycleOwner", source)
        self.assertIn("provider?.unbindAll()", source)
        self.assertNotIn("FOREGROUND_SERVICE", self.read("app/src/main/AndroidManifest.xml"))

    def test_camera_file_is_cleaned_after_successful_read_and_send(self):
        source = self.read("app/src/main/java/com/brahma/omega/MainActivity.kt")
        self.assertIn('cameraPath?.let { withContext(Dispatchers.IO) { runCatching { File(it).delete() } } }', source)

if __name__ == "__main__":
    unittest.main(verbosity=2)
