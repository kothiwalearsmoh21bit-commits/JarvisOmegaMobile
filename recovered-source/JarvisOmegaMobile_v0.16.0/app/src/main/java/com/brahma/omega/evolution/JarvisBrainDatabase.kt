package com.brahma.omega.evolution

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction

/** Room stores encrypted payloads; user-authored prompts, proposals and memory never enter SQLite as plaintext. */
@Entity(tableName = "agent_artifacts")
data class ArtifactRecordEntity(
    @PrimaryKey val id: String,
    val artifactType: String,
    val version: Int,
    val createdAt: Long,
    val active: Boolean,
    val contentSha256: String,
    val encryptedPayload: ByteArray
)

@Entity(tableName = "change_proposals")
data class ProposalRecordEntity(
    @PrimaryKey val id: String,
    val status: String,
    val createdAt: Long,
    val encryptedPayload: ByteArray
)

@Entity(tableName = "telemetry_events")
data class TelemetryRecordEntity(
    @PrimaryKey val id: String,
    val eventType: String,
    val timestamp: Long,
    val traceId: String,
    val encryptedPayload: ByteArray
)

@Entity(tableName = "memory_facts")
data class MemoryFactEntity(
    @PrimaryKey val id: String,
    val createdAt: Long,
    val updatedAt: Long,
    val sourceType: String,
    val deletedAt: Long?,
    val encryptedPayload: ByteArray
)

@Entity(tableName = "skill_executions")
data class SkillExecutionEntity(
    @PrimaryKey val id: String,
    val skillId: String,
    val status: String,
    val startedAt: Long,
    val finishedAt: Long?,
    val encryptedPayload: ByteArray
)

@Entity(tableName = "approval_receipts")
data class ApprovalReceiptEntity(
    @PrimaryKey val id: String,
    val proposalId: String,
    val approvedAt: Long,
    val candidateSha256: String,
    val encryptedPayload: ByteArray
)

@Entity(tableName = "rejected_candidates")
data class RejectedCandidateEntity(
    @PrimaryKey val digest: String,
    val recordedAt: Long
)

@Entity(tableName = "brain_migration_state")
data class BrainMigrationStateEntity(
    @PrimaryKey val id: Int = 1,
    val sourceSchema: Int,
    val targetSchema: Int,
    val archiveSha256: String,
    val completedAt: Long,
    val artifactCount: Int,
    val proposalCount: Int,
    val eventCount: Int,
    val verified: Boolean
)

@Dao
interface JarvisBrainDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putArtifacts(rows: List<ArtifactRecordEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putProposals(rows: List<ProposalRecordEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putEvents(rows: List<TelemetryRecordEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putMemoryFact(row: MemoryFactEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putSkillExecution(row: SkillExecutionEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putMigrationState(row: BrainMigrationStateEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putApprovalReceipts(rows: List<ApprovalReceiptEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putRejectedCandidates(rows: List<RejectedCandidateEntity>)

    @Query("DELETE FROM agent_artifacts") suspend fun clearArtifacts()
    @Query("DELETE FROM change_proposals") suspend fun clearProposals()
    @Query("DELETE FROM telemetry_events") suspend fun clearEvents()
    @Query("DELETE FROM approval_receipts") suspend fun clearApprovalReceipts()
    @Query("DELETE FROM rejected_candidates") suspend fun clearRejectedCandidates()
    @Query("SELECT * FROM brain_migration_state WHERE id = 1 LIMIT 1") suspend fun migrationState(): BrainMigrationStateEntity?
    @Query("SELECT COUNT(*) FROM agent_artifacts") suspend fun artifactCount(): Int
    @Query("SELECT COUNT(*) FROM change_proposals") suspend fun proposalCount(): Int
    @Query("SELECT COUNT(*) FROM telemetry_events") suspend fun eventCount(): Int
    @Query("SELECT COUNT(*) FROM approval_receipts") suspend fun approvalReceiptCount(): Int
    @Query("SELECT COUNT(*) FROM rejected_candidates") suspend fun rejectedCandidateCount(): Int
    @Query("SELECT * FROM approval_receipts") suspend fun allApprovalReceipts(): List<ApprovalReceiptEntity>
    @Query("SELECT * FROM rejected_candidates") suspend fun allRejectedCandidates(): List<RejectedCandidateEntity>
    @Query("SELECT * FROM agent_artifacts") suspend fun allArtifacts(): List<ArtifactRecordEntity>
    @Query("SELECT * FROM change_proposals") suspend fun allProposals(): List<ProposalRecordEntity>
    @Query("SELECT * FROM telemetry_events") suspend fun allEvents(): List<TelemetryRecordEntity>
    @Query("SELECT * FROM memory_facts WHERE deletedAt IS NULL ORDER BY updatedAt DESC") suspend fun activeMemoryFacts(): List<MemoryFactEntity>
    @Query("SELECT * FROM memory_facts WHERE id = :id LIMIT 1") suspend fun memoryFact(id: String): MemoryFactEntity?
    @Query("UPDATE memory_facts SET deletedAt = :deletedAt, updatedAt = :deletedAt WHERE id = :id") suspend fun softDeleteMemoryFact(id: String, deletedAt: Long)
}

@Database(
    entities = [ArtifactRecordEntity::class, ProposalRecordEntity::class, TelemetryRecordEntity::class,
        MemoryFactEntity::class, SkillExecutionEntity::class, ApprovalReceiptEntity::class,
        RejectedCandidateEntity::class, BrainMigrationStateEntity::class],
    version = 1,
    exportSchema = false
)
abstract class JarvisBrainDatabase : RoomDatabase() {
    abstract fun dao(): JarvisBrainDao

    companion object {
        @Volatile private var instance: JarvisBrainDatabase? = null
        fun get(context: Context): JarvisBrainDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, JarvisBrainDatabase::class.java, "jarvis_brain.db")
                .build().also { instance = it }
        }
    }
}
