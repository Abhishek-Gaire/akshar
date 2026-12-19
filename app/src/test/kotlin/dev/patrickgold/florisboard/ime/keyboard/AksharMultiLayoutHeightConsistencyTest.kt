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

package dev.patrickgold.florisboard.ime.keyboard

import android.content.Context
import dev.patrickgold.florisboard.ime.core.AksharDefaultSubtypes
import dev.patrickgold.florisboard.ime.core.AksharSubtypeDisplay
import dev.patrickgold.florisboard.ime.core.DisplayLanguageNamesIn
import dev.patrickgold.florisboard.ime.core.Subtype
import dev.patrickgold.florisboard.ime.editor.FlorisEditorInfo
import dev.patrickgold.florisboard.ime.text.key.KeyCode
import dev.patrickgold.florisboard.ime.text.keyboard.TextKey
import dev.patrickgold.florisboard.ime.text.keyboard.TextKeyData
import dev.patrickgold.florisboard.ime.text.keyboard.TextKeyboard
import dev.patrickgold.florisboard.ime.window.AksharWindowConfigHelper
import dev.patrickgold.florisboard.ime.window.ImeFormFactor
import dev.patrickgold.florisboard.ime.window.ImeWindowConstraints
import dev.patrickgold.florisboard.ime.window.ImeWindowMode
import dev.patrickgold.florisboard.ime.window.ImeWindowSpec
import dev.patrickgold.florisboard.lib.io.loadJsonAsset
import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Verifies layout height invariance, vertical margin scaling, and zero key overlap across ALL 6
 * built-in Akshar keyboard layouts:
 * - `nepali_bakaman` (5 rows / 6 with number row)
 * - `nepali_bakaman_preeti` (5 rows / 6 with number row)
 * - `nepali_romanized` (4 rows / 5 with number row)
 * - `nepali_unicode_phonetic` (4 rows / 5 with number row)
 * - `nepali_alphabet` (5 rows / 6 with number row)
 * - `qwerty` (4 rows / 5 with number row)
 */
class AksharMultiLayoutHeightConsistencyTest {

    private data class LayoutFixture(
        val id: String,
        val subtype: Subtype,
        val modifierId: String,
        val numericRowId: String,
        val expectedBaseRows: Int,
    )

    private val allSixLayouts: List<LayoutFixture> = listOf(
        LayoutFixture(
            id = "nepali_bakaman",
            subtype = AksharDefaultSubtypes.TRADITIONAL_BAKAMAN,
            modifierId = "nepali_bakaman",
            numericRowId = "devanagari",
            expectedBaseRows = 5,
        ),
        LayoutFixture(
            id = "nepali_bakaman_preeti",
            subtype = AksharDefaultSubtypes.PREETI_HALF_SHIFT,
            modifierId = "nepali_bakaman",
            numericRowId = "devanagari",
            expectedBaseRows = 5,
        ),
        LayoutFixture(
            id = "nepali_romanized",
            subtype = AksharDefaultSubtypes.ROMANIZED_NEPALI,
            modifierId = "default",
            numericRowId = "western_arabic",
            expectedBaseRows = 4,
        ),
        LayoutFixture(
            id = "nepali_unicode_phonetic",
            subtype = AksharDefaultSubtypes.UNICODE_PHONETIC,
            modifierId = "nepali_bakaman",
            numericRowId = "devanagari",
            expectedBaseRows = 4,
        ),
        LayoutFixture(
            id = "nepali_alphabet",
            subtype = AksharDefaultSubtypes.DIRECT_NEPALI_ALPHABET,
            modifierId = "nepali_alphabet",
            numericRowId = "devanagari",
            expectedBaseRows = 5,
        ),
        LayoutFixture(
            id = "qwerty",
            subtype = AksharDefaultSubtypes.ENGLISH_QWERTY,
            modifierId = "default",
            numericRowId = "western_arabic",
            expectedBaseRows = 4,
        ),
    )

    private fun resolveAssetFile(relativePath: String): File {
        val candidates = listOf(
            File("src/main/assets/$relativePath"),
            File("app/src/main/assets/$relativePath"),
        )
        return candidates.firstOrNull { it.isFile }
            ?: error("Could not locate asset file $relativePath from ${File(".").absolutePath}")
    }

