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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NepaliStickerPacksTest {

    @Test
    fun curatedPackHasUniqueIdsAndApacheProvenance() {
        val stickers = NepaliStickerPacks.curatedStickers
        assertTrue(stickers.isNotEmpty())
        assertEquals(stickers.size, stickers.map { it.id }.toSet().size)
        for (sticker in stickers) {
            assertEquals("Apache-2.0", sticker.license)
            assertEquals(NepaliStickerPacks.PACK_ID, sticker.packId)
            assertTrue(sticker.text.isNotBlank(), "Sticker text should not be blank: ${sticker.id}")
            assertTrue(
                sticker.text.any { it in '\u0900'..'\u097F' },
                "Curated sticker should contain Devanagari: ${sticker.text}",
            )
        }
    }

    @Test
    fun everyCategoryHasAtLeastOneSticker() {
        for (category in NepaliStickerCategory.entries) {
            assertTrue(
                NepaliStickerPacks.stickersForCategory(category).isNotEmpty(),
                "Category $category must contain stickers",
            )
        }
    }

    @Test
    fun normalizeStickerTextTrimsCollapsesAndClamps() {
        assertEquals("", NepaliStickerPacks.normalizeStickerText("   \n\t  "))
        assertEquals("नमस्ते साथी", NepaliStickerPacks.normalizeStickerText("  नमस्ते   \n  साथी  "))
        val longInput = "क".repeat(120)
        assertEquals(
            NepaliStickerPacks.MAX_CUSTOM_TEXT_LENGTH,
            NepaliStickerPacks.normalizeStickerText(longInput).length,
        )
    }

    @Test
    fun supportsImageMimeTypeChecksCommitContentSupport() {
        assertFalse(NepaliStickerPacks.supportsImageMimeType(null))
        assertFalse(NepaliStickerPacks.supportsImageMimeType(emptyArray()))
        assertFalse(NepaliStickerPacks.supportsImageMimeType(arrayOf("text/plain")))
        assertTrue(NepaliStickerPacks.supportsImageMimeType(arrayOf("image/png")))
        assertTrue(NepaliStickerPacks.supportsImageMimeType(arrayOf("text/plain", "image/*")))
        assertTrue(NepaliStickerPacks.supportsImageMimeType(arrayOf("*/*")))
    }

    @Test
    fun safeFileNameIsDeterministicSanitizedAndEphemeralForCustomText() {
        val first = NepaliStickerPacks.safeFileName("../bad id!", NepaliStickerStyle.CRIMSON_FESTIVE, "नमस्ते")
        val second = NepaliStickerPacks.safeFileName("../bad id!", NepaliStickerStyle.CRIMSON_FESTIVE, "नमस्ते")
        val differentStyle = NepaliStickerPacks.safeFileName("../bad id!", NepaliStickerStyle.MARIGOLD_TIHAR, "नमस्ते")

        assertEquals(first, second)
        assertTrue(first != differentStyle)
        assertTrue(first.matches(Regex("^sticker_[a-z0-9_]+\\.png$")))
        assertFalse(first.contains(".."))
        assertFalse(first.contains("/"))

        // Custom user text stickers always reuse one ephemeral filename instead of retaining history on disk.
        val customA = NepaliStickerPacks.safeFileName(NepaliStickerPacks.CUSTOM_STICKER_ID, NepaliStickerStyle.CRIMSON_FESTIVE, "नमस्ते")
        val customB = NepaliStickerPacks.safeFileName(NepaliStickerPacks.CUSTOM_STICKER_ID, NepaliStickerStyle.HIMALAYAN_BLUE, "धन्यवाद")
        assertEquals(NepaliStickerPacks.CUSTOM_EPHEMERAL_FILE_NAME, customA)
        assertEquals(NepaliStickerPacks.CUSTOM_EPHEMERAL_FILE_NAME, customB)
    }

    @Test
    fun selectFilesToPruneRemovesOldestBeyondBudget() {
        assertEquals(emptyList<String>(), NepaliStickerPacks.selectFilesToPrune(listOf("a", "b"), 3))
        assertEquals(emptyList<String>(), NepaliStickerPacks.selectFilesToPrune(listOf("a", "b", "c"), 3))
        assertEquals(listOf("a", "b"), NepaliStickerPacks.selectFilesToPrune(listOf("a", "b", "c", "d"), 2))
    }

    @Test
    fun curatedStickersAreIllustratedCharactersWithinPackBudget() {
        val stickers = NepaliStickerPacks.curatedStickers
        assertTrue(stickers.size in 20..24, "Expected 20-24 illustrated stickers, got ${stickers.size}")
        val knownCharacters = setOf("dai", "didi", "momo", "chiya", "red_panda", "diyo", "himal")
        for (sticker in stickers) {
            assertNotNull(sticker.drawableRes, "Curated sticker must have character artwork: ${sticker.id}")
            assertTrue(sticker.characterTag in knownCharacters, "Unknown character tag for ${sticker.id}")
        }
        assertEquals(stickers.size, stickers.mapNotNull { it.drawableRes }.toSet().size)
        // Every recurring mascot appears at least once.
        for (tag in listOf("dai", "didi", "momo", "chiya", "red_panda")) {
            assertTrue(stickers.any { it.characterTag == tag }, "Missing mascot $tag")
        }
        assertTrue(NepaliStickerPacks.stickersForCategory(NepaliStickerCategory.FUNNY).size >= 5)
    }

    @Test
    fun stickerByIdResolvesCuratedArtworkOnly() {
        val namaste = assertNotNull(NepaliStickerPacks.stickerById("greet_namaste"))
        assertEquals("नमस्ते!", namaste.text)
        assertNotNull(namaste.drawableRes)
        assertNull(NepaliStickerPacks.stickerById(NepaliStickerPacks.CUSTOM_STICKER_ID))
        assertNull(NepaliStickerPacks.stickerById("does_not_exist"))
    }

    @Test
    fun cacheFileNamesAreVersionedSoUpgradesNeverReuseOldPlainStickers() {
        val name = NepaliStickerPacks.safeFileName("greet_namaste", NepaliStickerStyle.CRIMSON_FESTIVE, "नमस्ते!")
        assertTrue(name.startsWith(NepaliStickerPacks.CACHE_FILE_PREFIX))
        assertEquals("akshar_nepal_characters_v2", NepaliStickerPacks.PACK_ID)

        // Files written by the v1 plain-box renderer are stale; current and custom files are kept.
        assertTrue(NepaliStickerPacks.isStaleCacheFile("sticker_greet_namaste_crimson_0123456789abcdef.png"))
        assertFalse(NepaliStickerPacks.isStaleCacheFile(name))
        assertFalse(NepaliStickerPacks.isStaleCacheFile(NepaliStickerPacks.CUSTOM_EPHEMERAL_FILE_NAME))
        assertFalse(NepaliStickerPacks.isStaleCacheFile("notes.txt"))
    }

    @Test
    fun captionTextSizeShrinksForLongerCaptions() {
        val shortSize = NepaliStickerPacks.captionTextSizePx("हस्!")
        val mediumSize = NepaliStickerPacks.captionTextSizePx("चिया खाऔँ!")
        val longSize = NepaliStickerPacks.captionTextSizePx("नयाँ वर्षको शुभकामना!")
        assertTrue(shortSize > mediumSize)
        assertTrue(mediumSize > longSize)
        assertTrue(longSize >= 34f)
    }

    @Test
    fun recommendedTextSizeShrinksForLongerPhrases() {
        val shortSize = NepaliStickerPacks.recommendedTextSizePx("नमस्ते")
        val mediumSize = NepaliStickerPacks.recommendedTextSizePx("दशैँको शुभकामना")
        val longSize = NepaliStickerPacks.recommendedTextSizePx("तपाईंलाई र तपाईंको परिवारलाई हार्दिक शुभकामना")
        assertTrue(shortSize > mediumSize)
        assertTrue(mediumSize > longSize)
    }

    @Test
    fun resolveDeliveryFormatNegotiatesAnimatedGifOrStaticPngPerHostApp() {
        // Apps advertising image/gif (or wildcards) receive animated GIF when preferred
        assertEquals(
            StickerDeliveryFormat.ANIMATED_GIF,
            NepaliStickerPacks.resolveDeliveryFormat(arrayOf("image/png", "image/gif"), preferAnimated = true),
        )
        assertEquals(
            StickerDeliveryFormat.ANIMATED_GIF,
            NepaliStickerPacks.resolveDeliveryFormat(arrayOf("image/*"), preferAnimated = true),
        )
        assertEquals(
            StickerDeliveryFormat.ANIMATED_GIF,
            NepaliStickerPacks.resolveDeliveryFormat(arrayOf("*/*"), preferAnimated = true),
        )

        // Apps advertising only static image/png fall back automatically to static PNG
        assertEquals(
            StickerDeliveryFormat.STATIC_PNG,
            NepaliStickerPacks.resolveDeliveryFormat(arrayOf("image/png"), preferAnimated = true),
        )

        // Explicit static preference selects PNG when supported, or GIF if editor is GIF-only
        assertEquals(
            StickerDeliveryFormat.STATIC_PNG,
            NepaliStickerPacks.resolveDeliveryFormat(arrayOf("image/png", "image/gif"), preferAnimated = false),
        )
        assertEquals(
            StickerDeliveryFormat.ANIMATED_GIF,
            NepaliStickerPacks.resolveDeliveryFormat(arrayOf("image/gif"), preferAnimated = false),
        )

        // Plain-text editors accept neither
        assertNull(NepaliStickerPacks.resolveDeliveryFormat(arrayOf("text/plain"), preferAnimated = true))
        assertNull(NepaliStickerPacks.resolveDeliveryFormat(null, preferAnimated = true))
        assertNull(NepaliStickerPacks.resolveDeliveryFormat(emptyArray(), preferAnimated = true))
    }

    @Test
    fun deliveryPlanSendsRealStickersToWhatsApp() {
        val waTypes = arrayOf("image/webp.wasticker", "image/png", "image/gif")
        assertEquals(
            listOf(
                StickerDeliveryFormat.WHATSAPP_ANIMATED,
                StickerDeliveryFormat.WHATSAPP_STATIC,
                StickerDeliveryFormat.ANIMATED_GIF,
                StickerDeliveryFormat.STATIC_PNG,
            ),
            NepaliStickerPacks.deliveryPlan(waTypes, preferAnimated = true, packageName = "com.whatsapp"),
        )
        assertEquals(
            listOf(StickerDeliveryFormat.WHATSAPP_STATIC, StickerDeliveryFormat.STATIC_PNG),
            NepaliStickerPacks.deliveryPlan(waTypes, preferAnimated = false, packageName = "com.whatsapp"),
        )

        // An editor that declares the sticker type itself gets stickers, whatever its package.
        assertEquals(
            StickerDeliveryFormat.WHATSAPP_ANIMATED,
            NepaliStickerPacks.resolveDeliveryFormat(arrayOf(" IMAGE/WEBP.WASTICKER "), preferAnimated = true),
        )

        // WhatsApp and WhatsApp Business chat boxes that only declare a wildcard still get stickers.
        for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
            assertEquals(
                StickerDeliveryFormat.WHATSAPP_ANIMATED,
                NepaliStickerPacks.resolveDeliveryFormat(arrayOf("image/*"), preferAnimated = true, packageName = pkg),
            )
            assertEquals(
                StickerDeliveryFormat.WHATSAPP_STATIC,
                NepaliStickerPacks.resolveDeliveryFormat(arrayOf("*/*"), preferAnimated = false, packageName = pkg),
            )
            assertTrue(NepaliStickerPacks.supportsWhatsAppStickers(arrayOf("image/*"), pkg))
        }

        // Other apps, look-alike packages and WhatsApp fields that take no stickers never do.
        assertEquals(
            listOf(StickerDeliveryFormat.ANIMATED_GIF, StickerDeliveryFormat.STATIC_PNG),
            NepaliStickerPacks.deliveryPlan(
                arrayOf("image/*"),
                preferAnimated = true,
                packageName = "org.telegram.messenger",
            ),
        )
        assertFalse(NepaliStickerPacks.supportsWhatsAppStickers(arrayOf("image/*"), "com.whatsappfake"))
        assertFalse(NepaliStickerPacks.supportsWhatsAppStickers(arrayOf("image/*"), null))
        assertFalse(NepaliStickerPacks.supportsWhatsAppStickers(arrayOf("image/png", "image/gif"), "com.whatsapp"))
        assertFalse(NepaliStickerPacks.supportsWhatsAppStickers(null, "com.whatsapp"))
        assertTrue(NepaliStickerPacks.deliveryPlan(arrayOf("text/plain"), true, "com.whatsapp").isEmpty())
        assertTrue(NepaliStickerPacks.deliveryPlan(null, true, "com.whatsapp").isEmpty())

        for (format in StickerDeliveryFormat.entries) {
            assertEquals(format.mimeType == NepaliStickerPacks.WHATSAPP_STICKER_MIME_TYPE, format.isWhatsAppSticker)
        }
        assertTrue(StickerDeliveryFormat.WHATSAPP_ANIMATED.isAnimated)
        assertFalse(StickerDeliveryFormat.WHATSAPP_STATIC.isAnimated)
        assertEquals("webp", StickerDeliveryFormat.WHATSAPP_STATIC.extension)
    }

    @Test
    fun whatsAppCacheFilenamesAreSafeDeterministicAndNotStale() {
        val style = NepaliStickerStyle.CHARCOAL_MODERN
        val anim = NepaliStickerPacks.safeWhatsAppFileName("fun_babal", style, "बबाल!", animated = true)
        val still = NepaliStickerPacks.safeWhatsAppFileName("fun_babal", style, "बबाल!", animated = false)
        assertEquals(anim, NepaliStickerPacks.safeWhatsAppFileName("fun_babal", style, "बबाल!", animated = true))
        assertTrue(anim != still)
        for (name in listOf(anim, still)) {
            assertTrue(name.startsWith(NepaliStickerPacks.WHATSAPP_CACHE_FILE_PREFIX), name)
            assertTrue(name.endsWith(".webp"), name)
            assertTrue(name.all { it.isLetterOrDigit() || it == '_' || it == '.' }, name)
            assertFalse(NepaliStickerPacks.isStaleCacheFile(name), name)
        }
        assertTrue(anim != NepaliStickerPacks.safeAnimatedFileName("fun_babal", style, "बबाल!"))

        val customId = NepaliStickerPacks.CUSTOM_STICKER_ID
        assertEquals(
            NepaliStickerPacks.CUSTOM_EPHEMERAL_WHATSAPP_ANIMATED_FILE_NAME,
            NepaliStickerPacks.safeWhatsAppFileName(customId, style, "नमस्ते", animated = true),
        )
        assertEquals(
            NepaliStickerPacks.CUSTOM_EPHEMERAL_WHATSAPP_FILE_NAME,
            NepaliStickerPacks.safeWhatsAppFileName(customId, style, "अर्को कुरा", animated = false),
        )
        for (name in listOf(
            NepaliStickerPacks.CUSTOM_EPHEMERAL_WHATSAPP_FILE_NAME,
            NepaliStickerPacks.CUSTOM_EPHEMERAL_WHATSAPP_ANIMATED_FILE_NAME,
        )) {
            assertFalse(NepaliStickerPacks.isStaleCacheFile(name), name)
        }

        val art = NepaliArtTextStickers.all.first()
        val artAnim = NepaliStickerPacks.safeArtTextWhatsAppFileName(art, animated = true)
        val artStill = NepaliStickerPacks.safeArtTextWhatsAppFileName(art, animated = false)
        assertTrue(artAnim != artStill)
        assertEquals(artAnim, NepaliStickerPacks.safeArtTextWhatsAppFileName(art, animated = true))
        for (name in listOf(artAnim, artStill)) {
            assertTrue(name.startsWith(NepaliStickerPacks.WHATSAPP_CACHE_FILE_PREFIX) && name.endsWith(".webp"), name)
            assertFalse(NepaliStickerPacks.isStaleCacheFile(name), name)
        }
        val allArtNames = NepaliArtTextStickers.all.map { NepaliStickerPacks.safeArtTextWhatsAppFileName(it, true) }
        assertEquals(allArtNames.size, allArtNames.toSet().size)

        assertTrue(NepaliStickerPacks.isStaleCacheFile("sticker_v1_wa_anim_old.webp"))
        assertTrue(NepaliStickerPacks.isStaleCacheFile("leftover.webp"))
    }

    @Test
    fun animatedAndArtTextCacheFilenamesAreSafeDeterministicAndNotStale() {
        val animName = NepaliStickerPacks.safeAnimatedFileName("fun_babal", NepaliStickerStyle.CHARCOAL_MODERN, "बबाल!")
        assertTrue(animName.startsWith(NepaliStickerPacks.ANIMATED_CACHE_FILE_PREFIX))
        assertTrue(animName.endsWith(".gif"))
        assertFalse(NepaliStickerPacks.isStaleCacheFile(animName))

        val customAnim = NepaliStickerPacks.safeAnimatedFileName(NepaliStickerPacks.CUSTOM_STICKER_ID, NepaliStickerStyle.CRIMSON_FESTIVE, "नमस्ते")
        assertEquals(NepaliStickerPacks.CUSTOM_EPHEMERAL_ANIMATED_FILE_NAME, customAnim)
        assertFalse(NepaliStickerPacks.isStaleCacheFile(customAnim))

        val art = NepaliArtTextStickers.all.first()
        val artGif = NepaliStickerPacks.safeArtTextFileName(art, animated = true)
        val artPng = NepaliStickerPacks.safeArtTextFileName(art, animated = false)
        assertTrue(artGif.startsWith(NepaliStickerPacks.ART_TEXT_CACHE_FILE_PREFIX) && artGif.endsWith(".gif"))
        assertTrue(artPng.startsWith(NepaliStickerPacks.ART_TEXT_CACHE_FILE_PREFIX) && artPng.endsWith(".png"))
        assertFalse(NepaliStickerPacks.isStaleCacheFile(artGif))
        assertFalse(NepaliStickerPacks.isStaleCacheFile(artPng))
        assertTrue(NepaliStickerPacks.isStaleCacheFile("sticker_old_legacy.gif"))
    }

    @Test
    fun momoCouplePackHasAllTwelveDualKeyframeAnimatedStickersWithExactSpelling() {
        val couple = NepaliStickerPacks.momoCoupleStickers
        assertEquals(12, couple.size)
        assertEquals(12, couple.map { it.id }.toSet().size)
        assertEquals(12, couple.mapNotNull { it.drawableRes }.toSet().size)
        assertEquals(12, couple.mapNotNull { it.altDrawableRes }.toSet().size)

        val expectedTexts = listOf(
            "माया गर्छु",
            "म्वाऽऽ",
            "रिसाएँ है!",
            "फकाऊ न!",
            "याद आयो",
            "मेरो मान्छे",
            "नजिस्क न!",
            "लभ पर्\u200dयो",
            "सँगै खाऔँ",
            "शुभ रात्रि माया",
            "कति माया लागेको!",
            "मेरो जिग्री",
        )
        assertEquals(expectedTexts, couple.map { it.text })

        for (item in couple) {
            assertEquals(NepaliStickerPacks.MOMO_COUPLE_PACK_ID, item.packId)
            assertEquals("Apache-2.0", item.license)
            assertEquals("momo_couple", item.characterTag)
            assertNotNull(item.drawableRes, "Missing base drawable for ${item.id}")
            assertNotNull(item.altDrawableRes, "Missing alt keyframe drawable for ${item.id}")
            assertTrue(item.animationPreset.isMomoCouplePreset, "Expected Momo Couple preset for ${item.id}")
            assertTrue(NepaliStickerPacks.isMomoCoupleSticker(item.id))
            assertEquals(item, NepaliStickerPacks.stickerById(item.id))
        }

        // Loop duration must stay within the 2-3 second smooth animated sticker range.
        val loopMs = NepaliStickerPacks.MOMO_COUPLE_FRAME_COUNT * NepaliStickerPacks.MOMO_COUPLE_FRAME_DELAY_CS * 10
        assertTrue(loopMs in 2000..3000, "Expected 2-3s loop, got ${loopMs}ms")
        assertFalse(NepaliStickerPacks.isMomoCoupleSticker("greet_namaste"))
    }
}
