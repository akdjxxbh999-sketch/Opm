package com.example.data

import kotlinx.coroutines.flow.Flow

class ProjectRepository(private val dao: ProjectDao) {
    val allProjects: Flow<List<DubbingProjectEntity>> = dao.observeAllProjects()

    fun observeProject(projectId: Long): Flow<DubbingProjectEntity?> =
        dao.observeProject(projectId)

    suspend fun getProject(projectId: Long): DubbingProjectEntity? =
        dao.getProject(projectId)

    fun observeSpeakers(projectId: Long): Flow<List<CharacterSpeakerEntity>> =
        dao.observeSpeakers(projectId)

    suspend fun getSpeakers(projectId: Long): List<CharacterSpeakerEntity> =
        dao.getSpeakers(projectId)

    fun observeSegments(projectId: Long): Flow<List<DialogueSegmentEntity>> =
        dao.observeSegments(projectId)

    suspend fun getSegments(projectId: Long): List<DialogueSegmentEntity> =
        dao.getSegments(projectId)

    suspend fun createProject(project: DubbingProjectEntity): Long =
        dao.insertProject(project)

    suspend fun updateProject(project: DubbingProjectEntity) {
        dao.updateProject(project.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteProject(projectId: Long) {
        dao.deleteProjectById(projectId)
    }

    suspend fun saveAnalysisResult(
        projectId: Long,
        detectedLanguage: String,
        speakers: List<CharacterSpeakerEntity>,
        segments: List<DialogueSegmentEntity>,
    ) {
        dao.replaceAnalysis(projectId, speakers, segments)
        dao.getProject(projectId)?.let { proj ->
            dao.updateProject(
                proj.copy(
                    sourceLanguage = detectedLanguage,
                    status = ProjectStatus.ANALYZED.name,
                    updatedAt = System.currentTimeMillis(),
                )
            )
        }
    }

    suspend fun updateSpeaker(speaker: CharacterSpeakerEntity) {
        dao.updateSpeaker(speaker)
    }

    suspend fun addSegment(segment: DialogueSegmentEntity): Long =
        dao.insertSegment(segment)

    suspend fun updateSegment(segment: DialogueSegmentEntity) {
        dao.updateSegment(segment)
    }

    suspend fun deleteSegment(segmentId: Long) {
        dao.deleteSegmentById(segmentId)
    }
}
