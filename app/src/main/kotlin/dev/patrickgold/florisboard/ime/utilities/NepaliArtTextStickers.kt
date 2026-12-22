/*
 * Copyright (C) 2026 The Akshar Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.patrickgold.florisboard.ime.utilities

import androidx.annotation.FontRes
import dev.patrickgold.florisboard.R

/**
 * Bundled SIL OFL 1.1 artistic Devanagari display typefaces for text-only stickers.
 */
enum class ArtisticFontStyle(
    val id: String,
    @FontRes val fontRes: Int,
    val labelEn: String,
    val labelNe: String,
) {
    CALLIGRAPHY(
        id = "yatra",
        fontRes = R.font.akshar_art_yatra_one,
        labelEn = "Calligraphy",
        labelNe = "हस्तलेखन",
    ),
    BRUSH(
        id = "kalam",
        fontRes = R.font.akshar_art_kalam_bold,
        labelEn = "Brush",
        labelNe = "ब्रस",
    ),
    POSTER(
        id = "rozha",
        fontRes = R.font.akshar_art_rozha_one,
        labelEn = "Poster",
        labelNe = "पोस्टर",
    ),
}

/**
 * Visual lettering treatments rendered on a transparent sticker canvas (no plain card box).
 */
enum class ArtisticTextDesign(val id: String) {
    /** 3D extruded comic pop-art typography with vibrant glyph gradient and sparkle bursts. */
    POP_3D("pop3d"),

    /** Calligraphic gradient lettering with a tapered ornamental brush swoosh underline. */
    FESTIVAL_SWASH("swash"),

    /** Glowing electric neon lettering halo with bold dark outline for hype/night slang. */
    NEON_VIBE("neon"),

    /** Tilted heavyweight stamp impact lettering with dynamic comic action rays. */
    COMIC_SLAM("slam"),

    /** Expressive hand-brushed lettering over a subtle sweeping watercolor/marker stroke. */
    BRUSH_SLASH("brush"),

    /** High-contrast poster display typography with twin ornamental diamond filigree accents. */
    ROYAL_SEAL("seal"),
}

/**
 * Color recipe for artistic text-only stickers.
 */
enum class ArtisticTextPalette(
    val id: String,
    val fillTopArgb: Int,
    val fillBottomArgb: Int,
    val extrusionArgb: Int,
    val outlineArgb: Int,
    val accentArgb: Int,
) {
    SUNSET_CRIMSON(
        id = "sunset_crimson",
        fillTopArgb = 0xFFFFD166.toInt(),
        fillBottomArgb = 0xFFE63946.toInt(),
        extrusionArgb = 0xFF6A0F24.toInt(),
        outlineArgb = 0xFF33111A.toInt(),
        accentArgb = 0xFFFFB703.toInt(),
    ),
    ROYAL_MARIGOLD(
        id = "royal_marigold",
        fillTopArgb = 0xFFFFF3B0.toInt(),
        fillBottomArgb = 0xFFFF7B00.toInt(),
        extrusionArgb = 0xFF8C2F00.toInt(),
        outlineArgb = 0xFF3D1900.toInt(),
        accentArgb = 0xFFE63946.toInt(),
    ),
    HIMALAYAN_ICE(
        id = "himalayan_ice",
        fillTopArgb = 0xFF90E0EF.toInt(),
        fillBottomArgb = 0xFF0077B6.toInt(),
        extrusionArgb = 0xFF03045E.toInt(),
        outlineArgb = 0xFF0B1D3A.toInt(),
        accentArgb = 0xFFFFD166.toInt(),
    ),
    NEON_POP(
        id = "neon_pop",
        fillTopArgb = 0xFFFF4DFF.toInt(),
        fillBottomArgb = 0xFF00E5FF.toInt(),
        extrusionArgb = 0xFF3A0CA3.toInt(),
        outlineArgb = 0xFF1A0933.toInt(),
        accentArgb = 0xFFFFEA00.toInt(),
    ),
    EMERALD_CHILL(
        id = "emerald_chill",
        fillTopArgb = 0xFFA7F3D0.toInt(),
        fillBottomArgb = 0xFF059669.toInt(),
        extrusionArgb = 0xFF064E3B.toInt(),
        outlineArgb = 0xFF052E16.toInt(),
        accentArgb = 0xFFFBBF24.toInt(),
    ),
    ROSE_MAYA(
        id = "rose_maya",
        fillTopArgb = 0xFFFFB3C6.toInt(),
        fillBottomArgb = 0xFFD90429.toInt(),
        extrusionArgb = 0xFF720026.toInt(),
        outlineArgb = 0xFF3D0016.toInt(),
        accentArgb = 0xFFFF8FAB.toInt(),
    ),
    CHAI_SPICE(
        id = "chai_spice",
        fillTopArgb = 0xFFFDE68A.toInt(),
        fillBottomArgb = 0xFFB45309.toInt(),
        extrusionArgb = 0xFF5C2804.toInt(),
        outlineArgb = 0xFF361804.toInt(),
        accentArgb = 0xFFEA580C.toInt(),
    ),
    ELECTRIC_LIME(
        id = "electric_lime",
        fillTopArgb = 0xFFD9F99D.toInt(),
        fillBottomArgb = 0xFF16A34A.toInt(),
        extrusionArgb = 0xFF14532D.toInt(),
        outlineArgb = 0xFF0A2E1A.toInt(),
        accentArgb = 0xFFFACC15.toInt(),
    ),
    DRAMATIC_VIOLET(
        id = "dramatic_violet",
        fillTopArgb = 0xFFE9D5FF.toInt(),
        fillBottomArgb = 0xFF7C3AED.toInt(),
        extrusionArgb = 0xFF3B0764.toInt(),
        outlineArgb = 0xFF240046.toInt(),
        accentArgb = 0xFFF43F5E.toInt(),
    ),
    FIRE_ROAST(
        id = "fire_roast",
        fillTopArgb = 0xFFFEE440.toInt(),
        fillBottomArgb = 0xFFFF006E.toInt(),
        extrusionArgb = 0xFF6A040F.toInt(),
        outlineArgb = 0xFF2B061E.toInt(),
        accentArgb = 0xFF00BBF9.toInt(),
    ),
}