    private fun loadArrangement(subdir: String, id: String): LayoutArrangement {
        val json = resolveAssetFile(
            "ime/keyboard/org.florisboard.layouts/layouts/$subdir/$id.json"
        ).readText(Charsets.UTF_8)
        return loadJsonAsset<LayoutArrangement>(json).getOrThrow()
    }

    private fun buildMergedKeyboard(
        fixture: LayoutFixture,
        numberRowEnabled: Boolean,
        showEmojiUtilityKey: Boolean = false,
    ): TextKeyboard {
        val mainArrangement = loadArrangement("characters", fixture.id)
        val modArrangement = loadArrangement("charactersMod", fixture.modifierId)
        val extArrangement = if (numberRowEnabled) loadArrangement("numericRow", fixture.numericRowId) else null

        val rows = arrayListOf<Array<TextKey>>()
        if (extArrangement != null) {
            for (row in extArrangement) {
                rows.add(Array(row.size) { TextKey(row[it]) })
            }
        }
        for (mainRowIndex in mainArrangement.indices) {
            val mainRow = mainArrangement[mainRowIndex]
            if (mainRowIndex + 1 < mainArrangement.size) {
                rows.add(Array(mainRow.size) { TextKey(mainRow[it]) })
            } else {
                val mergedRow = arrayListOf<TextKey>()
                val firstModRow = modArrangement.firstOrNull().orEmpty()
                for (modKey in firstModRow) {
                    if (modKey is TextKeyData && modKey.code == 0) {
                        mergedRow.addAll(mainRow.map { TextKey(it) })
                    } else {
                        mergedRow.add(TextKey(modKey))
                    }
                }
                rows.add(Array(mergedRow.size) { mergedRow[it] })
            }
        }
        for (modRowIndex in 1 until modArrangement.size) {
            val modRow = modArrangement[modRowIndex]
            rows.add(Array(modRow.size) { TextKey(modRow[it]) })
        }

        val keyboard = TextKeyboard(
            arrangement = Array(rows.size) { rows[it] },
            mode = KeyboardMode.CHARACTERS,
            extendedPopupMapping = null,
            extendedPopupMappingDefault = null,
        )
        val evaluator = TestLayoutEvaluator(
            keyboard = keyboard,
            subtype = fixture.subtype,
            showEmojiUtilityKey = showEmojiUtilityKey,
        )
        for (key in keyboard.keys()) {
            key.compute(evaluator)
        }
        return keyboard
    }

    private class TestLayoutEvaluator(
        override val keyboard: Keyboard,
        override val subtype: Subtype,
        private val showEmojiUtilityKey: Boolean = false,
    ) : ComputingEvaluator {
        override val version: Int = 1
        override val editorInfo: FlorisEditorInfo
            get() = error("editorInfo must not be accessed during pure-JVM layout geometry tests")
        override val state: KeyboardState = KeyboardState.new()

        override fun context(): Context? = null
        override fun displayLanguageNamesIn(): DisplayLanguageNamesIn = DisplayLanguageNamesIn.NATIVE_LOCALE
        override fun evaluateEnabled(data: KeyData): Boolean = true
        override fun evaluateVisible(data: KeyData): Boolean {
            return if (data.code == KeyCode.IME_UI_MODE_MEDIA) showEmojiUtilityKey else true
        }
        override fun isSlot(data: KeyData): Boolean = false
        override fun slotData(data: KeyData): KeyData? = null
    }

