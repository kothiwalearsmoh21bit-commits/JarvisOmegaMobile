package com.brahma.omega.evolution

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

/**
 * JARVIS mutable-brain workspace.
 *
 * This is a declarative, inspectable mirror of the encrypted source-of-truth archive.
 * Files are configuration only: this class never loads or executes code from the workspace.
 * The workspace is private app storage, NOT an OS-level sandbox.
 */
class AgentBrainWorkspace(context: Context) {
    private val root = File(context.filesDir, "jarvis/agent_brain").canonicalFile
    private val active = File(root, "active")
    private val versions = File(root, "versions")
    private val staging = File(root, "staging/pending_changes")
    private val rejected = File(root, "rejected")
    private val exports = File(root, "exports")
    private val integrity = File(root, "integrity")

    @Synchronized
    fun mirror(snapshot: AgentHarnessSnapshot): WorkspaceMirrorResult {
        validateSnapshot(snapshot)
        listOf(active, versions, staging, rejected, exports, integrity).forEach {
            if (!it.exists() && !it.mkdirs()) error("Unable to create JARVIS workspace directory.")
        }

        val entries = JSONArray()
        var written = 0
        snapshot.artifacts.forEach { artifact ->
            val relative = logicalPath(artifact.type, artifact.name)
            val digest = sha256(artifact.content)
            check(digest == artifact.sha256) { "Artifact digest mismatch; workspace mirror aborted." }

            // Keep every immutable version, but expose only the explicitly active version under active/.
            val versionDir = safeChild(versions, artifact.id)
            if (!versionDir.exists() && !versionDir.mkdirs()) error("Unable to create artifact version directory.")
            atomicWrite(File(versionDir, "content.txt"), artifact.content.toByteArray(Charsets.UTF_8))
            atomicWrite(File(versionDir, "metadata.json"), JSONObject()
                .put("id", artifact.id).put("type", artifact.type.name).put("name", artifact.name)
                .put("version", artifact.version).put("createdAt", artifact.createdAt)
                .put("parentVersion", artifact.parentVersion ?: JSONObject.NULL)
                .put("active", artifact.active).put("sha256", digest).toString().toByteArray(Charsets.UTF_8))
            if (artifact.active) {
                val target = safeChild(active, relative)
                atomicWrite(target, artifact.content.toByteArray(Charsets.UTF_8))
                entries.put(JSONObject().put("path", relative).put("sha256", digest)
                    .put("version", artifact.version).put("active", true))
                written++
            }
        }

        val manifest = JSONObject()
            .put("formatVersion", 1)
            .put("product", "JARVIS Ω")
            .put("generatedAt", System.currentTimeMillis())
            .put("artifactCount", written)
            .put("artifacts", entries)
        atomicWrite(File(integrity, "manifest.json"), manifest.toString(2).toByteArray(Charsets.UTF_8))
        return WorkspaceMirrorResult(written, sha256(manifest.toString()), root.absolutePath)
    }

    fun verifyManifest(): Boolean {
        val file = File(integrity, "manifest.json")
        if (!file.isFile || file.length() > MAX_MANIFEST_BYTES) return false
        return runCatching {
            val manifest = JSONObject(file.readText(Charsets.UTF_8))
            val artifacts = manifest.getJSONArray("artifacts")
            for (i in 0 until artifacts.length()) {
                val entry = artifacts.getJSONObject(i)
                val relative = entry.getString("path")
                val target = safeChild(active, relative)
                if (!target.isFile || target.length() > MAX_ARTIFACT_BYTES) return false
                if (sha256(target.readText(Charsets.UTF_8)) != entry.getString("sha256")) return false
            }
            true
        }.getOrDefault(false)
    }

    private fun validateSnapshot(snapshot: AgentHarnessSnapshot) {
        require(snapshot.artifacts.size <= AgentHarnessPolicy.MAX_ARTIFACTS)
        snapshot.artifacts.forEach {
            require(it.content.length in 1..AgentHarnessPolicy.MAX_CONTENT_CHARS)
            require(sha256(it.content) == it.sha256) { "Artifact content hash is invalid." }
            logicalPath(it.type, it.name)
        }
    }

    private fun logicalPath(type: AgentArtifactType, name: String): String {
        val safe = name.trim().lowercase()
            .replace(Regex("[^a-z0-9_.-]+"), "-").trim('-', '.')
        require(safe.length in 2..64)
        val base = when (type) {
            AgentArtifactType.SYSTEM_PROMPT -> "prompts"
            AgentArtifactType.FEW_SHOT_EXAMPLES -> "examples"
            AgentArtifactType.TOOL_SCHEMA -> "tools"
            AgentArtifactType.WORKFLOW -> "workflows"
            AgentArtifactType.MEMORY_RULES -> "memory"
            AgentArtifactType.ROUTING_CONFIG -> "routing"
            AgentArtifactType.SKILL_DEFINITION -> "skills"
            AgentArtifactType.SOURCE_PATCH_PROPOSAL -> "source-proposals"
        }
        return "$base/$safe.${if (type in setOf(AgentArtifactType.TOOL_SCHEMA, AgentArtifactType.WORKFLOW, AgentArtifactType.ROUTING_CONFIG, AgentArtifactType.SKILL_DEFINITION)) "json" else if (type == AgentArtifactType.SOURCE_PATCH_PROPOSAL) "patch" else "txt"}"
    }

    private fun safeChild(parent: File, relative: String): File {
        require(relative.isNotBlank() && !relative.startsWith("/") && '\\' !in relative)
        val child = File(parent, relative).canonicalFile
        require(child.path.startsWith(parent.canonicalPath + File.separator)) { "Workspace path escaped its allowed root." }
        return child
    }

    private fun atomicWrite(target: File, bytes: ByteArray) {
        require(bytes.size <= MAX_ARTIFACT_BYTES)
        val parent = target.parentFile ?: error("Invalid workspace target.")
        if (!parent.exists() && !parent.mkdirs()) error("Unable to create workspace path.")
        val temp = File(parent, ".${target.name}.pending")
        FileOutputStream(temp).use { stream ->
            stream.write(bytes)
            stream.fd.sync()
        }
        try {
            // Same-filesystem atomic replacement: readers see the old file or the complete new file.
            Files.move(temp.toPath(), target.toPath(),
                StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (failure: Exception) {
            temp.delete()
            throw IllegalStateException("Atomic workspace activation failed; previous artifact was preserved.", failure)
        }
    }

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    companion object {
        private const val MAX_ARTIFACT_BYTES = 48 * 1024
        private const val MAX_MANIFEST_BYTES = 256 * 1024
    }
}

data class WorkspaceMirrorResult(
    val artifactCount: Int,
    val manifestSha256: String,
    val rootPath: String
)
