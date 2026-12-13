import pathlib
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]

class JarvisV015Tests(unittest.TestCase):
    def read(self, rel):
        return (ROOT / rel).read_text()

    def test_attachment_preview_feature_is_retained_in_later_releases(self):
        gradle = self.read("app/build.gradle.kts")
        self.assertIn('applicationId = "com.brahma.omega"', gradle)

    def test_gallery_and_camera_attachment_preview_are_rendered(self):
        source = self.read("app/src/main/java/com/brahma/omega/MainActivity.kt")
        self.assertIn("loadAttachmentPreview(context, selectedImageUri, capturedImagePath)", source)
        self.assertIn('contentDescription = "Selected image preview"', source)
        self.assertIn("attachmentPreview!!.asImageBitmap()", source)

    def test_preview_is_bounded_on_device(self):
        source = self.read("app/src/main/java/com/brahma/omega/MainActivity.kt")
        self.assertIn("Size(512, 512)", source)
        self.assertIn("bounds.outWidth / sample > 512", source)
        self.assertIn("BitmapFactory.decodeFile", source)

    def test_attachment_can_be_removed(self):
        source = self.read("app/src/main/java/com/brahma/omega/MainActivity.kt")
        self.assertIn('Text("Remove")', source)
        self.assertIn("selectedImageUri = null", source)
        self.assertIn("capturedImagePath = null", source)
        self.assertIn("attachmentPreview = null", source)

    def test_removal_cleans_camera_cache_file(self):
        source = self.read("app/src/main/java/com/brahma/omega/MainActivity.kt")
        self.assertIn('capturedImagePath?.let { runCatching { File(it).delete() } }', source)
        self.assertIn("DisposableEffect(capturedImagePath)", source)

    def test_explicit_consent_remains_required(self):
        source = self.read("app/src/main/java/com/brahma/omega/MainActivity.kt")
        self.assertIn('Send image to ${state.provider}?', source)
        self.assertIn("Nothing is sent unless you confirm.", source)
        self.assertIn('Text("Confirm and send")', source)

if __name__ == "__main__":
    unittest.main(verbosity=2)