    @Test
    fun `all six real layouts fit inside identical container height with zero overlap across form factors`() {
        val formFactors = listOf(
            ImeFormFactor.Type.PHONE_PORTRAIT,
            ImeFormFactor.Type.PHONE_LANDSCAPE,
            ImeFormFactor.Type.TABLET_PORTRAIT,
            ImeFormFactor.Type.TABLET_LANDSCAPE,
        )
        val density = 3.0f

        for (formFactor in formFactors) {
            val rootInsets = AksharWindowConfigHelper.baselineRootInsets(formFactor)
            val constraints = ImeWindowConstraints.of(rootInsets, ImeWindowMode.Fixed.NORMAL)
            val spec = ImeWindowSpec.Fixed(
                fixedMode = ImeWindowMode.Fixed.NORMAL,
                props = constraints.defaultProps,
                constraints = constraints,
                userPreferredOptions = ImeWindowSpec.Fallback.userPreferredOptions,
            )
            val rowBaseHeightPx = spec.calcRowHeight(spec.props.keyboardHeight).value * density
            val keyboardWidthPx = spec.props.keyboardWidth(constraints).value * density
            val baseKeyMarginHPx = spec.keyMarginH.value * density
            val baseKeyMarginVPx = spec.keyMarginV.value * density

            for (numberRowEnabled in listOf(false, true)) {
                val sizingRows = FlorisImeSizing.effectiveSizingRowCount(numberRowEnabled)
                val sharedContainerHeightPx = rowBaseHeightPx * sizingRows

                val bottomEdgesByLayout = mutableMapOf<String, Float>()
                val marginsVByLayout = mutableMapOf<String, Float>()

                for (fixture in allSixLayouts) {
                    val keyboard = buildMergedKeyboard(fixture, numberRowEnabled)
                    val expectedRows = fixture.expectedBaseRows + if (numberRowEnabled) 1 else 0
                    assertEquals(
                        expectedRows,
                        keyboard.rowCount,
                        "Unexpected row count for ${fixture.id} (numberRow=$numberRowEnabled)",
                    )

                    val desiredRowHeightPx = FlorisImeSizing.computeDesiredRowHeightPx(
                        keyboardHeightPx = sharedContainerHeightPx,
                        rowBaseHeightPx = rowBaseHeightPx,
                        keyboardRowCount = keyboard.rowCount,
                    )
                    val effectiveKeyMarginV = FlorisImeSizing.computeEffectiveKeyMarginV(
                        baseKeyMarginV = baseKeyMarginVPx,
                        keyboardHeightPx = sharedContainerHeightPx,
                        rowBaseHeightPx = rowBaseHeightPx,
                        keyboardRowCount = keyboard.rowCount,
                    )
                    marginsVByLayout[fixture.id] = effectiveKeyMarginV

                    val desiredKey = TextKey(data = TextKeyData.UNSPECIFIED).also { key ->
                        key.touchBounds.apply {
                            width = keyboardWidthPx / 10f
                            height = desiredRowHeightPx
                        }
                        key.visibleBounds
                            .applyFrom(key.touchBounds)
                            .deflateBy(baseKeyMarginHPx, effectiveKeyMarginV)
                    }
                    keyboard.layout(
                        keyboardWidth = keyboardWidthPx,
                        keyboardHeight = sharedContainerHeightPx,
                        desiredKey = desiredKey,
                        extendTouchBoundariesDownwards = false,
                    )

                    var prevRowBottom = -1f
                    for ((rowIndex, row) in keyboard.arrangement.withIndex()) {
                        assertTrue(row.isNotEmpty(), "Row $rowIndex of ${fixture.id} must not be empty")
                        val rowTop = row.first().touchBounds.top
                        val rowBottom = row.first().touchBounds.bottom
                        if (prevRowBottom >= 0f) {
                            assertTrue(
                                rowTop >= prevRowBottom - 0.5f,
                                "Vertical row overlap in ${fixture.id} ($formFactor, numberRow=$numberRowEnabled) at row $rowIndex: top=$rowTop < prevBottom=$prevRowBottom",
                            )
                        }
                        prevRowBottom = rowBottom

                        for (key in row) {
                            if (!key.isVisible) continue
                            assertTrue(
                                key.visibleBounds.width > 0f && key.visibleBounds.height > 0f,
                                "Key ${key.computedData.label} in ${fixture.id} has non-positive visible bounds",
                            )
                            assertTrue(
                                key.touchBounds.top >= -0.5f && key.touchBounds.bottom <= sharedContainerHeightPx + 0.5f,
                                "Key in ${fixture.id} escaped container height $sharedContainerHeightPx: ${key.touchBounds}",
                            )
                        }
                    }

                    bottomEdgesByLayout[fixture.id] = keyboard.arrangement.last().first().touchBounds.bottom
                }

                // Every single layout (including Unicode Phonetic, Romanized, Bakaman, Preeti, Alphabet, English)
                // must land flush on the exact same container bottom edge -> ZERO height jump on layout switch.
                for ((layoutId, bottomEdge) in bottomEdgesByLayout) {
                    assertTrue(
                        abs(bottomEdge - sharedContainerHeightPx) <= 1.0f,
                        "Layout $layoutId ($formFactor, numberRow=$numberRowEnabled) bottom=$bottomEdge != sharedContainerHeight=$sharedContainerHeightPx",
                    )
                }

                // All three 4-row layouts (Unicode Phonetic, Romanized, English QWERTY) must receive identical
                // vertical margins whether or not the optional number row is enabled.
                assertTrue(
                    abs(marginsVByLayout["qwerty"]!! - marginsVByLayout["nepali_unicode_phonetic"]!!) <= 0.001f,
                    "Unicode Phonetic must match English QWERTY vertical key margin ($formFactor, numberRow=$numberRowEnabled)",
                )
                assertTrue(
                    abs(marginsVByLayout["qwerty"]!! - marginsVByLayout["nepali_romanized"]!!) <= 0.001f,
                    "Romanized Nepali must match English QWERTY vertical key margin ($formFactor, numberRow=$numberRowEnabled)",
                )
                assertTrue(
                    abs(baseKeyMarginVPx - marginsVByLayout["nepali_unicode_phonetic"]!!) <= 0.001f,
                    "4-row layouts must not artificially shrink vertical key margins when numberRow=$numberRowEnabled",
                )
            }
        }
    }