/**
 * Motion choreography shared by animated character stickers, animated Momo Couple stickers,
 * and animated artistic text stickers.
 */
enum class StickerAnimationPreset(val id: String) {
    BOUNCE_CHEER("bounce_cheer"),
    NAMASTE_BOW("namaste_bow"),
    SHOCK_SHAKE("shock_shake"),
    LAUGH_WIGGLE("laugh_wiggle"),
    SLEEPY_FLOAT("sleepy_float"),
    RUSH_DASH("rush_dash"),
    PEEK_SWAY("peek_sway"),
    STEAM_WARM("steam_warm"),
    POP_ZOOM("pop_zoom"),
    NEON_PULSE("neon_pulse"),
    WAVE_FLOAT("wave_float"),
    SLAM_SHAKE("slam_shake"),
    // Momo Couple 2.4-second seamless romantic & playful loops
    COUPLE_HUG_HEARTS("couple_hug_hearts"),
    COUPLE_KISS_BLUSH("couple_kiss_blush"),
    COUPLE_POUT_PUFF("couple_pout_puff"),
    COUPLE_ROSE_OFFER("couple_rose_offer"),
    COUPLE_YEARNING("couple_yearning"),
    COUPLE_HOLD_HANDS("couple_hold_hands"),
    COUPLE_TEASE_BLUSH("couple_tease_blush"),
    COUPLE_HEART_EYES("couple_heart_eyes"),
    COUPLE_SHARE_ACHAR("couple_share_achar"),
    COUPLE_SLEEP_COZY("couple_sleep_cozy"),
    COUPLE_SQUISH_HUG("couple_squish_hug"),
    COUPLE_HIGH_FIVE("couple_high_five");

    val isMomoCouplePreset: Boolean
        get() = id.startsWith("couple_")
}

/**
 * Browsable categories for artistic Devanagari text-only stickers.
 */
enum class ArtisticTextCategory(
    val id: String,
    val labelEn: String,
    val labelNe: String,
) {
    GREETINGS("greetings", "Greetings", "शुभकामना"),
    HYPE("hype", "Hype & Chill", "बबाल र मस्त"),
    REACTIONS("reactions", "Reactions", "रिएक्सन"),
    BANTER("banter", "Banter", "गफ र रोस्ट"),
    LOVE_FOOD("love_food", "Love & Momo", "माया र खाजा"),
}

/**
 * One standalone artistic Devanagari text-only sticker (animated GIF in supported apps,
 * crisp static transparent PNG in static-only apps).
 */
data class NepaliArtTextSticker(
    val id: String,
    val category: ArtisticTextCategory,
    val text: String,
    val fontStyle: ArtisticFontStyle,
    val design: ArtisticTextDesign,
    val palette: ArtisticTextPalette,
    val animation: StickerAnimationPreset,
    val tiltDeg: Float = -4f,
)

/**
 * Curated collection of 116 standalone artistic Devanagari text-only stickers for Nepali chat,
 * spanning polite greetings, hype slang, dramatic reactions, playful banter, and love/tea/momo.
 */
object NepaliArtTextStickers {
    const val PACK_ID = "akshar_nepal_art_text_v1"

    private fun s(
        id: String,
        cat: ArtisticTextCategory,
        text: String,
        font: ArtisticFontStyle,
        design: ArtisticTextDesign,
        palette: ArtisticTextPalette,
        anim: StickerAnimationPreset,
        tilt: Float = -4f,
    ) = NepaliArtTextSticker(id, cat, text, font, design, palette, anim, tilt)

