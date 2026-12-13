import pathlib
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]
APP = ROOT / "app/src/main/java/com/brahma/omega"

class GeminiProviderRecoveryTests(unittest.TestCase):
    def test_current_default_uses_supported_flash_lite_model(self):
        vm = (APP / "data/ChatViewModel.kt").read_text(encoding="utf-8")
        ui = (APP / "MainActivity.kt").read_text(encoding="utf-8")
        self.assertIn('DEFAULT_GEMINI_MODEL = "gemini-3.5-flash-lite"', vm)
        self.assertIn('val model: String = "gemini-3.5-flash-lite"', vm)
        self.assertIn('model = "gemini-3.5-flash-lite"', ui)

    def test_only_legacy_default_is_migrated(self):
        vm = (APP / "data/ChatViewModel.kt").read_text(encoding="utf-8")
        self.assertIn('savedModel == LEGACY_GEMINI_MODEL', vm)
        self.assertIn('savedProvider == "Gemini"', vm)
        self.assertIn('prefs.edit().putString("model", initialModel).apply()', vm)

    def test_gemini_connection_test_performs_generation_not_only_model_listing(self):
        repo = (APP / "data/ChatRepository.kt").read_text(encoding="utf-8")
        ui = (APP / "MainActivity.kt").read_text(encoding="utf-8")
        self.assertIn('fun testGeminiConnection(model: String, apiKey: String)', repo)
        self.assertIn('sendGemini(', repo)
        self.assertIn('put("maxOutputTokens", maxOutputTokens)', repo)
        self.assertIn('Test Gemini API', ui)

    def test_flash_lite_request_omits_unsupported_custom_temperature(self):
        repo = (APP / "data/ChatRepository.kt").read_text(encoding="utf-8")
        start = repo.index("private fun sendGemini(")
        end = repo.index("private fun sendOpenRouter(", start)
        gemini_request = repo[start:end]
        self.assertIn('put("maxOutputTokens", maxOutputTokens)', gemini_request)
        self.assertNotIn('put("temperature"', gemini_request)

    def test_provider_error_response_is_bounded(self):
        repo = (APP / "data/ChatRepository.kt").read_text(encoding="utf-8")
        self.assertIn("MAX_ERROR_BODY_BYTES = 8 * 1024", repo)
        self.assertIn("connection.errorStream", repo)
        self.assertIn("ProviderHttpException.from", repo)

    def test_provider_request_id_headers_are_checked(self):
        repo = (APP / "data/ChatRepository.kt").read_text(encoding="utf-8")
        self.assertIn('"x-goog-request-id"', repo)
        self.assertIn('"x-request-id"', repo)
        self.assertIn('"cf-ray"', repo)

    def test_diagnostics_redact_google_api_keys_and_bound_messages(self):
        diag = (APP / "data/ProviderHttpException.kt").read_text(encoding="utf-8")
        self.assertIn('AIza[0-9A-Za-z_-]{20,}', diag)
        self.assertIn("MAX_DETAIL_CHARS = 400", diag)
        self.assertIn("MAX_ERROR_CHARS = 1000", diag)

if __name__ == "__main__":
    unittest.main(verbosity=2)
