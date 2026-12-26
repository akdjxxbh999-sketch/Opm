package com.example.data

enum class MediaType { VIDEO, IMAGE }

enum class ProjectStatus { DRAFT, ANALYZED, DUBBED, EXPORTED }

enum class VoiceGender { MALE, FEMALE }

enum class SegmentStatus { PENDING, GENERATING, READY, ERROR }

data class ThaiVoiceProfile(
    val id: String,          // Gemini TTS prebuilt voiceName
    val thaiName: String,
    val gender: VoiceGender,
    val roleTag: String,
    val description: String,
    val sampleLine: String,
    val stylePrompt: String,
)

object VoiceCatalog {
    val voices: List<ThaiVoiceProfile> = listOf(
        // Male Voices
        ThaiVoiceProfile(
            id = "Charon",
            thaiName = "ภาคภูมิ",
            gender = VoiceGender.MALE,
            roleTag = "พระเอก • สุขุม",
            description = "โทนทุ้มนุ่ม ลุ่มลึก น่าเชื่อถือ เหมาะกับพระเอกละครและซีรีส์ดราม่า",
            sampleLine = "ไม่ว่าจะเกิดอะไรขึ้น ผมจะไม่มีวันปล่อยมือจากคุณครับ",
            stylePrompt = "พูดภาษาไทยด้วยน้ำเสียงผู้ชายทุ้มนุ่ม สุขุม อบอุ่น แบบนักพากย์พระเอกละครมืออาชีพ"
        ),
        ThaiVoiceProfile(
            id = "Orus",
            thaiName = "คชา",
            gender = VoiceGender.MALE,
            roleTag = "หนักแน่น • จริงจัง",
            description = "เสียงเข้ม ดุดัน มีอำนาจ เหมาะกับบทเจ้านาย ผู้ใหญ่ หรือตัวละครสายเข้ม",
            sampleLine = "เรื่องนี้ไม่ใช่เรื่องเล่นๆ คุณต้องตัดสินใจให้เด็ดขาดเดี๋ยวนี้",
            stylePrompt = "พูดภาษาไทยด้วยน้ำเสียงผู้ชายเข้ม หนักแน่น จริงจัง ทรงอำนาจ แบบนักพากย์ละครไทย"
        ),
        ThaiVoiceProfile(
            id = "Puck",
            thaiName = "ณัฐพล",
            gender = VoiceGender.MALE,
            roleTag = "สดใส • ขี้เล่น",
            description = "เสียงหนุ่มร่าเริง พูดคล่อง มีชีวิตชีวา เหมาะกับละครคอมเมดี้และวัยรุ่น",
            sampleLine = "โอ๊ย ใจเย็นๆ ก่อนสิครับ เรื่องแค่นี้เดี๋ยวผมจัดการให้เอง!",
            stylePrompt = "พูดภาษาไทยด้วยน้ำเสียงผู้ชายสดใส ขี้เล่น เป็นกันเอง อารมณ์ดี แบบนักพากย์ซีรีส์คอมเมดี้"
        ),
        ThaiVoiceProfile(
            id = "Fenrir",
            thaiName = "ธันวา",
            gender = VoiceGender.MALE,
            roleTag = "ทรงพลัง • แอ็กชัน",
            description = "เสียงเร้าใจ มีพลังสูง เหมาะกับฉากปะทะ ตื่นเต้น และฉากไคลแมกซ์",
            sampleLine = "รีบออกไปจากที่นี่เร็ว! เรามีเวลาไม่ถึงนาทีแล้ว!",
            stylePrompt = "พูดภาษาไทยด้วยน้ำเสียงผู้ชายทรงพลัง ตื่นเต้น เร่งเร้า แบบนักพากย์ภาพยนตร์แอ็กชัน"
        ),
        // Female Voices
        ThaiVoiceProfile(
            id = "Kore",
            thaiName = "พิมพา",
            gender = VoiceGender.FEMALE,
            roleTag = "นางเอก • มั่นใจ",
            description = "เสียงคมชัด มีเสน่ห์ มั่นใจในตัวเอง เหมาะกับนางเอกละครยุคใหม่",
            sampleLine = "ฉันไม่ได้อ่อนแอเหมือนเมื่อก่อนแล้ว ต่อไปนี้ฉันจะปกป้องตัวเองค่ะ",
            stylePrompt = "พูดภาษาไทยด้วยน้ำเสียงผู้หญิงคมชัด มั่นใจ มีเสน่ห์ แบบนักพากย์นางเอกละครไทย"
        ),
        ThaiVoiceProfile(
            id = "Aoede",
            thaiName = "ลลิตา",
            gender = VoiceGender.FEMALE,
            roleTag = "นุ่มนวล • ดราม่าซึ้ง",
            description = "โทนหวาน ละมุน ถ่ายทอดอารมณ์ลึกซึ้ง เหมาะกับฉากโรแมนติกและเศร้า",
            sampleLine = "ขอบคุณที่อยู่เคียงข้างฉันมาตลอดนะคะ ฉันไม่เคยลืมเลย",
            stylePrompt = "พูดภาษาไทยด้วยน้ำเสียงผู้หญิงนุ่มนวล หวานละมุน ซาบซึ้ง แบบนักพากย์ฉากโรแมนติกดราม่า"
        ),
        ThaiVoiceProfile(
            id = "Leda",
            thaiName = "มินตรา",
            gender = VoiceGender.FEMALE,
            roleTag = "อ่อนเยาว์ • ร่าเริง",
            description = "เสียงใส น่ารัก สดชื่น เหมาะกับน้องสาว เพื่อนสนิท และตัวละครวัยรุ่น",
            sampleLine = "จริงเหรอคะ! วันนี้ต้องเป็นวันที่ดีที่สุดแน่ๆ เลย!",
            stylePrompt = "พูดภาษาไทยด้วยน้ำเสียงผู้หญิงอ่อนเยาว์ สดใส ร่าเริง น่ารัก แบบนักพากย์ซีรีส์วัยรุ่น"
        ),
        ThaiVoiceProfile(
            id = "Zephyr",
            thaiName = "อารยา",
            gender = VoiceGender.FEMALE,
            roleTag = "โปร • ผู้บรรยาย",
            description = "เสียงชัดเจน จังหวะลงตัว ฟังสบาย เหมาะกับผู้บรรยายและฉากเล่าเรื่อง",
            sampleLine = "คืนนั้นคือจุดเริ่มต้นของความลับที่เปลี่ยนชีวิตทุกคนไปตลอดกาล",
            stylePrompt = "พูดภาษาไทยด้วยน้ำเสียงผู้หญิงชัดเจน น่าติดตาม จังหวะสม่ำเสมอ แบบผู้บรรยายละครโทรทัศน์"
        ),
    )

