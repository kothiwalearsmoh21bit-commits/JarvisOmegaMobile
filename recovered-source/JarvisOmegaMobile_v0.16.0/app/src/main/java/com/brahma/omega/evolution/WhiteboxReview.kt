package com.brahma.omega.evolution

/**
 * Whitebox review helpers. These produce a human-readable manifest and diff;
 * they do not write files, execute candidate code, or alter the running app.
 */
data class WhiteboxChangeReview(
    val logicalPath: String,
    val rationale: String,
    val baselineVersion: Int?,
    val baselineSha256: String?,
    val candidateSha256: String,
    val additions: Int,
    val removals: Int,
    val unifiedDiff: String,
    val executable: Boolean = false
)

object WhiteboxReview {
    private const val MAX_DIFF_LINES = 240
    private const val MAX_DIFF_CHARS = 10000

    // This is a logical export map, not a filesystem write permission.
    // Runtime safety code, credentials, evaluator tests and permission gates have no editable path.
    private val immutableLogicalPaths = setOf(
        "core/immutable-system-rules",
        "core/permission-gate",
        "core/owner-authority",
        "core/credential-store",
        "core/approval-policy",
        "core/evaluator-tests",
        "core/authentication-policy",
        "core/privacy-boundary"
    )

    fun logicalPath(type: AgentArtifactType, name: String): String {
        val safe = name.trim().lowercase()
            .replace(Regex("[^a-z0-9_.-]+"), "-")
            .trim('-', '.')
        require(safe.length in 2..64) { "Artifact name cannot be mapped to a safe review path." }
        val path = when (type) {
            AgentArtifactType.SYSTEM_PROMPT -> "agent/prompts/$safe.txt"
            AgentArtifactType.FEW_SHOT_EXAMPLES -> "agent/examples/$safe.txt"
            AgentArtifactType.TOOL_SCHEMA -> "agent/tools/$safe.json"
            AgentArtifactType.WORKFLOW -> "agent/workflows/$safe.json"
            AgentArtifactType.MEMORY_RULES -> "agent/memory/$safe.txt"
            AgentArtifactType.ROUTING_CONFIG -> "agent/routing/$safe.json"
            AgentArtifactType.SKILL_DEFINITION -> "agent/skills/$safe.json"
            AgentArtifactType.SOURCE_PATCH_PROPOSAL -> "exports/source-proposals/$safe.patch"
        }
        require(path !in immutableLogicalPaths)
        require(!path.split('/').any { it == "." || it == ".." })
        return path
    }

    fun review(
        type: AgentArtifactType,
        name: String,
        rationale: String,
        baseline: AgentArtifact?,
        candidate: String
    ): WhiteboxChangeReview {
        require(rationale.trim().length in 8..1000) { "A meaningful change rationale is required." }
        require(candidate.length in 1..AgentHarnessPolicy.MAX_CONTENT_CHARS)
        val path = logicalPath(type, name)
        val before = baseline?.content.orEmpty()
        val diff = unifiedDiff(before, candidate)
        val added = diff.lineSequence().count { it.startsWith("+") && !it.startsWith("+++") }
        val removed = diff.lineSequence().count { it.startsWith("-") && !it.startsWith("---") }
        return WhiteboxChangeReview(
            logicalPath = path,
            rationale = rationale.trim(),
            baselineVersion = baseline?.version,
            baselineSha256 = baseline?.sha256,
            candidateSha256 = AgentHarnessPolicy.digest(candidate),
            additions = added,
            removals = removed,
            unifiedDiff = diff,
            executable = false
        )
    }

    /** Bounded line diff. If input is too fragmented, return a transparent full-replacement diff. */
    fun unifiedDiff(before: String, after: String): String {
        if (before == after) return "--- baseline\n+++ candidate\n(no content changes)\n"
        val a = before.lines()
        val b = after.lines()
        if (a.size > MAX_DIFF_LINES || b.size > MAX_DIFF_LINES) {
            return buildString {
                appendLine("--- baseline")
                appendLine("+++ candidate")
                appendLine("@@ full replacement: line-count limit exceeded @@")
                appendLine("-[baseline content omitted from bounded preview]")
                appendLine("+[candidate content omitted from bounded preview]")
                appendLine("Baseline SHA-256: ${AgentHarnessPolicy.digest(before)}")
                appendLine("Candidate SHA-256: ${AgentHarnessPolicy.digest(after)}")
            }
        }
        val lcs = Array(a.size + 1) { IntArray(b.size + 1) }
        for (i in a.indices.reversed()) {
            for (j in b.indices.reversed()) {
                lcs[i][j] = if (a[i] == b[j]) 1 + lcs[i + 1][j + 1]
                else maxOf(lcs[i + 1][j], lcs[i][j + 1])
            }
        }
        val out = StringBuilder("--- baseline\n+++ candidate\n")
        var i = 0
        var j = 0
        var emitted = 0
        while ((i < a.size || j < b.size) && emitted < MAX_DIFF_LINES * 2) {
            when {
                i < a.size && j < b.size && a[i] == b[j] -> {
                    out.append(' ').appendLine(a[i]); i++; j++
                }
                j < b.size && (i == a.size || lcs[i][j + 1] >= lcs[i + 1][j]) -> {
                    out.append('+').appendLine(b[j]); j++; emitted++
                }
                i < a.size -> {
                    out.append('-').appendLine(a[i]); i++; emitted++
                }
            }
            if (out.length > MAX_DIFF_CHARS) {
                out.appendLine("[diff preview truncated; full candidate remains available for inspection]")
                break
            }
        }
        if (i < a.size || j < b.size) out.appendLine("[diff preview truncated]")
        return out.toString()
    }

    fun protectedPaths(): Set<String> = immutableLogicalPaths
}
