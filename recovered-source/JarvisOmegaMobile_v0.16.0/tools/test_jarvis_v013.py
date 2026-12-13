import pathlib
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]

class JarvisV013Tests(unittest.TestCase):
    def read(self, rel):
        return (ROOT / rel).read_text()

    def test_version_increment(self):
        gradle = self.read("app/build.gradle.kts")
        self.assertRegex(gradle, r"versionCode = 1[0-9]+")
        self.assertRegex(gradle, r'versionName = "0\.[0-9]+\.0"')

    def test_supported_image_mime_and_size_are_bounded(self):
        source = self.read("app/src/main/java/com/brahma/omega/data/ChatRepository.kt")
        self.assertIn('image/jpeg', source)
        self.assertIn('image/png', source)
        self.assertIn('image/webp', source)
        self.assertIn('6 * 1024 * 1024', source)

    def test_gemini_uses_inline_image_payload(self):
        source = self.read("app/src/main/java/com/brahma/omega/data/ChatRepository.kt")
        self.assertIn('inline_data', source)
        self.assertIn('mime_type', source)
        self.assertIn('Base64.encodeToString', source)

    def test_openrouter_uses_multimodal_content_array(self):
        source = self.read("app/src/main/java/com/brahma/omega/data/ChatRepository.kt")
        self.assertIn('image_url', source)
        self.assertIn('data:${image.mimeType};base64,', source)

    def test_image_requires_explicit_ui_consent(self):
        source = self.read("app/src/main/java/com/brahma/omega/MainActivity.kt")
        self.assertIn('Send image to ${state.provider}?', source)
        self.assertIn('Nothing is sent unless you confirm.', source)
        self.assertIn('Text("Confirm and send")', source)

    def test_picker_reads_bounded_supported_image(self):
        source = self.read("app/src/main/java/com/brahma/omega/MainActivity.kt")
        self.assertIn('imagePicker.launch("image/*")', source)
        self.assertIn('Choose a JPEG, PNG or WebP image.', source)
        self.assertIn('total <= 6 * 1024 * 1024', source)

    def test_viewmodel_routes_image_to_provider_without_action_execution(self):
        source = self.read("app/src/main/java/com/brahma/omega/data/ChatViewModel.kt")
        self.assertIn('fun sendImage(text: String, image: ProviderImage)', source)
        self.assertIn('image = image', source)
        self.assertIn('LocalCommandParser.parseOpenApp(prompt)', source)

    def test_camera_capture_still_local_only(self):
        source = self.read("app/src/main/java/com/brahma/omega/MainActivity.kt")
        self.assertIn('CAMERA IMAGE', source)
        self.assertIn('Nothing is sent unless you confirm.', source)
        self.assertIn('Camera is active only while this dialog is open', source)
        self.assertIn('loadProviderImageFile(File(cameraPath!!))', source)

if __name__ == "__main__":
    unittest.main(verbosity=2)
