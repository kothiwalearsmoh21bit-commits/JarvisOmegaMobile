import pathlib
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]

class JarvisV012Tests(unittest.TestCase):
    def read(self, rel):
        return (ROOT / rel).read_text()

    def test_version_and_camera_dependency(self):
        gradle = self.read("app/build.gradle.kts")
        self.assertRegex(gradle, r"versionCode = 1[0-9]+")
        self.assertRegex(gradle, r'versionName = "0\.[0-9]+\.0"')
        self.assertIn('androidx.camera:camera-camera2:1.4.1', gradle)
        self.assertIn('androidx.camera:camera-lifecycle:1.4.1', gradle)

    def test_camera_requires_runtime_permission_and_optional_hardware(self):
        manifest = self.read("app/src/main/AndroidManifest.xml")
        self.assertIn('android.permission.CAMERA', manifest)
        self.assertIn('android.hardware.camera.any', manifest)
        self.assertIn('android:required="false"', manifest)

    def test_camera_capture_is_explicit_and_local(self):
        source = self.read("app/src/main/java/com/brahma/omega/MainActivity.kt")
        self.assertIn('CameraCaptureDialog(', source)
        self.assertIn('Camera permission denied', source)
        self.assertIn('Capture locally', source)
        self.assertIn('context.cacheDir, "jarvis_camera"', source)
        self.assertIn('not sent to your AI provider', source)
        self.assertNotIn('FileProvider', source)

    def test_camera_is_lifecycle_bound(self):
        source = self.read("app/src/main/java/com/brahma/omega/MainActivity.kt")
        self.assertIn('bindToLifecycle(lifecycleOwner', source)
        self.assertIn('provider?.unbindAll()', source)

    def test_partial_voice_transcripts_are_enabled_and_bounded(self):
        source = self.read("app/src/main/java/com/brahma/omega/voice/VoiceController.kt")
        self.assertIn('EXTRA_PARTIAL_RESULTS, true', source)
        self.assertIn('partial.take(240)', source)
        self.assertIn('onPartialResult("")', source)

    def test_voice_is_stopped_on_background(self):
        source = self.read("app/src/main/java/com/brahma/omega/MainActivity.kt")
        self.assertIn('voice.stopListening()', source)
        self.assertIn('voice.stopSpeaking()', source)
        self.assertIn('Lifecycle.Event.ON_STOP', source)

    def test_no_wake_word_or_background_camera_service(self):
        manifest = self.read("app/src/main/AndroidManifest.xml")
        source = self.read("app/src/main/java/com/brahma/omega/MainActivity.kt")
        self.assertNotIn('android.permission.FOREGROUND_SERVICE_CAMERA', manifest)
        self.assertNotIn('WakeWordService', source)
        self.assertNotIn('startForegroundService', source)

if __name__ == "__main__":
    unittest.main(verbosity=2)
