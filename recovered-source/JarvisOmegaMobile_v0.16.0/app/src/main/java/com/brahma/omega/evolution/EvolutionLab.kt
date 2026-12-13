package com.brahma.omega.evolution

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.unit.dp

@Composable
fun EvolutionLabDialog(vm: EvolutionViewModel, onDismiss: () -> Unit) {
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    var request by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(EvolutionKind.SKILL) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var sourceText by remember { mutableStateOf("") }
    var researchNotes by remember { mutableStateOf("") }
    var planDraft by remember { mutableStateOf("") }
    var skillName by remember { mutableStateOf("") }
    var skillDescription by remember { mutableStateOf("") }
    var skillSteps by remember { mutableStateOf("OPEN_APP:YouTube") }
    var behaviorRequest by remember { mutableStateOf("") }
    var behaviorCriteria by remember { mutableStateOf("") }
    var behaviorTests by remember { mutableStateOf("") }
    var behaviorDraft by remember { mutableStateOf("") }
    var activateBehaviorConfirm by remember { mutableStateOf(false) }
    var runConfirmation by remember { mutableStateOf<BrahmaSkill?>(null) }
    var harnessType by remember { mutableStateOf(AgentArtifactType.SYSTEM_PROMPT) }
    var harnessName by remember { mutableStateOf("assistant_system_prompt") }
    var harnessGoal by remember { mutableStateOf("") }
    var harnessSuccessCriteria by remember { mutableStateOf("") }
    var harnessSourceContext by remember { mutableStateOf("") }
    var harnessCostUsd by remember { mutableStateOf("0") }
    var harnessLatencySeconds by remember { mutableStateOf("60") }
    var pendingHarnessRollback by remember { mutableStateOf<Pair<AgentArtifactType, String>?>(null) }

    val selected = state.snapshot.proposals.firstOrNull { it.id == selectedId }
    LaunchedEffect(selected?.id, selected?.sourceUrls) {
        sourceText = selected?.sourceUrls?.joinToString("\n").orEmpty()
        researchNotes = selected?.researchNotes.orEmpty()
    }
    LaunchedEffect(selected?.id, selected?.plan) { planDraft = selected?.plan.orEmpty() }
    val behaviorCandidate = state.behaviorSnapshot.candidate
    LaunchedEffect(behaviorCandidate?.id, behaviorCandidate?.instructionDraft) { behaviorDraft = behaviorCandidate?.instructionDraft.orEmpty() }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth().heightIn(max = 760.dp)) {
            Column(Modifier.padding(18.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("EVOLUTION LAB", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text("Owner-directed improvements. Research → plan → approve → build → verify → activate.", style = MaterialTheme.typography.bodySmall)
                if (state.busy) OutlinedButton(onClick = vm::stopEvolution, modifier = Modifier.fillMaxWidth()) { Text("STOP CURRENT EVOLUTION TASK") }
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("SELF-IMPROVEMENT · PROMPT / BEHAVIOUR OPTIMIZER", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text("Describe how JARVIS should improve (including style, rules or few-shot examples), define success criteria and provide 1–5 held-out test prompts. The optimizer does not receive those test prompts while drafting. JARVIS runs each test against the current and candidate profiles, then asks you to review every result. The evaluator cannot activate a change.", style = MaterialTheme.typography.bodySmall)
                        Text("Active behaviour: v${state.behaviorSnapshot.activeVersion()}", fontWeight = FontWeight.SemiBold)
                        state.behaviorSnapshot.profiles.sortedByDescending { it.version }.forEach { profile ->
                            Text("v${profile.version} · ${profile.title}${if (profile.id == state.behaviorSnapshot.activeProfileId) " · ACTIVE" else " · SAVED"}", style = MaterialTheme.typography.labelSmall)
                        }
                        if (state.behaviorSnapshot.activeProfile() != null) {
                            OutlinedButton(onClick = vm::rollbackBehavior, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) { Text("Rollback to previous behaviour version") }
                        }
                        OutlinedTextField(behaviorRequest, { behaviorRequest = it }, modifier = Modifier.fillMaxWidth(), label = { Text("What should JARVIS improve?") }, minLines = 2, maxLines = 3)
                        OutlinedTextField(behaviorCriteria, { behaviorCriteria = it }, modifier = Modifier.fillMaxWidth(), label = { Text("How will you judge success?") }, minLines = 2, maxLines = 3)
                        OutlinedTextField(behaviorTests, { behaviorTests = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Test prompts · one per line · 1–5") }, minLines = 2, maxLines = 4)
                        Button(onClick = { vm.createBehaviorCandidate(behaviorRequest, behaviorCriteria, behaviorTests.lines()) }, enabled = !state.busy && behaviorRequest.length >= 8 && behaviorCriteria.length >= 8 && behaviorTests.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                            Text(if (state.busy) "Working…" else "Generate improvement candidate")
                        }
                        if (behaviorCandidate != null && behaviorCandidate.status != BehaviorCandidateStatus.REJECTED) {
                            Divider()
                            Text("CANDIDATE · ${behaviorCandidate.status}", fontWeight = FontWeight.Bold)
                            Text("Request: ${behaviorCandidate.request}", style = MaterialTheme.typography.bodySmall)
                            Text("Success criteria: ${behaviorCandidate.successCriteria}", style = MaterialTheme.typography.bodySmall)
                            OutlinedTextField(behaviorDraft, { behaviorDraft = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Editable candidate instructions") }, minLines = 5, maxLines = 10)
                            Button(onClick = { vm.updateBehaviorDraft(behaviorDraft) }, enabled = !state.busy && behaviorDraft != behaviorCandidate.instructionDraft, modifier = Modifier.fillMaxWidth()) { Text("Save candidate edits (clears old tests)") }
                            Button(onClick = vm::evaluateBehaviorCandidate, enabled = !state.busy && behaviorCandidate.status != BehaviorCandidateStatus.ACTIVE && behaviorCandidate.instructionDraft.length >= 80, modifier = Modifier.fillMaxWidth()) { Text("Run baseline vs candidate evaluation") }
                            if (behaviorCandidate.evaluatorCritique.isNotBlank()) {
                                Text("EVALUATOR CRITIQUE", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Text(behaviorCandidate.evaluatorCritique, style = MaterialTheme.typography.bodySmall)
                                Text("The model critique is advisory, not proof. Review both outputs and mark each test yourself.", style = MaterialTheme.typography.labelSmall)
                            }
                            behaviorCandidate.results.forEachIndexed { index, result ->
                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                    Column(Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text("TEST ${index + 1}: ${result.prompt}", fontWeight = FontWeight.SemiBold)
                                        Text("BASELINE", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
                                        Text(result.baselineOutput, style = MaterialTheme.typography.bodySmall)
                                        Text("CANDIDATE", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
                                        Text(result.candidateOutput, style = MaterialTheme.typography.bodySmall)
                                        Text("Owner review: ${result.ownerPassed?.let { if (it) "PASS" else "FAIL" } ?: "NOT REVIEWED"}", style = MaterialTheme.typography.labelSmall)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(onClick = { vm.markBehaviorTest(index, true) }, enabled = behaviorCandidate.status == BehaviorCandidateStatus.EVALUATED) { Text("Mark pass") }
                                            OutlinedButton(onClick = { vm.markBehaviorTest(index, false) }, enabled = behaviorCandidate.status == BehaviorCandidateStatus.EVALUATED) { Text("Mark fail") }
                                        }
                                    }
                                }
                            }
                            if (BehaviorPolicy.canActivate(behaviorCandidate)) {
                                Button(onClick = { activateBehaviorConfirm = true }, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) { Text("Activate owner-approved behaviour version") }
                            }
                            if (behaviorCandidate.status != BehaviorCandidateStatus.ACTIVE) {
                                OutlinedButton(onClick = vm::rejectBehaviorCandidate, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) { Text("Reject candidate") }
                            }
                        }
                        Text("Provider usage: one candidate-generation call, two calls per test and one evaluator call (2N+2 total). Provider costs/data policies apply. Protected: system safety rules, privacy boundaries, owner authority and Android permission requirements cannot be rewritten. This optimizer changes only lower-priority instructions/examples, not model weights or installed APK code.", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("VERSIONED AGENT HARNESS · PROMPTS / TOOLS / WORKFLOWS", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text("The proposer uses recent redacted outcome telemetry and the current artifact to draft a new version. The deterministic gatekeeper checks protected boundaries and budgets. Every candidate is archived; evaluation, your approval and activation are separate steps. Only the assistant system-prompt artifact is currently connected to live chat. Other artifact types are versioned proposals/configuration, not live tools yet.", style = MaterialTheme.typography.bodySmall)
                        Text("Artifact type", fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            FilterPill("Prompt", harnessType == AgentArtifactType.SYSTEM_PROMPT) { harnessType = AgentArtifactType.SYSTEM_PROMPT; harnessName = "assistant_system_prompt" }
                            FilterPill("Tools", harnessType == AgentArtifactType.TOOL_SCHEMA) { harnessType = AgentArtifactType.TOOL_SCHEMA; harnessName = "mobile_tool_registry" }
                            FilterPill("Workflow", harnessType == AgentArtifactType.WORKFLOW) { harnessType = AgentArtifactType.WORKFLOW; harnessName = "default_workflows" }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            FilterPill("Memory", harnessType == AgentArtifactType.MEMORY_RULES) { harnessType = AgentArtifactType.MEMORY_RULES; harnessName = "memory_policy" }
                            FilterPill("Routing", harnessType == AgentArtifactType.ROUTING_CONFIG) { harnessType = AgentArtifactType.ROUTING_CONFIG; harnessName = "model_routing" }
                            FilterPill("Examples", harnessType == AgentArtifactType.FEW_SHOT_EXAMPLES) { harnessType = AgentArtifactType.FEW_SHOT_EXAMPLES; harnessName = "default_examples" }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            FilterPill("Skill DSL", harnessType == AgentArtifactType.SKILL_DEFINITION) { harnessType = AgentArtifactType.SKILL_DEFINITION; harnessName = "skill_catalog" }
                            FilterPill("Code patch", harnessType == AgentArtifactType.SOURCE_PATCH_PROPOSAL) { harnessType = AgentArtifactType.SOURCE_PATCH_PROPOSAL; harnessName = "source_change_proposal" }
                        }
                        OutlinedTextField(harnessName, { harnessName = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Artifact name") }, singleLine = true)
                        OutlinedTextField(harnessGoal, { harnessGoal = it }, modifier = Modifier.fillMaxWidth(), label = { Text("What should change, and why?") }, minLines = 2, maxLines = 4)
                        OutlinedTextField(harnessSuccessCriteria, { harnessSuccessCriteria = it }, modifier = Modifier.fillMaxWidth(), label = { Text("How will success be measured?") }, minLines = 2, maxLines = 3)
                        if (harnessType == AgentArtifactType.SOURCE_PATCH_PROPOSAL) {
                            OutlinedTextField(harnessSourceContext, { harnessSourceContext = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Exact source context to patch (max 6,000 chars)") }, minLines = 5, maxLines = 10)
                            Text("Paste the relevant source file or function. The model can only draft a reviewable diff from context you provide; it cannot read or alter your installed APK.", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedTextField(harnessLatencySeconds, { harnessLatencySeconds = it.filter(Char::isDigit).take(3) }, modifier = Modifier.fillMaxWidth(), label = { Text("Maximum proposer latency (seconds; 1–120)") }, singleLine = true)
                        OutlinedTextField(harnessCostUsd, { harnessCostUsd = it.take(12) }, modifier = Modifier.fillMaxWidth(), label = { Text("Maximum provider cost (USD; 0 = no cap)") }, singleLine = true)
                        val latencyMs = harnessLatencySeconds.toLongOrNull()?.takeIf { it in 1..120 }?.times(1000L)
                        val costMicros = harnessCostUsd.toDoubleOrNull()?.takeIf { it in 0.0..100.0 }?.let { (it * 1_000_000.0).toLong() }
                        Button(onClick = { vm.createHarnessProposal(harnessType, harnessName, harnessGoal, harnessSuccessCriteria, harnessSourceContext, costMicros ?: 0L, latencyMs ?: 60000L) }, enabled = !state.busy && harnessName.length >= 2 && harnessGoal.trim().length >= 8 && harnessSuccessCriteria.trim().length >= 8 && latencyMs != null && costMicros != null && (harnessType != AgentArtifactType.SOURCE_PATCH_PROPOSAL || harnessSourceContext.trim().length >= 80), modifier = Modifier.fillMaxWidth()) {
                            Text("Ask AI to propose a versioned change")
                        }
                        Text("ARCHIVE · ${state.harnessSnapshot.artifacts.size} versions · ${state.harnessSnapshot.proposals.size} proposals · ${state.harnessSnapshot.events.size} telemetry events", style = MaterialTheme.typography.labelSmall)
                        state.harnessSnapshot.artifacts.filter { it.active }.forEach { artifact ->
                            Text("ACTIVE ${artifact.type} · ${artifact.name} · v${artifact.version} · ${artifact.sha256.take(12)}", style = MaterialTheme.typography.labelSmall)
                            if (artifact.version > 1) OutlinedButton(onClick = { pendingHarnessRollback = artifact.type to artifact.name }, enabled = !state.busy) { Text("Rollback ${artifact.name} to previous version") }
                        }
                        Text(
                            "WHITEBOX AUDIT CHAIN: ${if (AgentHarnessPolicy.verifyAuditChain(state.harnessSnapshot.events)) "INTEGRITY CHECK PASSED" else "INTEGRITY FAILURE"}",
                            color = if (AgentHarnessPolicy.verifyAuditChain(state.harnessSnapshot.events)) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall
                        )
                        Text("The model provider is an opaque reasoning engine. JARVIS' editable artifacts are versioned, hashed and shown as readable diffs. Core safety, credentials, permissions and evaluator policy are not editable.", style = MaterialTheme.typography.labelSmall)
                        if (state.harnessSnapshot.events.isNotEmpty()) {
                            Text("RECENT REDACTED TELEMETRY · HASH-CHAINED", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelMedium)
                            state.harnessSnapshot.events.takeLast(10).asReversed().forEach { event ->
                                Text("${event.type} · ${event.component} · ${event.outcome}${event.durationMs?.let { " · ${it}ms" } ?: ""}${event.costMicros?.let { " · $it micro-USD" } ?: ""}", fontWeight = FontWeight.Medium, style = MaterialTheme.typography.labelSmall)
                                if (event.redactedSummary.isNotBlank()) Text(event.redactedSummary, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        state.harnessSnapshot.proposals.take(5).forEach { proposal ->
                            Divider()
                            Text("${proposal.artifactType} · ${proposal.artifactName} · ${proposal.status}", fontWeight = FontWeight.SemiBold)
                            Text(proposal.rationale, style = MaterialTheme.typography.bodySmall)
                            Text("Success: ${proposal.successCriteria}", style = MaterialTheme.typography.labelSmall)
                            Text("Candidate SHA-256: ${AgentHarnessPolicy.digest(proposal.candidateContent)}", style = MaterialTheme.typography.labelSmall)
                            val activeBaseline = state.harnessSnapshot.active(proposal.artifactType, proposal.artifactName)
                            val whitebox = runCatching {
                                WhiteboxReview.review(proposal.artifactType, proposal.artifactName, proposal.rationale, activeBaseline, proposal.candidateContent)
                            }.getOrNull()
                            whitebox?.let { review ->
                                Text("WHITEBOX REVIEW · ${review.logicalPath}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
                                Text("Why: ${review.rationale}", style = MaterialTheme.typography.bodySmall)
                                Text("Baseline: ${review.baselineVersion?.let { "v$it · ${review.baselineSha256?.take(16)}" } ?: "none (initial version)"}", style = MaterialTheme.typography.labelSmall)
                                Text("Candidate: ${review.candidateSha256} · +${review.additions} / -${review.removals} · executable=${review.executable}", style = MaterialTheme.typography.labelSmall)
                                Text(review.unifiedDiff, style = MaterialTheme.typography.labelSmall)
                            }
                            proposal.evaluation?.let { report ->
                                Text(if (report.passed) "DETERMINISTIC GATE: PASS" else "DETERMINISTIC GATE: FAIL", color = if (report.passed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                                report.checks.forEach { Text("✓ $it", style = MaterialTheme.typography.labelSmall) }
                                report.failures.forEach { Text("✕ $it", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall) }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                OutlinedButton(onClick = { vm.evaluateHarnessProposal(proposal.id) }, enabled = !state.busy && proposal.status == AgentChangeStatus.DRAFT) { Text("Evaluate") }
                                OutlinedButton(onClick = { vm.approveHarnessProposal(proposal.id) }, enabled = !state.busy && proposal.status == AgentChangeStatus.EVALUATED && proposal.evaluation?.passed == true) { Text("Owner approve") }
                                if (proposal.artifactType != AgentArtifactType.SOURCE_PATCH_PROPOSAL) {
                                    Button(onClick = { vm.activateHarnessProposal(proposal.id) }, enabled = !state.busy && proposal.status == AgentChangeStatus.APPROVED) { Text("Activate") }
                                } else if (proposal.status == AgentChangeStatus.APPROVED) {
                                    OutlinedButton(onClick = {
                                        val body = vm.exportHarnessProposal(proposal.id) ?: return@OutlinedButton
                                        val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, body)
                                        context.startActivity(Intent.createChooser(intent, "Export source patch proposal"))
                                    }) { Text("Export approved patch") }
                                }
                                TextButton(onClick = { vm.rejectHarnessProposal(proposal.id) }, enabled = !state.busy && proposal.status != AgentChangeStatus.ACTIVE) { Text("Reject") }
                            }
                        }
                        Text("Telemetry stores event type, component, outcome, duration and a short redacted summary—not raw conversations or API keys. Cost remains unknown unless a provider reports it. Source-code proposals are export-only: this APK never executes generated code or patches itself.", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Create an improvement request", fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterPill("Skill", kind == EvolutionKind.SKILL) { kind = EvolutionKind.SKILL }
                            FilterPill("Core capability", kind == EvolutionKind.CORE_CAPABILITY) { kind = EvolutionKind.CORE_CAPABILITY }
                        }
                        OutlinedTextField(request, { request = it }, modifier = Modifier.fillMaxWidth(), label = { Text("What should JARVIS learn or gain?") }, minLines = 2, maxLines = 4)
                        Button(onClick = { selectedId = vm.createProposal(kind, request); if (selectedId != null) request = "" }, enabled = request.trim().length >= 8 && !state.busy, modifier = Modifier.fillMaxWidth()) {
                            Text("Create research proposal")
                        }
                    }
                }

                if (state.snapshot.proposals.isNotEmpty()) {
                    Text("PROPOSALS", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                    state.snapshot.proposals.take(8).forEach { proposal ->
                        Card(colors = CardDefaults.cardColors(containerColor = if (proposal.id == selectedId) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant), onClick = { selectedId = proposal.id }) {
                            Column(Modifier.padding(10.dp)) {
                                Text(proposal.request, fontWeight = FontWeight.Medium)
                                Text("${proposal.kind} · ${proposal.stage}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                if (selected != null) {
                    Divider()
                    Text("1 · WEB RESEARCH", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Text("Open a web search, inspect the results yourself, then record source URLs and findings. JARVIS does not claim to have independently read browser pages.", style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = { vm.openResearch(selected.id) }, modifier = Modifier.fillMaxWidth()) { Text("Search the web for this request") }
                    OutlinedTextField(sourceText, { sourceText = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Source URLs (one HTTPS URL per line)") }, minLines = 2, maxLines = 5)
                    OutlinedTextField(researchNotes, { researchNotes = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Research findings, trade-offs and evidence") }, minLines = 3, maxLines = 6)
                    Button(onClick = { vm.saveResearch(selected.id, sourceText, researchNotes) }, enabled = !state.busy && sourceText.isNotBlank() && researchNotes.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Save research evidence") }

                    Text("2 · TECHNICAL PLAN", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Text("The selected AI provider drafts a plan using your request and recorded research. Review it carefully; model output is not treated as trusted code.", style = MaterialTheme.typography.bodySmall)
                    Button(onClick = { vm.generatePlan(selected.id) }, enabled = selected.stage == EvolutionStage.RESEARCHED && !state.busy, modifier = Modifier.fillMaxWidth()) {
                        Text(if (state.busy) "Generating plan…" else "Generate technical plan")
                    }
                    if (selected.plan.isNotBlank()) {
                        OutlinedTextField(planDraft, { planDraft = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Review and edit the plan") }, minLines = 6, maxLines = 12)
                        if (!selected.ownerApproved) {
                            Button(onClick = { vm.approvePlan(selected.id, planDraft) }, enabled = !state.busy && planDraft.length >= 40, modifier = Modifier.fillMaxWidth()) { Text("I approve this plan") }
                        } else {
                            Text("OWNER APPROVED · ${selected.stage}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (selected.kind == EvolutionKind.SKILL && selected.ownerApproved && selected.stage == EvolutionStage.OWNER_APPROVED) {
                        Divider()
                        Text("3 · CREATE A RESTRICTED SKILL", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Text("Create a reusable declarative workflow with up to five allowlisted steps. Supported: OPEN_APP:exact app name, OPEN_URL:https://..., SET_TIMER:seconds. Every run previews the complete sequence and requires confirmation. No scripts, shell, arbitrary intents or downloaded code.", style = MaterialTheme.typography.bodySmall)
                        OutlinedTextField(skillName, { skillName = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Skill name") }, singleLine = true)
                        OutlinedTextField(skillDescription, { skillDescription = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Description (optional)") }, singleLine = true)
                        OutlinedTextField(skillSteps, { skillSteps = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Steps · one per line") }, minLines = 3, maxLines = 5)
                        Button(onClick = { vm.createSkill(selected.id, skillName, skillDescription, skillSteps.lines()) }, enabled = !state.busy && skillName.isNotBlank() && skillSteps.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Create skill (disabled by default)") }
                    }

                    if (selected.kind == EvolutionKind.CORE_CAPABILITY && selected.ownerApproved) {
                        Text("Core code changes are not patched into the running APK. Export this approved proposal to the source/build workflow, create a new signed APK, test it and install it as a normal update.", style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = {
                            val body = vm.shareProposalText(selected.id) ?: return@OutlinedButton
                            val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, body)
                            context.startActivity(Intent.createChooser(intent, "Export JARVIS capability proposal"))
                        }, modifier = Modifier.fillMaxWidth()) { Text("Export approved proposal") }
                    }
                    TextButton(onClick = { vm.rejectProposal(selected.id) }, enabled = !state.busy) { Text("Reject proposal") }
                }

                if (state.snapshot.skills.isNotEmpty()) {
                    Divider()
                    Text("SKILL LIBRARY", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    state.snapshot.skills.forEach { skill ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(skill.name, fontWeight = FontWeight.SemiBold)
                                Text(skill.description.ifBlank { skill.steps.joinToString(" → ") { SkillStepParser.describe(it) } }, style = MaterialTheme.typography.bodySmall)
                                Text(if (skill.enabled) "ACTIVE · confirmation required every run" else "DISABLED", style = MaterialTheme.typography.labelSmall)
                                if (skill.lastRunResult.isNotBlank()) Text("Last run: ${skill.lastRunResult}", style = MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (!skill.enabled) Button(onClick = { vm.activateSkill(skill.id) }, enabled = !state.busy) { Text("Activate") }
                                    else Button(onClick = { runConfirmation = skill }, enabled = !state.busy) { Text("Run") }
                                    OutlinedButton(onClick = { if (skill.enabled) vm.disableSkill(skill.id) else vm.deleteSkill(skill.id) }, enabled = !state.busy) {
                                        Text(if (skill.enabled) "Disable" else "Delete")
                                    }
                                }
                            }
                        }
                    }
                }
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                state.message?.let { Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall) }
                Text("Safety boundary: no self-patching, downloaded code execution, shell, arbitrary intents, or privilege escalation. Skill activation and every skill run require your separate action.", style = MaterialTheme.typography.labelSmall)
                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Close") }
            }
        }
    }

    pendingHarnessRollback?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingHarnessRollback = null },
            title = { Text("Restore previous agent version?") },
            text = { Text("This will make the previous archived ${target.first} version of ‘${target.second}’ active. The current version remains archived and can be restored later.") },
            confirmButton = { TextButton(onClick = { pendingHarnessRollback = null; vm.rollbackHarnessArtifact(target.first, target.second) }) { Text("Restore previous version") } },
            dismissButton = { TextButton(onClick = { pendingHarnessRollback = null }) { Text("Cancel") } }
        )
    }
    runConfirmation?.let { skill ->
        AlertDialog(
            onDismissRequest = { runConfirmation = null },
            title = { Text("Run skill: ${skill.name}?") },
            text = { Text("JARVIS will run these exact steps after your confirmation:\n\n${skill.steps.mapIndexed { i, step -> "${i + 1}. ${SkillStepParser.describe(step)}" }.joinToString("\n")}\n\nSome steps open another app or Android system UI. Completion of the destination task is not guaranteed.") },
            confirmButton = { TextButton(onClick = { runConfirmation = null; vm.runSkill(skill.id, ownerConfirmed = true) }) { Text("Run now") } },
            dismissButton = { TextButton(onClick = { runConfirmation = null }) { Text("Cancel") } }
        )
    }
    if (activateBehaviorConfirm) {
        AlertDialog(
            onDismissRequest = { activateBehaviorConfirm = false },
            title = { Text("Activate new behaviour version?") },
            text = { Text("You marked every fixed test as passing. This will make the candidate the active lower-priority behaviour profile. Protected safety rules remain unchanged. You can roll back from this screen.") },
            confirmButton = { TextButton(onClick = { activateBehaviorConfirm = false; vm.activateBehaviorCandidate() }) { Text("Activate version") } },
            dismissButton = { TextButton(onClick = { activateBehaviorConfirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable private fun FilterPill(label: String, selected: Boolean, onClick: () -> Unit) {
    if (selected) Button(onClick = onClick) { Text(label) } else OutlinedButton(onClick = onClick) { Text(label) }
}
