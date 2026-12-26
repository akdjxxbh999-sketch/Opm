package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.data.VoiceCatalog
import com.example.data.VoiceGender
import com.example.media.ThaiAudioMixer
import com.example.media.TimelineAudioClip
import com.example.ui.FeaturedCharacters
import com.example.ui.StudioUiState
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.ThaiDubTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ThaiDubUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `featured characters count is exactly 3 with both male and female voices`() {
        assertEquals(3, FeaturedCharacters.list.size)
        val genders = FeaturedCharacters.list.map { it.profile.gender }.toSet()
        assertTrue(genders.contains(VoiceGender.MALE))
        assertTrue(genders.contains(VoiceGender.FEMALE))
    }

    @Test
    fun `voice catalog retains all 8 Thai male and female voices`() {
        assertEquals(8, VoiceCatalog.voices.size)
        assertEquals(4, VoiceCatalog.voices.count { it.gender == VoiceGender.MALE })
        assertEquals(4, VoiceCatalog.voices.count { it.gender == VoiceGender.FEMALE })
    }

    @Test
    fun `home screen renders logo import buttons 3 characters and opens detail sheet`() {
        var selectedVoiceId = "Kore"
        composeTestRule.setContent {
            ThaiDubTheme {
                StudioScreen(
                    recentProjects = emptyList(),
                    uiState = StudioUiState(preferredVoiceId = selectedVoiceId),
                    onImportVideo = {},
                    onImportImage = {},
                    onOpenProject = {},
                    onPreviewVoice = {},
                    onSelectDefaultVoice = { selectedVoiceId = it.id },
                    onViewAllProjects = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("ThaiDub AI").assertIsDisplayed()
        composeTestRule.onNodeWithTag("import_video_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("import_image_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_char_Kore").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_char_Charon").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_char_Aoede").assertIsDisplayed()

        // Tap Charon (ภาคภูมิ) and verify sheet opens & selects default voice
        composeTestRule.onNodeWithTag("home_char_Charon").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("char_sheet_preview").assertIsDisplayed()
        composeTestRule.onNodeWithTag("char_sheet_use_voice").performClick()
        composeTestRule.waitForIdle()
        assertEquals("Charon", selectedVoiceId)
    }

    @Test
    fun `home screen shows processing card when analyzing or dubbing`() {
        composeTestRule.setContent {
            ThaiDubTheme {
                StudioScreen(
                    recentProjects = emptyList(),
                    uiState = StudioUiState(
                        isAnalyzing = true,
                        activeProcessingLabel = "กำลังแยกตัวละครและแปลบทไทย…",
                    ),
                    onImportVideo = {},
                    onImportImage = {},
                    onOpenProject = {},
                    onPreviewVoice = {},
                    onSelectDefaultVoice = {},
                    onViewAllProjects = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_processing_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("กำลังแยกตัวละครและแปลบทไทย…").assertIsDisplayed()
    }

    @Test
    fun `audio mixer wraps pcm to wav and generates lip sync envelope`() = runBlocking {
        val tempDir = kotlin.io.path.createTempDirectory("thaidub_test").toFile()
        try {
            val sampleRate = 24000
            val samples = sampleRate / 2 // 500ms tone
            val bb = ByteBuffer.allocate(samples * 2).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until samples) {
                val value = (kotlin.math.sin(2.0 * Math.PI * 440.0 * i / sampleRate) * 16000.0).toInt()
                bb.putShort(value.toShort())
            }
            val segFile = File(tempDir, "seg.wav")
            val writtenDur = ThaiAudioMixer.writePcmOrWav(bb.array(), sampleRate, segFile)
            assertTrue(segFile.exists() && segFile.length() > 44L)
            assertTrue(writtenDur in 450L..550L)

            val masterFile = File(tempDir, "master.wav")
            val mixed = ThaiAudioMixer.mixTimeline(
                clips = listOf(TimelineAudioClip(1L, segFile.absolutePath, 200L, 700L)),
                videoDurationMs = 2000L,
                outputFile = masterFile,
                isImageProject = false,
            )
            assertTrue(masterFile.exists() && masterFile.length() > 44L)
            assertTrue("Expected non-empty lip-sync envelope", mixed.lipSyncEnvelope.isNotEmpty())
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