    val all: List<NepaliArtTextSticker> = listOf(
        // -------------------------------------------------------------------------
        // 1. Greetings & Warmth (20)
        // -------------------------------------------------------------------------
        s("art_namaste", ArtisticTextCategory.GREETINGS, "नमस्ते!", ArtisticFontStyle.CALLIGRAPHY, ArtisticTextDesign.FESTIVAL_SWASH, ArtisticTextPalette.SUNSET_CRIMSON, StickerAnimationPreset.NAMASTE_BOW, -3f),
        s("art_dhanyabad", ArtisticTextCategory.GREETINGS, "धन्यवाद!", ArtisticFontStyle.CALLIGRAPHY, ArtisticTextDesign.FESTIVAL_SWASH, ArtisticTextPalette.ROYAL_MARIGOLD, StickerAnimationPreset.NAMASTE_BOW, -2f),
        s("art_shubhaprabhat", ArtisticTextCategory.GREETINGS, "शुभप्रभात", ArtisticFontStyle.CALLIGRAPHY, ArtisticTextDesign.FESTIVAL_SWASH, ArtisticTextPalette.ROYAL_MARIGOLD, StickerAnimationPreset.STEAM_WARM, -3f),
        s("art_shubharatri", ArtisticTextCategory.GREETINGS, "शुभरात्रि", ArtisticFontStyle.CALLIGRAPHY, ArtisticTextDesign.NEON_VIBE, ArtisticTextPalette.HIMALAYAN_ICE, StickerAnimationPreset.SLEEPY_FLOAT, -2f),
        s("art_badhai_chha", ArtisticTextCategory.GREETINGS, "बधाइ छ", ArtisticFontStyle.POSTER, ArtisticTextDesign.POP_3D, ArtisticTextPalette.SUNSET_CRIMSON, StickerAnimationPreset.BOUNCE_CHEER, -4f),
        s("art_shubhakamana", ArtisticTextCategory.GREETINGS, "शुभकामना", ArtisticFontStyle.CALLIGRAPHY, ArtisticTextDesign.ROYAL_SEAL, ArtisticTextPalette.ROYAL_MARIGOLD, StickerAnimationPreset.STEAM_WARM, -2f),
        s("art_jaya_ho", ArtisticTextCategory.GREETINGS, "जय हो!", ArtisticFontStyle.POSTER, ArtisticTextDesign.POP_3D, ArtisticTextPalette.ROYAL_MARIGOLD, StickerAnimationPreset.POP_ZOOM, -5f),
        s("art_jaya_nepal", ArtisticTextCategory.GREETINGS, "जय नेपाल!", ArtisticFontStyle.CALLIGRAPHY, ArtisticTextDesign.ROYAL_SEAL, ArtisticTextPalette.SUNSET_CRIMSON, StickerAnimationPreset.POP_ZOOM, -2f),
        s("art_la_hai", ArtisticTextCategory.GREETINGS, "ल है!", ArtisticFontStyle.BRUSH, ArtisticTextDesign.BRUSH_SLASH, ArtisticTextPalette.EMERALD_CHILL, StickerAnimationPreset.WAVE_FLOAT, -4f),
        s("art_hunchha_ni", ArtisticTextCategory.GREETINGS, "हुन्छ नि!", ArtisticFontStyle.BRUSH, ArtisticTextDesign.POP_3D, ArtisticTextPalette.EMERALD_CHILL, StickerAnimationPreset.BOUNCE_CHEER, -3f),
        s("art_has", ArtisticTextCategory.GREETINGS, "हस्", ArtisticFontStyle.CALLIGRAPHY, ArtisticTextDesign.ROYAL_SEAL, ArtisticTextPalette.HIMALAYAN_ICE, StickerAnimationPreset.NAMASTE_BOW, -3f),
        s("art_hawas", ArtisticTextCategory.GREETINGS, "हवस्", ArtisticFontStyle.CALLIGRAPHY, ArtisticTextDesign.FESTIVAL_SWASH, ArtisticTextPalette.EMERALD_CHILL, StickerAnimationPreset.NAMASTE_BOW, -2f),
        s("art_aaudai_chhu", ArtisticTextCategory.GREETINGS, "आउँदै छु", ArtisticFontStyle.BRUSH, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.ROYAL_MARIGOLD, StickerAnimationPreset.RUSH_DASH, -5f),
        s("art_parkha_hai", ArtisticTextCategory.GREETINGS, "पर्ख है", ArtisticFontStyle.BRUSH, ArtisticTextDesign.BRUSH_SLASH, ArtisticTextPalette.HIMALAYAN_ICE, StickerAnimationPreset.PEEK_SWAY, -4f),
        s("art_bhetaula", ArtisticTextCategory.GREETINGS, "भेटौँला", ArtisticFontStyle.CALLIGRAPHY, ArtisticTextDesign.FESTIVAL_SWASH, ArtisticTextPalette.DRAMATIC_VIOLET, StickerAnimationPreset.WAVE_FLOAT, -3f),
        s("art_ramailo_gara", ArtisticTextCategory.GREETINGS, "रमाइलो गर", ArtisticFontStyle.BRUSH, ArtisticTextDesign.POP_3D, ArtisticTextPalette.ELECTRIC_LIME, StickerAnimationPreset.BOUNCE_CHEER, -4f),
        s("art_khyal_rakha", ArtisticTextCategory.GREETINGS, "ख्याल राख", ArtisticFontStyle.CALLIGRAPHY, ArtisticTextDesign.BRUSH_SLASH, ArtisticTextPalette.ROSE_MAYA, StickerAnimationPreset.WAVE_FLOAT, -2f),
        s("art_maaf_gara", ArtisticTextCategory.GREETINGS, "माफ गर", ArtisticFontStyle.BRUSH, ArtisticTextDesign.BRUSH_SLASH, ArtisticTextPalette.HIMALAYAN_ICE, StickerAnimationPreset.SHOCK_SHAKE, -3f),
        s("art_kehi_chhaina", ArtisticTextCategory.GREETINGS, "केही छैन", ArtisticFontStyle.BRUSH, ArtisticTextDesign.FESTIVAL_SWASH, ArtisticTextPalette.EMERALD_CHILL, StickerAnimationPreset.WAVE_FLOAT, -2f),
        s("art_chinta_nagara", ArtisticTextCategory.GREETINGS, "चिन्ता नगर", ArtisticFontStyle.CALLIGRAPHY, ArtisticTextDesign.ROYAL_SEAL, ArtisticTextPalette.HIMALAYAN_ICE, StickerAnimationPreset.WAVE_FLOAT, -3f),

        // -------------------------------------------------------------------------
        // 2. Hype & Chill (18)
        // -------------------------------------------------------------------------
        s("art_gajjab", ArtisticTextCategory.HYPE, "गज्जब", ArtisticFontStyle.POSTER, ArtisticTextDesign.POP_3D, ArtisticTextPalette.FIRE_ROAST, StickerAnimationPreset.POP_ZOOM, -5f),
        s("art_dami", ArtisticTextCategory.HYPE, "दामी", ArtisticFontStyle.POSTER, ArtisticTextDesign.NEON_VIBE, ArtisticTextPalette.NEON_POP, StickerAnimationPreset.NEON_PULSE, -5f),
        s("art_khatara", ArtisticTextCategory.HYPE, "खतरा", ArtisticFontStyle.POSTER, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.FIRE_ROAST, StickerAnimationPreset.SLAM_SHAKE, -6f),
        s("art_babal", ArtisticTextCategory.HYPE, "बबाल", ArtisticFontStyle.POSTER, ArtisticTextDesign.POP_3D, ArtisticTextPalette.SUNSET_CRIMSON, StickerAnimationPreset.BOUNCE_CHEER, -5f),
        s("art_kasto_majja", ArtisticTextCategory.HYPE, "कस्तो मज्जा", ArtisticFontStyle.BRUSH, ArtisticTextDesign.POP_3D, ArtisticTextPalette.ELECTRIC_LIME, StickerAnimationPreset.BOUNCE_CHEER, -4f),
        s("art_kya_baat", ArtisticTextCategory.HYPE, "क्या बात", ArtisticFontStyle.CALLIGRAPHY, ArtisticTextDesign.FESTIVAL_SWASH, ArtisticTextPalette.ROYAL_MARIGOLD, StickerAnimationPreset.POP_ZOOM, -4f),
        s("art_kada", ArtisticTextCategory.HYPE, "कडा", ArtisticFontStyle.POSTER, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.FIRE_ROAST, StickerAnimationPreset.SLAM_SHAKE, -6f),
        s("art_jhakas", ArtisticTextCategory.HYPE, "झकास", ArtisticFontStyle.POSTER, ArtisticTextDesign.NEON_VIBE, ArtisticTextPalette.NEON_POP, StickerAnimationPreset.NEON_PULSE, -5f),
        s("art_tanna", ArtisticTextCategory.HYPE, "टन्न", ArtisticFontStyle.BRUSH, ArtisticTextDesign.POP_3D, ArtisticTextPalette.ELECTRIC_LIME, StickerAnimationPreset.BOUNCE_CHEER, -4f),
        s("art_masta", ArtisticTextCategory.HYPE, "मस्त", ArtisticFontStyle.BRUSH, ArtisticTextDesign.BRUSH_SLASH, ArtisticTextPalette.EMERALD_CHILL, StickerAnimationPreset.WAVE_FLOAT, -4f),
        s("art_chill_hana", ArtisticTextCategory.HYPE, "चिल हान", ArtisticFontStyle.BRUSH, ArtisticTextDesign.NEON_VIBE, ArtisticTextPalette.HIMALAYAN_ICE, StickerAnimationPreset.WAVE_FLOAT, -4f),
        s("art_babal_handiyo", ArtisticTextCategory.HYPE, "बबाल हान्दियो", ArtisticFontStyle.POSTER, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.FIRE_ROAST, StickerAnimationPreset.BOUNCE_CHEER, -5f),
        s("art_aafnai_taalma", ArtisticTextCategory.HYPE, "आफ्नै तालमा", ArtisticFontStyle.BRUSH, ArtisticTextDesign.BRUSH_SLASH, ArtisticTextPalette.DRAMATIC_VIOLET, StickerAnimationPreset.WAVE_FLOAT, -3f),
        s("art_bro", ArtisticTextCategory.HYPE, "ब्रो", ArtisticFontStyle.POSTER, ArtisticTextDesign.POP_3D, ArtisticTextPalette.HIMALAYAN_ICE, StickerAnimationPreset.POP_ZOOM, -5f),
        s("art_jigri", ArtisticTextCategory.HYPE, "जिग्री", ArtisticFontStyle.CALLIGRAPHY, ArtisticTextDesign.POP_3D, ArtisticTextPalette.SUNSET_CRIMSON, StickerAnimationPreset.BOUNCE_CHEER, -4f),
        s("art_ke_chha_bro", ArtisticTextCategory.HYPE, "के छ ब्रो?", ArtisticFontStyle.BRUSH, ArtisticTextDesign.NEON_VIBE, ArtisticTextPalette.NEON_POP, StickerAnimationPreset.PEEK_SWAY, -4f),
        s("art_party_chahiyo", ArtisticTextCategory.HYPE, "पार्टी चाहियो", ArtisticFontStyle.POSTER, ArtisticTextDesign.POP_3D, ArtisticTextPalette.FIRE_ROAST, StickerAnimationPreset.BOUNCE_CHEER, -5f),
        s("art_single_jindabad", ArtisticTextCategory.HYPE, "सिङ्गल जिन्दावाद!", ArtisticFontStyle.POSTER, ArtisticTextDesign.ROYAL_SEAL, ArtisticTextPalette.DRAMATIC_VIOLET, StickerAnimationPreset.POP_ZOOM, -3f),

        // -------------------------------------------------------------------------
        // 3. Exclamations & Reactions (30)
        // -------------------------------------------------------------------------
        s("art_launa", ArtisticTextCategory.REACTIONS, "लौन!", ArtisticFontStyle.BRUSH, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.SUNSET_CRIMSON, StickerAnimationPreset.SHOCK_SHAKE, -5f),
        s("art_ammai", ArtisticTextCategory.REACTIONS, "आम्मै!", ArtisticFontStyle.POSTER, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.FIRE_ROAST, StickerAnimationPreset.SHOCK_SHAKE, -6f),
        s("art_oho", ArtisticTextCategory.REACTIONS, "ओहो!", ArtisticFontStyle.CALLIGRAPHY, ArtisticTextDesign.POP_3D, ArtisticTextPalette.ROYAL_MARIGOLD, StickerAnimationPreset.POP_ZOOM, -4f),
        s("art_aaha", ArtisticTextCategory.REACTIONS, "आहा!", ArtisticFontStyle.CALLIGRAPHY, ArtisticTextDesign.FESTIVAL_SWASH, ArtisticTextPalette.ROSE_MAYA, StickerAnimationPreset.WAVE_FLOAT, -3f),
        s("art_aiya", ArtisticTextCategory.REACTIONS, "ऐया!", ArtisticFontStyle.BRUSH, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.FIRE_ROAST, StickerAnimationPreset.SHOCK_SHAKE, -6f),
        s("art_uf", ArtisticTextCategory.REACTIONS, "उफ्!", ArtisticFontStyle.BRUSH, ArtisticTextDesign.BRUSH_SLASH, ArtisticTextPalette.DRAMATIC_VIOLET, StickerAnimationPreset.SLEEPY_FLOAT, -4f),
        s("art_dhat", ArtisticTextCategory.REACTIONS, "धत्!", ArtisticFontStyle.POSTER, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.SUNSET_CRIMSON, StickerAnimationPreset.SLAM_SHAKE, -5f),
        s("art_chhya", ArtisticTextCategory.REACTIONS, "छ्या!", ArtisticFontStyle.BRUSH, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.ELECTRIC_LIME, StickerAnimationPreset.SHOCK_SHAKE, -5f),
        s("art_baphre", ArtisticTextCategory.REACTIONS, "बाफ्रे!", ArtisticFontStyle.POSTER, ArtisticTextDesign.POP_3D, ArtisticTextPalette.FIRE_ROAST, StickerAnimationPreset.SHOCK_SHAKE, -6f),
        s("art_hatterika", ArtisticTextCategory.REACTIONS, "हत्तेरिका!", ArtisticFontStyle.BRUSH, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.ROYAL_MARIGOLD, StickerAnimationPreset.LAUGH_WIGGLE, -5f),
        s("art_ho_ra", ArtisticTextCategory.REACTIONS, "हो र?", ArtisticFontStyle.BRUSH, ArtisticTextDesign.POP_3D, ArtisticTextPalette.HIMALAYAN_ICE, StickerAnimationPreset.PEEK_SWAY, -4f),
        s("art_sanchai", ArtisticTextCategory.REACTIONS, "साँच्चै?", ArtisticFontStyle.CALLIGRAPHY, ArtisticTextDesign.POP_3D, ArtisticTextPalette.DRAMATIC_VIOLET, StickerAnimationPreset.PEEK_SWAY, -4f),
        s("art_ke_ho_para", ArtisticTextCategory.REACTIONS, "के हो पारा?", ArtisticFontStyle.POSTER, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.FIRE_ROAST, StickerAnimationPreset.SHOCK_SHAKE, -5f),
        s("art_haina_hola", ArtisticTextCategory.REACTIONS, "हैन होला", ArtisticFontStyle.BRUSH, ArtisticTextDesign.BRUSH_SLASH, ArtisticTextPalette.HIMALAYAN_ICE, StickerAnimationPreset.PEEK_SWAY, -3f),
        s("art_tyasto_pani", ArtisticTextCategory.REACTIONS, "त्यस्तो पनि", ArtisticFontStyle.BRUSH, ArtisticTextDesign.BRUSH_SLASH, ArtisticTextPalette.DRAMATIC_VIOLET, StickerAnimationPreset.PEEK_SWAY, -3f),
        s("art_kurai_nagarau", ArtisticTextCategory.REACTIONS, "कुरै नगरौँ", ArtisticFontStyle.POSTER, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.SUNSET_CRIMSON, StickerAnimationPreset.SLAM_SHAKE, -4f),
        s("art_hya_yaar", ArtisticTextCategory.REACTIONS, "ह्या यार!", ArtisticFontStyle.BRUSH, ArtisticTextDesign.BRUSH_SLASH, ArtisticTextPalette.CHAI_SPICE, StickerAnimationPreset.SLEEPY_FLOAT, -4f),
        s("art_hare_shiva", ArtisticTextCategory.REACTIONS, "हरे शिव!", ArtisticFontStyle.CALLIGRAPHY, ArtisticTextDesign.ROYAL_SEAL, ArtisticTextPalette.ROYAL_MARIGOLD, StickerAnimationPreset.SHOCK_SHAKE, -3f),
        s("art_ram_ram", ArtisticTextCategory.REACTIONS, "राम! राम!", ArtisticFontStyle.CALLIGRAPHY, ArtisticTextDesign.FESTIVAL_SWASH, ArtisticTextPalette.ROYAL_MARIGOLD, StickerAnimationPreset.NAMASTE_BOW, -2f),
        s("art_lau_maryo", ArtisticTextCategory.REACTIONS, "लौ मार्‍यो", ArtisticFontStyle.POSTER, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.FIRE_ROAST, StickerAnimationPreset.SHOCK_SHAKE, -6f),
        s("art_barbad_bho", ArtisticTextCategory.REACTIONS, "बर्बाद भो", ArtisticFontStyle.POSTER, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.SUNSET_CRIMSON, StickerAnimationPreset.SLAM_SHAKE, -5f),
        s("art_sakdina_ba", ArtisticTextCategory.REACTIONS, "सक्दिनँ बा", ArtisticFontStyle.BRUSH, ArtisticTextDesign.BRUSH_SLASH, ArtisticTextPalette.CHAI_SPICE, StickerAnimationPreset.SLEEPY_FLOAT, -4f),
        s("art_ati_bho", ArtisticTextCategory.REACTIONS, "अति भो", ArtisticFontStyle.POSTER, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.FIRE_ROAST, StickerAnimationPreset.SLAM_SHAKE, -5f),
        s("art_kati_saro", ArtisticTextCategory.REACTIONS, "कति सारो", ArtisticFontStyle.BRUSH, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.DRAMATIC_VIOLET, StickerAnimationPreset.SHOCK_SHAKE, -4f),
        s("art_tanab_chha", ArtisticTextCategory.REACTIONS, "तनाव छ", ArtisticFontStyle.BRUSH, ArtisticTextDesign.NEON_VIBE, ArtisticTextPalette.DRAMATIC_VIOLET, StickerAnimationPreset.SHOCK_SHAKE, -4f),
        s("art_dimag_kharab", ArtisticTextCategory.REACTIONS, "दिमाग खराब", ArtisticFontStyle.POSTER, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.FIRE_ROAST, StickerAnimationPreset.SLAM_SHAKE, -5f),
        s("art_khel_khattam", ArtisticTextCategory.REACTIONS, "खेल खत्तम", ArtisticFontStyle.POSTER, ArtisticTextDesign.ROYAL_SEAL, ArtisticTextPalette.SUNSET_CRIMSON, StickerAnimationPreset.SLAM_SHAKE, -4f),
        s("art_jindagi_jhand", ArtisticTextCategory.REACTIONS, "जिन्दगी झन्ड", ArtisticFontStyle.BRUSH, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.CHAI_SPICE, StickerAnimationPreset.LAUGH_WIGGLE, -4f),
        s("art_paisa_chhaina", ArtisticTextCategory.REACTIONS, "पैसा छैन", ArtisticFontStyle.POSTER, ArtisticTextDesign.POP_3D, ArtisticTextPalette.SUNSET_CRIMSON, StickerAnimationPreset.SHOCK_SHAKE, -5f),
        s("art_ma_ta_hide", ArtisticTextCategory.REACTIONS, "म त हिँडेँ", ArtisticFontStyle.BRUSH, ArtisticTextDesign.BRUSH_SLASH, ArtisticTextPalette.EMERALD_CHILL, StickerAnimationPreset.RUSH_DASH, -5f),

        // -------------------------------------------------------------------------
        // 4. Playful Banter & Street Slang (32)
        // -------------------------------------------------------------------------
        s("art_chup_lag", ArtisticTextCategory.BANTER, "चुप लाग्", ArtisticFontStyle.POSTER, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.FIRE_ROAST, StickerAnimationPreset.SLAM_SHAKE, -6f),
        s("art_najiska_na", ArtisticTextCategory.BANTER, "नजिस्क न", ArtisticFontStyle.BRUSH, ArtisticTextDesign.BRUSH_SLASH, ArtisticTextPalette.ROSE_MAYA, StickerAnimationPreset.LAUGH_WIGGLE, -4f),
        s("art_rag_nagara", ArtisticTextCategory.BANTER, "र्‍याग नगर", ArtisticFontStyle.BRUSH, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.FIRE_ROAST, StickerAnimationPreset.SHOCK_SHAKE, -5f),
        s("art_balai_bhayena", ArtisticTextCategory.BANTER, "बालै भएन", ArtisticFontStyle.POSTER, ArtisticTextDesign.NEON_VIBE, ArtisticTextPalette.NEON_POP, StickerAnimationPreset.WAVE_FLOAT, -4f),
        s("art_ke_matlab", ArtisticTextCategory.BANTER, "के मतलब?", ArtisticFontStyle.BRUSH, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.HIMALAYAN_ICE, StickerAnimationPreset.PEEK_SWAY, -4f),
        s("art_hawa_nakhau", ArtisticTextCategory.BANTER, "हावा नखाऊ", ArtisticFontStyle.BRUSH, ArtisticTextDesign.POP_3D, ArtisticTextPalette.ELECTRIC_LIME, StickerAnimationPreset.LAUGH_WIGGLE, -5f),
        s("art_gaph_nadeu", ArtisticTextCategory.BANTER, "गफ नदेऊ", ArtisticFontStyle.BRUSH, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.ROYAL_MARIGOLD, StickerAnimationPreset.LAUGH_WIGGLE, -4f),
        s("art_dherai_nabola", ArtisticTextCategory.BANTER, "धेरै नबोल", ArtisticFontStyle.POSTER, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.SUNSET_CRIMSON, StickerAnimationPreset.SLAM_SHAKE, -4f),
        s("art_hero_nabana", ArtisticTextCategory.BANTER, "हिरो नबन", ArtisticFontStyle.POSTER, ArtisticTextDesign.POP_3D, ArtisticTextPalette.DRAMATIC_VIOLET, StickerAnimationPreset.LAUGH_WIGGLE, -5f),
        s("art_nautanki", ArtisticTextCategory.BANTER, "नौटङ्की", ArtisticFontStyle.POSTER, ArtisticTextDesign.POP_3D, ArtisticTextPalette.FIRE_ROAST, StickerAnimationPreset.LAUGH_WIGGLE, -5f),
        s("art_natak_nagara", ArtisticTextCategory.BANTER, "नाटक नगर", ArtisticFontStyle.BRUSH, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.FIRE_ROAST, StickerAnimationPreset.SLAM_SHAKE, -4f),
        s("art_kasto_tori", ArtisticTextCategory.BANTER, "कस्तो तोरी", ArtisticFontStyle.BRUSH, ArtisticTextDesign.POP_3D, ArtisticTextPalette.ROYAL_MARIGOLD, StickerAnimationPreset.LAUGH_WIGGLE, -5f),
        s("art_tori_lahure", ArtisticTextCategory.BANTER, "तोरी लाहुरे", ArtisticFontStyle.POSTER, ArtisticTextDesign.ROYAL_SEAL, ArtisticTextPalette.CHAI_SPICE, StickerAnimationPreset.LAUGH_WIGGLE, -4f),
        s("art_jhur", ArtisticTextCategory.BANTER, "झुर", ArtisticFontStyle.POSTER, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.CHAI_SPICE, StickerAnimationPreset.SLEEPY_FLOAT, -5f),
        s("art_lastai_jhur", ArtisticTextCategory.BANTER, "लास्टै झुर", ArtisticFontStyle.BRUSH, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.DRAMATIC_VIOLET, StickerAnimationPreset.SHOCK_SHAKE, -5f),
        s("art_kasto_chiplu", ArtisticTextCategory.BANTER, "कस्तो चिप्लु", ArtisticFontStyle.BRUSH, ArtisticTextDesign.BRUSH_SLASH, ArtisticTextPalette.ELECTRIC_LIME, StickerAnimationPreset.LAUGH_WIGGLE, -4f),
        s("art_ullu", ArtisticTextCategory.BANTER, "उल्लु", ArtisticFontStyle.POSTER, ArtisticTextDesign.POP_3D, ArtisticTextPalette.ROYAL_MARIGOLD, StickerAnimationPreset.LAUGH_WIGGLE, -5f),
        s("art_latthak", ArtisticTextCategory.BANTER, "लट्ठक", ArtisticFontStyle.BRUSH, ArtisticTextDesign.POP_3D, ArtisticTextPalette.CHAI_SPICE, StickerAnimationPreset.LAUGH_WIGGLE, -4f),
        s("art_burukka_naufra", ArtisticTextCategory.BANTER, "बुरुक्क नउफ्र", ArtisticFontStyle.BRUSH, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.FIRE_ROAST, StickerAnimationPreset.BOUNCE_CHEER, -4f),
        s("art_furukka_napara", ArtisticTextCategory.BANTER, "फुरुक्क नपर", ArtisticFontStyle.BRUSH, ArtisticTextDesign.BRUSH_SLASH, ArtisticTextPalette.DRAMATIC_VIOLET, StickerAnimationPreset.LAUGH_WIGGLE, -4f),
        s("art_gaphadi", ArtisticTextCategory.BANTER, "गफाडी", ArtisticFontStyle.POSTER, ArtisticTextDesign.POP_3D, ArtisticTextPalette.ROYAL_MARIGOLD, StickerAnimationPreset.LAUGH_WIGGLE, -5f),
        s("art_chiplo_ghasne", ArtisticTextCategory.BANTER, "चिप्लो घस्ने", ArtisticFontStyle.BRUSH, ArtisticTextDesign.BRUSH_SLASH, ArtisticTextPalette.EMERALD_CHILL, StickerAnimationPreset.LAUGH_WIGGLE, -4f),
        s("art_hawa_kura", ArtisticTextCategory.BANTER, "हावा कुरा", ArtisticFontStyle.BRUSH, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.HIMALAYAN_ICE, StickerAnimationPreset.WAVE_FLOAT, -4f),
        s("art_lu_kha", ArtisticTextCategory.BANTER, "लु खा", ArtisticFontStyle.POSTER, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.FIRE_ROAST, StickerAnimationPreset.SLAM_SHAKE, -6f),
        s("art_lu_ja", ArtisticTextCategory.BANTER, "लु जा", ArtisticFontStyle.POSTER, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.SUNSET_CRIMSON, StickerAnimationPreset.RUSH_DASH, -6f),
        s("art_ja_yaar", ArtisticTextCategory.BANTER, "जा यार", ArtisticFontStyle.BRUSH, ArtisticTextDesign.BRUSH_SLASH, ArtisticTextPalette.CHAI_SPICE, StickerAnimationPreset.RUSH_DASH, -5f),
        s("art_broko_taal", ArtisticTextCategory.BANTER, "ब्रोको ताल", ArtisticFontStyle.BRUSH, ArtisticTextDesign.NEON_VIBE, ArtisticTextPalette.NEON_POP, StickerAnimationPreset.LAUGH_WIGGLE, -4f),
        s("art_mu_censored", ArtisticTextCategory.BANTER, "मु*#", ArtisticFontStyle.POSTER, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.FIRE_ROAST, StickerAnimationPreset.SLAM_SHAKE, -6f),
        s("art_sala_censored", ArtisticTextCategory.BANTER, "साला*#", ArtisticFontStyle.POSTER, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.SUNSET_CRIMSON, StickerAnimationPreset.SLAM_SHAKE, -6f),
        s("art_bhate", ArtisticTextCategory.BANTER, "भाते", ArtisticFontStyle.BRUSH, ArtisticTextDesign.POP_3D, ArtisticTextPalette.CHAI_SPICE, StickerAnimationPreset.LAUGH_WIGGLE, -5f),
        s("art_khattam_manchhe", ArtisticTextCategory.BANTER, "खत्तम मान्छे", ArtisticFontStyle.POSTER, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.DRAMATIC_VIOLET, StickerAnimationPreset.LAUGH_WIGGLE, -4f),
        s("art_ke_bakdaichhas", ArtisticTextCategory.BANTER, "के बक्दै छस्?", ArtisticFontStyle.BRUSH, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.FIRE_ROAST, StickerAnimationPreset.SHOCK_SHAKE, -5f),

        // -------------------------------------------------------------------------
        // 5. Love, Feelings, Tea & Momo (16)
        // -------------------------------------------------------------------------
        s("art_maya", ArtisticTextCategory.LOVE_FOOD, "माया", ArtisticFontStyle.CALLIGRAPHY, ArtisticTextDesign.FESTIVAL_SWASH, ArtisticTextPalette.ROSE_MAYA, StickerAnimationPreset.WAVE_FLOAT, -3f),
        s("art_samjhana", ArtisticTextCategory.LOVE_FOOD, "सम्झना", ArtisticFontStyle.CALLIGRAPHY, ArtisticTextDesign.FESTIVAL_SWASH, ArtisticTextPalette.DRAMATIC_VIOLET, StickerAnimationPreset.WAVE_FLOAT, -2f),
        s("art_maya_lagyo", ArtisticTextCategory.LOVE_FOOD, "माया लाग्यो", ArtisticFontStyle.CALLIGRAPHY, ArtisticTextDesign.BRUSH_SLASH, ArtisticTextPalette.ROSE_MAYA, StickerAnimationPreset.BOUNCE_CHEER, -3f),
        s("art_yaad_aayo", ArtisticTextCategory.LOVE_FOOD, "याद आयो", ArtisticFontStyle.CALLIGRAPHY, ArtisticTextDesign.FESTIVAL_SWASH, ArtisticTextPalette.DRAMATIC_VIOLET, StickerAnimationPreset.WAVE_FLOAT, -3f),
        s("art_man_paryo", ArtisticTextCategory.LOVE_FOOD, "मन पर्‍यो", ArtisticFontStyle.BRUSH, ArtisticTextDesign.POP_3D, ArtisticTextPalette.ROSE_MAYA, StickerAnimationPreset.BOUNCE_CHEER, -4f),
        s("art_makkha_pare", ArtisticTextCategory.LOVE_FOOD, "मख्ख परेँ", ArtisticFontStyle.BRUSH, ArtisticTextDesign.POP_3D, ArtisticTextPalette.ROYAL_MARIGOLD, StickerAnimationPreset.LAUGH_WIGGLE, -4f),
        s("art_laj_lagyo", ArtisticTextCategory.LOVE_FOOD, "लाज लाग्यो", ArtisticFontStyle.BRUSH, ArtisticTextDesign.BRUSH_SLASH, ArtisticTextPalette.ROSE_MAYA, StickerAnimationPreset.PEEK_SWAY, -4f),
        s("art_ris_uthyo", ArtisticTextCategory.LOVE_FOOD, "रिस उठ्यो", ArtisticFontStyle.POSTER, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.FIRE_ROAST, StickerAnimationPreset.SLAM_SHAKE, -5f),
        s("art_love_paryo", ArtisticTextCategory.LOVE_FOOD, "लभ पर्‍यो", ArtisticFontStyle.BRUSH, ArtisticTextDesign.NEON_VIBE, ArtisticTextPalette.ROSE_MAYA, StickerAnimationPreset.BOUNCE_CHEER, -4f),
        s("art_dhoka_bhayo", ArtisticTextCategory.LOVE_FOOD, "धोका भयो", ArtisticFontStyle.POSTER, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.DRAMATIC_VIOLET, StickerAnimationPreset.SHOCK_SHAKE, -5f),
        s("art_chiya_khaau", ArtisticTextCategory.LOVE_FOOD, "चिया खाऔँ", ArtisticFontStyle.CALLIGRAPHY, ArtisticTextDesign.FESTIVAL_SWASH, ArtisticTextPalette.CHAI_SPICE, StickerAnimationPreset.STEAM_WARM, -3f),
        s("art_momo_khaau", ArtisticTextCategory.LOVE_FOOD, "मःमः खाऔँ", ArtisticFontStyle.POSTER, ArtisticTextDesign.POP_3D, ArtisticTextPalette.SUNSET_CRIMSON, StickerAnimationPreset.BOUNCE_CHEER, -4f),
        s("art_chiya_hanau", ArtisticTextCategory.LOVE_FOOD, "चिया हानौँ", ArtisticFontStyle.BRUSH, ArtisticTextDesign.POP_3D, ArtisticTextPalette.CHAI_SPICE, StickerAnimationPreset.STEAM_WARM, -4f),
        s("art_momo_hanau", ArtisticTextCategory.LOVE_FOOD, "मःमः हानौँ", ArtisticFontStyle.BRUSH, ArtisticTextDesign.POP_3D, ArtisticTextPalette.FIRE_ROAST, StickerAnimationPreset.BOUNCE_CHEER, -5f),
        s("art_bhok_lagyo", ArtisticTextCategory.LOVE_FOOD, "भोक लाग्यो", ArtisticFontStyle.BRUSH, ArtisticTextDesign.COMIC_SLAM, ArtisticTextPalette.ROYAL_MARIGOLD, StickerAnimationPreset.SHOCK_SHAKE, -4f),
        s("art_nidra_lagyo", ArtisticTextCategory.LOVE_FOOD, "निद्रा लाग्यो", ArtisticFontStyle.BRUSH, ArtisticTextDesign.BRUSH_SLASH, ArtisticTextPalette.HIMALAYAN_ICE, StickerAnimationPreset.SLEEPY_FLOAT, -3f),
    )