    fun findById(id: String): ThaiVoiceProfile =
        voices.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: voices.first()

    fun defaultVoiceForGender(gender: VoiceGender, index: Int = 0): ThaiVoiceProfile {
        val pool = voices.filter { it.gender == gender }
        return pool[index % pool.size]
    }
}

/**
 * Future-ready monetization configuration.
 * All features are completely free with zero sign-up required in v1.0.
 */
object BillingPlanConfig {
    const val CURRENT_VERSION_LABEL = "1.0"
    const val ALL_FEATURES_FREE = true
    const val REQUIRES_LOGIN = false
    const val CURRENT_TIER_NAME = "Free Access v1"
    const val FUTURE_SUBSCRIPTION_ENABLED = false
    const val FUTURE_TOPUP_ENABLED = false
}

object DubbingOptions {
    val emotions: List<String> = listOf(
        "ปกติ",
        "ดีใจ",
        "เศร้า",
        "โกรธ",
        "ตื่นเต้น",
        "กระซิบ",
        "อ่อนโยน",
        "จริงจัง",
    )

    val tones: List<String> = listOf(
        "ปกติ",
        "นุ่มนวล",
        "เข้มข้น",
        "สดใส",
        "สุขุม",
        "เร่งเร้า",
    )

    val exportResolutions: List<Int> = listOf(480, 720, 1080)

    val subtitlePositions: List<Pair<String, String>> = listOf(
        "TOP" to "ด้านบน",
        "CENTER" to "กึ่งกลาง",
        "BOTTOM" to "ด้านล่าง",
    )

    val audioQualities: List<Pair<String, String>> = listOf(
        "STANDARD" to "มาตรฐาน",
        "HIGH" to "คมชัดสูง",
    )
}