    @Test
    fun `Unicode Phonetic badge and spacebar label stay concise alongside all five other layouts`() {
        for (fixture in allSixLayouts) {
            val badge = AksharSubtypeDisplay.flagBadge(fixture.subtype)
            assertTrue(badge.isNotBlank(), "Flag badge must not be blank for ${fixture.id}")
            val nativeLabel = AksharSubtypeDisplay.spaceBarLabel(
                fixture.subtype,
                DisplayLanguageNamesIn.NATIVE_LOCALE,
                "English (US)",
            )
            val systemLabel = AksharSubtypeDisplay.spaceBarLabel(
                fixture.subtype,
                DisplayLanguageNamesIn.SYSTEM_LOCALE,
                "English (US)",
            )
            assertTrue(nativeLabel.length <= 24, "Native spacebar label too long for ${fixture.id}: '$nativeLabel'")
            assertTrue(systemLabel.length <= 26, "System spacebar label too long for ${fixture.id}: '$systemLabel'")
        }
    }

    @Test
    fun `bottom row omits language_switch key so Spacebar stays wide across all six layouts`() {
        val keyboardWidthPx = 1080f
        val keyboardHeightPx = 780f
        val rowBaseHeightPx = 195f

        for (fixture in allSixLayouts) {
            val keyboard = buildMergedKeyboard(fixture, numberRowEnabled = false, showEmojiUtilityKey = false)
            val bottomRow = keyboard.arrangement.last()
            assertTrue(
                bottomRow.none { it.computedData.code == KeyCode.LANGUAGE_SWITCH },
                "Bottom row of ${fixture.id} should no longer contain language_switch (-227) now that it lives in Smartbar",
            )

            val desiredRowHeightPx = FlorisImeSizing.computeDesiredRowHeightPx(
                keyboardHeightPx = keyboardHeightPx,
                rowBaseHeightPx = rowBaseHeightPx,
                keyboardRowCount = keyboard.rowCount,
            )
            val desiredKey = TextKey(data = TextKeyData.UNSPECIFIED).also { key ->
                key.touchBounds.apply {
                    width = keyboardWidthPx / 10f
                    height = desiredRowHeightPx
                }
                key.visibleBounds.applyFrom(key.touchBounds).deflateBy(6f, 12f)
            }
            keyboard.layout(
                keyboardWidth = keyboardWidthPx,
                keyboardHeight = keyboardHeightPx,
                desiredKey = desiredKey,
                extendTouchBoundariesDownwards = false,
            )

            val spaceKey = bottomRow.firstOrNull { it.computedData.code == KeyCode.SPACE }
            assertTrue(spaceKey != null, "Expected a Spacebar key in ${fixture.id}")
            val spaceWidthFraction = spaceKey!!.touchBounds.width / keyboardWidthPx
            assertTrue(
                spaceWidthFraction >= 0.45f,
                "Expected wider Spacebar (>=45% width) in ${fixture.id} after moving language_switch to Smartbar, got ${spaceWidthFraction * 100}%",
            )
        }
    }
}
