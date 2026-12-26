package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "dubbing_projects")
data class DubbingProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val mediaType: String = MediaType.VIDEO.name,
    val sourcePath: String,
    val thumbnailPath: String? = null,
    val durationMs: Long = 0L,
    val sourceLanguage: String = "ตรวจจับอัตโนมัติ",
    val masterDubAudioPath: String? = null,
    val lipSyncEnvelopeJson: String? = null,
    val lipSyncEnabled: Boolean = true,
    val originalVolume: Float = 0.12f,
    val dubVolume: Float = 1.0f,
    val exportedVideoUri: String? = null,
    val exportedFilePath: String? = null,
    val status: String = ProjectStatus.DRAFT.name,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,
    val subtitleEnabled: Boolean = true,
    val subtitleSizeSp: Float = 15f,
    val subtitlePosition: String = "BOTTOM",
    val exportResolution: Int = 720,
    val audioQuality: String = "HIGH",
    val jobWorkId: String? = null,
    val jobProgressPct: Int = 0,
    val jobStage: String = "IDLE",
    val jobError: String? = null,
)

@Entity(
    tableName = "character_speakers",
    foreignKeys = [
        ForeignKey(
            entity = DubbingProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("projectId")]
)
data class CharacterSpeakerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val speakerKey: String,
    val displayName: String,
    val gender: String = VoiceGender.MALE.name,
    val voiceId: String = "Charon",
    val colorIndex: Int = 0,
)

@Entity(
    tableName = "dialogue_segments",
    foreignKeys = [
        ForeignKey(
            entity = DubbingProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("projectId")]
)
data class DialogueSegmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val speakerKey: String,
    val orderIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val originalText: String,
    val thaiText: String,
    val emotion: String = "ปกติ",
    val lipSyncHint: String = "จังหวะปกติ",
    val audioFilePath: String? = null,
    val audioDurationMs: Long = 0L,
    val speedRatio: Float = 1.0f,
    val status: String = SegmentStatus.PENDING.name,
    val errorMessage: String? = null,
    val speedOverride: Float = 1.0f,
    val toneLabel: String = "ปกติ",
    val volumeGain: Float = 1.0f,
)
