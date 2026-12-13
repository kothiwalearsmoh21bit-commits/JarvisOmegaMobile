import pathlib
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]

class SourceSafetyTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.manifest = (ROOT / 'app/src/main/AndroidManifest.xml').read_text()
        cls.repository = (ROOT / 'app/src/main/java/com/brahma/omega/data/ChatRepository.kt').read_text()
        cls.viewmodel = (ROOT / 'app/src/main/java/com/brahma/omega/data/ChatViewModel.kt').read_text()
        cls.vault = (ROOT / 'app/src/main/java/com/brahma/omega/security/KeyVault.kt').read_text()
        cls.ui = (ROOT / 'app/src/main/java/com/brahma/omega/MainActivity.kt').read_text()
        cls.voice = (ROOT / 'app/src/main/java/com/brahma/omega/voice/VoiceController.kt').read_text()
        cls.history = (ROOT / 'app/src/main/java/com/brahma/omega/data/EncryptedChatHistoryStore.kt').read_text()

    def test_android_11_minimum(self):
        gradle = (ROOT / 'app/build.gradle.kts').read_text()
        self.assertIn('minSdk = 30', gradle)

    def test_cleartext_disabled(self):
        self.assertIn('android:usesCleartextTraffic="false"', self.manifest)

    def test_backup_disabled(self):
        self.assertIn('android:allowBackup="false"', self.manifest)

    def test_only_required_permissions_declared(self):
        import re
        permissions = re.findall(r'<uses-permission[^>]+android:name="([^"]+)"', self.manifest)
        self.assertEqual(permissions, ['android.permission.INTERNET', 'android.permission.RECORD_AUDIO', 'android.permission.CAMERA'])

    def test_gemini_key_not_in_url(self):
        self.assertIn('"x-goog-api-key" to key', self.repository)
        self.assertNotIn('?key=', self.repository)

    def test_redirects_disabled(self):
        self.assertIn('instanceFollowRedirects = false', self.repository)

    def test_response_size_bounded(self):
        self.assertIn('MAX_RESPONSE_BYTES = 2 * 1024 * 1024', self.repository)
        self.assertIn('total <= MAX_RESPONSE_BYTES', self.repository)

    def test_stop_disconnects_network(self):
        self.assertIn('activeConnection.getAndSet(null)?.disconnect()', self.repository)
        self.assertIn('repository.cancelCurrent()', self.viewmodel)
        self.assertIn('vm.stop()', self.ui)

    def test_keystore_aes_gcm(self):
        self.assertIn('AES/GCM/NoPadding', self.vault)
        self.assertIn('AndroidKeyStore', self.vault)

    def test_microphone_permission_is_declared_only_for_user_requested_voice(self):
        self.assertIn('android.permission.RECORD_AUDIO', self.manifest)
        self.assertIn('ActivityResultContracts.RequestPermission()', self.ui)
        self.assertIn('microphonePermission.launch(Manifest.permission.RECORD_AUDIO)', self.ui)

    def test_no_automatic_listening(self):
        self.assertNotIn('startListening()', self.voice.split('fun startListening()', 1)[0])
        self.assertIn('onClick = {', self.ui)
        self.assertIn('voice.startListening()', self.ui)

    def test_voice_stops_when_app_backgrounds(self):
        self.assertIn('Lifecycle.Event.ON_STOP', self.ui)
        self.assertIn('voice.stopListening()', self.ui)

    def test_speech_recognizer_and_tts_are_released(self):
        self.assertIn('recognizer?.destroy()', self.voice)
        self.assertIn('tts?.shutdown()', self.voice)
        self.assertIn('voice.dispose()', self.ui)

    def test_spoken_replies_are_opt_in(self):
        self.assertIn('var speakReplies by remember { mutableStateOf(false) }', self.ui)
        self.assertIn('Switch(checked = speakReplies', self.ui)
        self.assertIn('if (speakReplies', self.ui)

    def test_speech_recognition_query_visibility_declared(self):
        self.assertIn('android.speech.RecognitionService', self.manifest)

    def test_chat_history_uses_a_separate_keystore_aes_gcm_key(self):
        self.assertIn('AndroidKeyStore', self.history)
        self.assertIn('AES/GCM/NoPadding', self.history)
        self.assertIn('brahma_omega_chat_history_v1', self.history)
        self.assertIn('cipher.updateAAD(AAD)', self.history)

    def test_chat_history_is_bounded_and_encrypted_before_storage(self):
        self.assertIn('MAX_MESSAGES = 200', self.history)
        self.assertIn('MAX_PLAINTEXT_BYTES', self.history)
        self.assertIn('Base64.encodeToString(packed, Base64.NO_WRAP)', self.history)
        self.assertNotIn('putString(STORAGE_KEY, array.toString())', self.history)

    def test_corrupt_history_is_not_silently_deleted(self):
        load_body = self.history.split('fun load(): List<ChatMessage>', 1)[1].split('fun save(', 1)[0]
        self.assertNotIn('preferences.edit().remove', load_body)
        self.assertIn('Existing data was preserved', load_body)
        self.assertIn('fun clear()', self.history)

    def test_viewmodel_loads_saves_and_clears_history(self):
        self.assertIn('historyStore.load()', (ROOT / 'app/src/main/java/com/brahma/omega/data/ChatViewModel.kt').read_text())
        self.assertIn('historyStore.save(snapshot)', (ROOT / 'app/src/main/java/com/brahma/omega/data/ChatViewModel.kt').read_text())
        self.assertIn('historyStore.clear()', (ROOT / 'app/src/main/java/com/brahma/omega/data/ChatViewModel.kt').read_text())
        self.assertIn('if (generation == requestGeneration)', (ROOT / 'app/src/main/java/com/brahma/omega/data/ChatViewModel.kt').read_text())
        self.assertIn('historyClearing = true', (ROOT / 'app/src/main/java/com/brahma/omega/data/ChatViewModel.kt').read_text())

    def test_history_deletion_requires_confirmation(self):
        self.assertIn('Delete saved conversations?', self.ui)
        self.assertIn('Delete history', self.ui)
        self.assertIn('showClearHistoryConfirm = true', self.ui)

    def test_no_accessibility_or_device_actions_yet(self):
        self.assertNotIn('AccessibilityService', self.manifest)
        self.assertNotIn('SEND_SMS', self.manifest)
        self.assertNotIn('CALL_PHONE', self.manifest)


    def test_app_launch_is_only_reached_through_explicit_local_command(self):
        parser = (ROOT / 'app/src/main/java/com/brahma/omega/actions/LocalCommand.kt').read_text()
        launcher = (ROOT / 'app/src/main/java/com/brahma/omega/actions/InstalledAppLauncher.kt').read_text()
        self.assertIn('LocalCommandParser.parseOpenApp(prompt)', self.viewmodel)
        self.assertIn('open\\\\s+app', parser)
        self.assertIn('normalize(label) == wanted', launcher)
        self.assertNotIn('functionCall', self.repository)

    def test_app_launch_requires_explicit_ui_selection(self):
        self.assertIn('pendingAppChoices', self.viewmodel)
        self.assertIn('onClick = { onLaunch(app.packageName) }', self.ui)
        self.assertIn('onCancel = vm::cancelPendingAppLaunch', self.ui)

    def test_launcher_query_is_limited_to_launcher_activities(self):
        launcher = (ROOT / 'app/src/main/java/com/brahma/omega/actions/InstalledAppLauncher.kt').read_text()
        self.assertIn('Intent.ACTION_MAIN', launcher)
        self.assertIn('Intent.CATEGORY_LAUNCHER', launcher)
        self.assertIn('android.intent.category.LAUNCHER', self.manifest)

    def test_no_message_sending_or_call_permissions_added(self):
        import re
        permissions = re.findall(r'<uses-permission[^>]+android:name="([^"]+)"', self.manifest)
        self.assertEqual(permissions, ['android.permission.INTERNET', 'android.permission.RECORD_AUDIO', 'android.permission.CAMERA'])

    def test_model_output_is_not_an_action_execution_source(self):
        self.assertIn('text?.take(MAX_RESPONSE_CHARS)', self.repository)
        self.assertIn('LocalCommandParser.parseOpenApp(prompt)', self.viewmodel)
        self.assertNotIn('parseOpenApp(answer)', self.viewmodel)

    def test_evolution_store_uses_android_keystore_authenticated_encryption(self):
        store = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EncryptedEvolutionStore.kt').read_text()
        self.assertIn('AndroidKeyStore', store)
        self.assertIn('AES/GCM/NoPadding', store)
        self.assertIn('cipher.updateAAD(AAD)', store)
        self.assertIn('Existing data was preserved', store)

    def test_evolution_workflow_requires_owner_approval_before_skill_creation(self):
        policy = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EvolutionPolicy.kt').read_text()
        vm = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EvolutionViewModel.kt').read_text()
        self.assertIn('proposal.stage == EvolutionStage.OWNER_APPROVED', policy)
        self.assertIn('EvolutionPolicy.canCreateSkill(proposal)', vm)
        self.assertIn('I approve this plan', (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EvolutionLab.kt').read_text())

    def test_skill_dsl_has_no_dynamic_code_or_shell_actions(self):
        policy = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EvolutionPolicy.kt').read_text()
        models = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EvolutionModels.kt').read_text()
        self.assertIn('enum class SkillAction { OPEN_APP, OPEN_URL, SET_TIMER }', models)
        self.assertIn('MAX_SKILL_STEPS = 5', policy)
        self.assertIn('SkillStepParser.parse(stepLines)', (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EvolutionViewModel.kt').read_text())
        self.assertNotIn('DexClassLoader', policy + models)
        self.assertNotIn('Runtime.getRuntime', policy + models)
        self.assertNotIn('ProcessBuilder', policy + models)

    def test_research_sources_require_https(self):
        policy = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EvolutionPolicy.kt').read_text()
        self.assertIn('uri.scheme.equals("https", ignoreCase = true)', policy)
        self.assertIn('uri.userInfo == null', policy)

    def test_skills_are_disabled_until_separate_activation_and_confirmed_each_run(self):
        vm = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EvolutionViewModel.kt').read_text()
        ui = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EvolutionLab.kt').read_text()
        self.assertIn('enabled = false', vm)
        self.assertIn('fun activateSkill', vm)
        self.assertIn('Run skill:', ui)
        self.assertIn('Run now', ui)

    def test_core_capability_proposals_are_not_self_patched(self):
        vm = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EvolutionViewModel.kt').read_text()
        ui = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EvolutionLab.kt').read_text()
        self.assertIn('do not propose self-patching the running APK', vm)
        self.assertIn('Export approved proposal', ui)
        self.assertNotIn('DexClassLoader', vm + ui)

    def test_evolution_data_is_bounded(self):
        store = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EncryptedEvolutionStore.kt').read_text()
        policy = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EvolutionPolicy.kt').read_text()
        self.assertIn('MAX_PLAINTEXT_BYTES = 512 * 1024', store)
        self.assertIn('MAX_SOURCES = 8', policy)
        self.assertIn('MAX_SKILLS = 100', policy)

    def test_evolution_lab_is_reachable_from_main_ui(self):
        ui = (ROOT / 'app/src/main/java/com/brahma/omega/MainActivity.kt').read_text()
        lab = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EvolutionLab.kt').read_text()
        self.assertIn('showEvolutionLab = true', ui)
        self.assertIn('EvolutionLabDialog(evolutionVm)', ui)
        self.assertIn('Search the web for this request', lab)
        self.assertIn('Generate technical plan', lab)

    def test_evolution_research_and_plan_are_not_claimed_as_automatic_web_crawling(self):
        lab = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EvolutionLab.kt').read_text()
        vm = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EvolutionViewModel.kt').read_text()
        self.assertIn('inspect the results yourself', lab)
        self.assertIn('Do not claim you opened or verified sources', vm)

    def test_evolution_limits_fit_provider_prompt_budget(self):
        policy = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EvolutionPolicy.kt').read_text()
        self.assertIn('MAX_REQUEST_CHARS = 1000', policy)
        self.assertIn('MAX_NOTES_CHARS = 4000', policy)
        self.assertIn('MAX_SOURCES = 8', policy)
        self.assertIn('value.length <= 512', policy)


    def test_agent_harness_archive_uses_authenticated_encryption_and_bounds(self):
        store = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EncryptedAgentHarnessStore.kt').read_text()
        self.assertIn('AndroidKeyStore', store)
        self.assertIn('AES/GCM/NoPadding', store)
        self.assertIn('cipher.updateAAD(AAD)', store)
        self.assertIn('MAX_EVENTS = 500', (ROOT / 'app/src/main/java/com/brahma/omega/evolution/AgentHarnessPolicy.kt').read_text())
        self.assertIn('Existing data was preserved', store)

    def test_agent_harness_versions_are_hashed_and_rollback_is_archived(self):
        store = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EncryptedAgentHarnessStore.kt').read_text()
        self.assertIn('AgentHarnessPolicy.digest(it.content)', store)
        self.assertIn('fun rollback(type: AgentArtifactType, name: String)', store)
        self.assertIn('it.id == previous.id', store)

    def test_agent_harness_requires_evaluate_then_owner_approval_then_activation(self):
        store = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EncryptedAgentHarnessStore.kt').read_text()
        self.assertIn('proposal.status == AgentChangeStatus.EVALUATED', store)
        self.assertIn('proposal.status == AgentChangeStatus.APPROVED && proposal.ownerApprovedAt != null', store)
        self.assertIn('proposal.evaluation?.passed == true', store)

    def test_agent_harness_source_patches_are_export_only(self):
        store = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EncryptedAgentHarnessStore.kt').read_text()
        vm = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EvolutionViewModel.kt').read_text()
        self.assertIn('SOURCE_PATCH_PROPOSAL', store)
        self.assertIn('Source patches are export-only', store)
        self.assertIn('not an executable update', vm)

    def test_agent_harness_proposer_uses_redacted_telemetry_not_raw_history(self):
        vm = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EvolutionViewModel.kt').read_text()
        policy = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/AgentHarnessPolicy.kt').read_text()
        self.assertIn('redactedSummary', vm)
        self.assertIn('api[_ -]?key|authorization|bearer|password', policy)
        self.assertNotIn('ChatHistoryStore', vm)

    def test_only_system_prompt_artifact_is_wired_into_live_chat(self):
        vm = (ROOT / 'app/src/main/java/com/brahma/omega/data/ChatViewModel.kt').read_text()
        self.assertIn('AgentArtifactType.SYSTEM_PROMPT', vm)
        self.assertIn('assistant_system_prompt', vm)
        self.assertIn('take(8000)', vm)

    def test_harness_proposer_never_executes_generated_code(self):
        prompts = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/AgentHarnessPrompts.kt').read_text()
        vm = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EvolutionViewModel.kt').read_text()
        self.assertIn('Do not output executable code', prompts)
        self.assertIn('exportHarnessProposal', vm)
        self.assertNotIn('ProcessBuilder', vm + prompts)
        self.assertNotIn('DexClassLoader', vm + prompts)

    def test_telemetry_does_not_store_raw_user_prompts(self):
        vm = (ROOT / 'app/src/main/java/com/brahma/omega/data/ChatViewModel.kt').read_text()
        self.assertIn('User message submitted (${prompt.length} characters)', vm)
        self.assertNotIn('AgentEventType.PROMPT, "chat", "submitted", prompt', vm)

    def test_agent_harness_ui_has_distinct_evaluate_approve_activate_steps(self):
        ui = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EvolutionLab.kt').read_text()
        self.assertIn('Evaluate', ui)
        self.assertIn('Owner approve', ui)
        self.assertIn('Activate', ui)
        self.assertIn('Restore previous agent version?', ui)


    def test_provider_usage_and_reported_cost_are_logged_without_estimates(self):
        repo = self.repository
        vm = (ROOT / 'app/src/main/java/com/brahma/omega/data/ChatViewModel.kt').read_text()
        self.assertIn('promptTokenCount', repo)
        self.assertIn('completion_tokens', repo)
        self.assertIn('usage?.optDouble("cost"', repo)
        self.assertIn('AgentEventType.COST', vm)
        self.assertIn('not_reported', vm)
        self.assertIn('no estimate recorded', vm)

    def test_source_patch_proposals_require_exact_source_context(self):
        vm = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EvolutionViewModel.kt').read_text()
        ui = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EvolutionLab.kt').read_text()
        self.assertIn('sourceContext.trim().length < 80', vm)
        self.assertIn('Exact source context to patch', ui)


    def test_agent_harness_requires_owner_success_criteria_and_scorecard_limits(self):
        models = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/AgentHarnessModels.kt').read_text()
        policy = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/AgentHarnessPolicy.kt').read_text()
        ui = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EvolutionLab.kt').read_text()
        self.assertIn('successCriteria', models)
        self.assertIn('maxCostMicros', models)
        self.assertIn('Define success criteria', policy)
        self.assertIn('Maximum provider cost (USD; 0 = no cap)', ui)

    def test_version_and_android_11_compatibility(self):
        gradle = (ROOT / 'app/build.gradle.kts').read_text()
        self.assertIn('minSdk = 30', gradle)
        self.assertIn('minSdk = 30', gradle)


    def test_behavior_profiles_are_encrypted_and_versioned(self):
        store = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EncryptedBehaviorStore.kt').read_text()
        self.assertIn('AndroidKeyStore', store)
        self.assertIn('AES/GCM/NoPadding', store)
        self.assertIn('brahma_omega_behavior_v1', store)
        self.assertIn('MAX_PROFILES', store)

    def test_prompt_changes_are_lower_priority_than_immutable_safety_rules(self):
        repository = self.repository
        self.assertIn('OWNER-CONTROLLED BEHAVIOUR PREFERENCES (subordinate to the immutable rules below)', repository)
        self.assertIn('systemInstruction', repository)
        policy = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/BehaviorPolicy.kt').read_text()
        self.assertIn('forbidden.none', policy)

    def test_self_improvement_requires_fixed_tests_and_owner_review(self):
        policy = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/BehaviorPolicy.kt').read_text()
        vm = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EvolutionViewModel.kt').read_text()
        self.assertIn('MAX_TESTS = 5', policy)
        self.assertIn('candidate.results.all { it.ownerPassed == true }', policy)
        self.assertIn('markBehaviorTest', vm)
        self.assertIn('activateBehaviorCandidate', vm)
        self.assertIn('rollbackBehavior', vm)
        self.assertIn('test prompts', (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EvolutionLab.kt').read_text().lower())
        self.assertNotIn('OWNER TEST PROMPTS', vm)

    def test_candidate_optimizer_does_not_patch_runtime_code(self):
        vm = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EvolutionViewModel.kt').read_text()
        self.assertIn('Return ONLY the complete replacement instruction text', vm)
        self.assertIn('does not execute arbitrary code', self.repository)
        self.assertNotIn('DexClassLoader', vm)
        self.assertNotIn('ProcessBuilder', vm)

    def test_skill_actions_are_narrowly_parsed_and_https_only(self):
        parser = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/SkillStepParser.kt').read_text()
        self.assertIn('"OPEN_URL"', parser)
        self.assertIn('"SET_TIMER"', parser)
        self.assertIn('uri.scheme.equals("https", true)', parser)
        self.assertIn('MAX_STEPS = 5', parser)
        self.assertIn('STOP CURRENT EVOLUTION TASK', (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EvolutionLab.kt').read_text())

    def test_evolution_store_migrates_v1_skill_arguments(self):
        store = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EncryptedEvolutionStore.kt').read_text()
        self.assertIn('schemaVersion in 1..SCHEMA_VERSION', store)
        self.assertIn('if (schemaVersion == 1) step.getString("appLabel") else step.getString("argument")', store)

if __name__ == '__main__':
    unittest.main(verbosity=2)


    def test_whitebox_review_maps_only_declarative_artifact_types(self):
        review = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/WhiteboxReview.kt').read_text()
        self.assertIn('agent/prompts/', review)
        self.assertIn('agent/tools/', review)
        self.assertIn('agent/workflows/', review)
        self.assertIn('agent/memory/', review)
        self.assertIn('agent/routing/', review)
        self.assertIn('agent/skills/', review)
        self.assertIn('executable: Boolean = false', review)

    def test_whitebox_review_shows_rationale_baseline_and_sha256_diff(self):
        review = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/WhiteboxReview.kt').read_text()
        ui = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EvolutionLab.kt').read_text()
        self.assertIn('rationale: String', review)
        self.assertIn('baselineSha256', review)
        self.assertIn('candidateSha256', review)
        self.assertIn('unifiedDiff', review)
        self.assertIn('WHITEBOX REVIEW', ui)

    def test_whitebox_audit_events_are_hash_chained(self):
        models = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/AgentHarnessModels.kt').read_text()
        policy = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/AgentHarnessPolicy.kt').read_text()
        store = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/EncryptedAgentHarnessStore.kt').read_text()
        self.assertIn('previousHash: String', models)
        self.assertIn('eventHash: String', models)
        self.assertIn('auditDigest', policy)
        self.assertIn('verifyAuditChain', policy)
        self.assertIn('eventHash = AgentHarnessPolicy.auditDigest', store)
        self.assertIn('Whitebox audit chain integrity check failed', store)

    def test_whitebox_changes_do_not_execute_or_patch_running_apk(self):
        review = (ROOT / 'app/src/main/java/com/brahma/omega/evolution/WhiteboxReview.kt').read_text()
        self.assertIn('they do not write files, execute candidate code, or alter the running app', review)
        self.assertIn('SOURCE_PATCH_PROPOSAL -> "exports/source-proposals/', review)