    fun forCategory(category: ArtisticTextCategory): List<NepaliArtTextSticker> {
        return all.filter { it.category == category }
    }

    fun byId(id: String): NepaliArtTextSticker? {
        return all.firstOrNull { it.id == id }
    }

    /**
     * Picks a bold display font size in px for a 512px transparent text-only sticker canvas.
     */
    fun displayTextSizePx(text: String): Float {
        val len = text.trim().length
        return when {
            len <= 4 -> 148f
            len <= 7 -> 124f
            len <= 10 -> 104f
            len <= 14 -> 88f
            else -> 76f
        }
    }

    /**
     * Computes tight, proportional 3D extrusion and outline metrics for an artistic Devanagari
     * sticker at [textSizePx], keeping shadows close to glyphs so complex Devanagari matras and
     * two-line phrases remain crisp and legible.
     */
    fun extrusionMetrics(design: ArtisticTextDesign, textSizePx: Float): ArtTextExtrusionMetrics {
        val depth = when (design) {
            ArtisticTextDesign.POP_3D, ArtisticTextDesign.COMIC_SLAM -> 6
            ArtisticTextDesign.ROYAL_SEAL, ArtisticTextDesign.FESTIVAL_SWASH, ArtisticTextDesign.BRUSH_SLASH -> 4
            ArtisticTextDesign.NEON_VIBE -> 3
        }
        val stepX = (textSizePx * 0.0085f).coerceIn(0.65f, 1.15f)
        val stepY = (textSizePx * 0.0115f).coerceIn(0.85f, 1.45f)
        val strokeWidth = (textSizePx * 0.135f).coerceIn(9f, 17f)
        return ArtTextExtrusionMetrics(
            depth = depth,
            stepX = stepX,
            stepY = stepY,
            strokeWidth = strokeWidth,
        )
    }
}

/**
 * Proportional extrusion and outline geometry for [NepaliStickerRenderer].
 */
data class ArtTextExtrusionMetrics(
    val depth: Int,
    val stepX: Float,
    val stepY: Float,
    val strokeWidth: Float,
) {
    val totalOffsetX: Float get() = depth * stepX
    val totalOffsetY: Float get() = depth * stepY
}
