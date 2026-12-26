package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query("SELECT * FROM dubbing_projects ORDER BY updatedAt DESC")
    fun observeAllProjects(): Flow<List<DubbingProjectEntity>>

    @Query("SELECT * FROM dubbing_projects WHERE id = :projectId")
    fun observeProject(projectId: Long): Flow<DubbingProjectEntity?>

    @Query("SELECT * FROM dubbing_projects WHERE id = :projectId")
    suspend fun getProject(projectId: Long): DubbingProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: DubbingProjectEntity): Long

    @Update
    suspend fun updateProject(project: DubbingProjectEntity)

    @Query("DELETE FROM dubbing_projects WHERE id = :projectId")
    suspend fun deleteProjectById(projectId: Long)

    // Speakers
    @Query("SELECT * FROM character_speakers WHERE projectId = :projectId ORDER BY id ASC")
    fun observeSpeakers(projectId: Long): Flow<List<CharacterSpeakerEntity>>

    @Query("SELECT * FROM character_speakers WHERE projectId = :projectId ORDER BY id ASC")
    suspend fun getSpeakers(projectId: Long): List<CharacterSpeakerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSpeakers(speakers: List<CharacterSpeakerEntity>)

    @Update
    suspend fun updateSpeaker(speaker: CharacterSpeakerEntity)

    @Query("DELETE FROM character_speakers WHERE projectId = :projectId")
    suspend fun deleteSpeakersForProject(projectId: Long)

    // Dialogue Segments
    @Query("SELECT * FROM dialogue_segments WHERE projectId = :projectId ORDER BY orderIndex ASC, startMs ASC")
    fun observeSegments(projectId: Long): Flow<List<DialogueSegmentEntity>>

    @Query("SELECT * FROM dialogue_segments WHERE projectId = :projectId ORDER BY orderIndex ASC, startMs ASC")
    suspend fun getSegments(projectId: Long): List<DialogueSegmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSegment(segment: DialogueSegmentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSegments(segments: List<DialogueSegmentEntity>)

    @Update
    suspend fun updateSegment(segment: DialogueSegmentEntity)

    @Query("DELETE FROM dialogue_segments WHERE id = :segmentId")
    suspend fun deleteSegmentById(segmentId: Long)

    @Query("DELETE FROM dialogue_segments WHERE projectId = :projectId")
    suspend fun deleteSegmentsForProject(projectId: Long)

    @Transaction
    suspend fun replaceAnalysis(
        projectId: Long,
        speakers: List<CharacterSpeakerEntity>,
        segments: List<DialogueSegmentEntity>,
    ) {
        deleteSpeakersForProject(projectId)
        deleteSegmentsForProject(projectId)
        insertSpeakers(speakers)
        insertSegments(segments)
    }
}
