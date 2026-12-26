package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.CharacterSpeakerEntity
import com.example.data.DialogueSegmentEntity
import com.example.data.DubbingOptions
import com.example.data.DubbingProjectEntity
import com.example.data.ProjectRepository
import com.example.data.SegmentStatus
import com.example.data.VoiceGender
import com.example.media.SubtitleExporter
import com.example.media.ThaiAudioMixer
import com.example.media.TimelineAudioClip
import com.example.media.UrlMediaImporter
import com.example.media.UrlValidationResult
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.io.path.createTempDirectory

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ThaiDubFeaturesTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: ProjectRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = ProjectRepository(db.projectDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun srtExporter_formatsTimestampsAndBuildsValidThaiSubtitles() {
        assertEquals("00:00:00,000", SubtitleExporter.formatSrtTimestamp(0L))
        assertEquals("00:01:05,250", SubtitleExporter.formatSrtTimestamp(65_250L))
        assertEquals("01:02:03,009", SubtitleExporter.formatSrtTimestamp(3_723_009L))

        val segments = listOf(
            DialogueSegmentEntity(
                id = 2,
                projectId = 1,
                speakerKey = "S2",
                orderIndex = 1,
                startMs = 3_200L,
                endMs = 6_000L,
                originalText = "I promise",
                thaiText = "ฉันสัญญาค่ะ",
            ),
            DialogueSegmentEntity(
                id = 1,
                projectId = 1,
                speakerKey = "S1",
                orderIndex = 0,
                startMs = 500L,
                endMs = 2_800L,
                originalText = "Wait for me",
                thaiText = "รอผมด้วยนะครับ",
            ),
        )

        val srt = SubtitleExporter.buildSrtContent(segments)
        assertTrue(srt.contains("1\r\n00:00:00,500 --> 00:00:02,800\r\nรอผมด้วยนะครับ"))
        assertTrue(srt.contains("2\r\n00:00:03,200 --> 00:00:06,000\r\nฉันสัญญาค่ะ"))
        assertEquals("", SubtitleExporter.buildSrtContent(emptyList()))
    }

    @Test
    fun urlValidator_acceptsAuthorizedHttpsAndBlocksPrivateHosts() {
        assertTrue(
            UrlMediaImporter.validateMediaUrl("https://example.com/drama/sample.mp4") is UrlValidationResult.Valid
        )
        assertTrue(
            UrlMediaImporter.validateMediaUrl("") is UrlValidationResult.Invalid
        )
        assertTrue(
            UrlMediaImporter.validateMediaUrl("ftp://example.com/video.mp4") is UrlValidationResult.Invalid
        )
        assertTrue(
            UrlMediaImporter.validateMediaUrl("http://localhost:8080/video.mp4") is UrlValidationResult.Invalid
        )
        assertTrue(
            UrlMediaImporter.validateMediaUrl("http://127.0.0.1/video.mp4") is UrlValidationResult.Invalid
        )
    }

    @Test
    fun dubbingOptions_containsExpectedThaiEmotionsAndExportResolutions() {
        assertTrue(DubbingOptions.emotions.containsAll(listOf("ปกติ", "ดีใจ", "เศร้า", "โกรธ", "ตื่นเต้น", "กระซิบ")))
        assertEquals(listOf(480, 720, 1080), DubbingOptions.exportResolutions)
        assertEquals(3, DubbingOptions.subtitlePositions.size)
    }

    @Test
    fun roomV2Schema_persistsTrimSubtitlesJobStateAndSegmentControls() = runTest {
        val projectId = repository.createProject(
            DubbingProjectEntity(
                title = "ทดสอบงานเบื้องหลัง",
                sourcePath = "/tmp/sample.mp4",
                durationMs = 15_000L,
                trimStartMs = 1_000L,
                trimEndMs = 12_000L,
                subtitleEnabled = true,
                subtitleSizeSp = 18f,
                subtitlePosition = "TOP",
                exportResolution = 1080,
                audioQuality = "HIGH",
                jobWorkId = "work-123",
                jobProgressPct = 50,
                jobStage = "DUBBING",
            )
        )

        repository.saveAnalysisResult(
            projectId = projectId,
            detectedLanguage = "เกาหลี",
            speakers = listOf(
                CharacterSpeakerEntity(
                    projectId = projectId,
                    speakerKey = "S1",
                    displayName = "พระเอก",
                    gender = VoiceGender.MALE.name,
                    voiceId = "Charon",
                )
            ),
            segments = listOf(
                DialogueSegmentEntity(
                    projectId = projectId,
                    speakerKey = "S1",
                    orderIndex = 0,
                    startMs = 1_000L,
                    endMs = 4_000L,
                    originalText = "Hello",
                    thaiText = "สวัสดีครับ",
                    emotion = "ดีใจ",
                    speedOverride = 1.15f,
                    toneLabel = "สดใส",
                    volumeGain = 1.2f,
                    status = SegmentStatus.PENDING.name,
                )
            ),
        )

        val savedProject = repository.getProject(projectId)
        assertNotNull(savedProject)
        assertEquals(1_000L, savedProject!!.trimStartMs)
        assertEquals(12_000L, savedProject.trimEndMs)
        assertEquals(18f, savedProject.subtitleSizeSp)
        assertEquals("TOP", savedProject.subtitlePosition)
        assertEquals(1080, savedProject.exportResolution)
        assertEquals(50, savedProject.jobProgressPct)
        assertEquals("DUBBING", savedProject.jobStage)

        val savedSegments = repository.getSegments(projectId)
        assertEquals(1, savedSegments.size)
        assertEquals("ดีใจ", savedSegments.first().emotion)
        assertEquals(1.15f, savedSegments.first().speedOverride)
        assertEquals("สดใส", savedSegments.first().toneLabel)
        assertEquals(1.2f, savedSegments.first().volumeGain)
    }

    @Test
    fun audioMixer_appliesPerSegmentSpeedOverrideAndVolumeGain() = runTest {
        val tempDir = createTempDirectory("thaidub_mix_test").toFile()
        try {
            val sampleRate = 24_000
            val oneSecSamples = sampleRate
            val pcm = ByteArray(oneSecSamples * 2)
            for (i in 0 until oneSecSamples) {
                val sample = ((Math.sin(2.0 * Math.PI * 440.0 * i / sampleRate) * 16000.0)).toInt().toShort()
                pcm[i * 2] = (sample.toInt() and 0xFF).toByte()
                pcm[i * 2 + 1] = ((sample.toInt() shr 8) and 0xFF).toByte()
            }
            val clipFile = File(tempDir, "tone.wav")
            ThaiAudioMixer.writePcmOrWav(pcm, sampleRate, clipFile)

            val masterOut = File(tempDir, "master.wav")
            val result = ThaiAudioMixer.mixTimeline(
                clips = listOf(
                    TimelineAudioClip(
                        segmentId = 99L,
                        wavPath = clipFile.absolutePath,
                        startMs = 0L,
                        endMs = 1_200L,
                        speedOverride = 1.25f,
                        volumeGain = 1.1f,
                    )
                ),
                videoDurationMs = 2_000L,
                outputFile = masterOut,
                isImageProject = false,
                dubGain = 1.0f,
            )

            assertTrue(masterOut.exists() && masterOut.length() > 1000L)
            val adj = result.segmentAdjustments[99L]
            assertNotNull(adj)
            // 1.0s audio sped up by 1.25x should be ~800ms
            assertTrue("Expected adjusted duration ~800ms, got ${adj!!.first}", adj.first in 700L..900L)
            assertTrue(result.lipSyncEnvelope.isNotEmpty())
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
