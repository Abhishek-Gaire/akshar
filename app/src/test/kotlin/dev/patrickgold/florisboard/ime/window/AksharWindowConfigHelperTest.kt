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

package dev.patrickgold.florisboard.ime.window

import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import dev.patrickgold.florisboard.ime.keyboard.FlorisImeSizing
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.ints.shouldBeGreaterThanOrEqual
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf

class AksharWindowConfigHelperTest : FunSpec({
    context("keyboard height single-source-of-truth persistence") {
        test("defaults to 100 percent when no custom config exists") {
            val empty: ImeWindowConfigByType = emptyMap()
            AksharWindowConfigHelper.readHeightPercent(empty, ImeFormFactor.Type.PHONE_PORTRAIT) shouldBe 100
            AksharWindowConfigHelper.readHeightPercent(empty, ImeFormFactor.Type.PHONE_LANDSCAPE) shouldBe 100
            AksharWindowConfigHelper.readHeightPercent(empty, ImeFormFactor.Type.TABLET_PORTRAIT) shouldBe 100
            AksharWindowConfigHelper.readHeightPercent(empty, ImeFormFactor.Type.TABLET_LANDSCAPE) shouldBe 100
        }

        test("portrait and landscape height settings are independent and round-trip cleanly") {
            var configByType: ImeWindowConfigByType = emptyMap()
            configByType = AksharWindowConfigHelper.withHeightPercent(
                configByType,
                ImeFormFactor.Type.PHONE_PORTRAIT,
                120,
            )
            configByType = AksharWindowConfigHelper.withHeightPercent(
                configByType,
                ImeFormFactor.Type.PHONE_LANDSCAPE,
                85,
            )

            AksharWindowConfigHelper.readHeightPercent(configByType, ImeFormFactor.Type.PHONE_PORTRAIT) shouldBe 120
            AksharWindowConfigHelper.readHeightPercent(configByType, ImeFormFactor.Type.PHONE_LANDSCAPE) shouldBe 85
            AksharWindowConfigHelper.readHeightPercent(configByType, ImeFormFactor.Type.TABLET_PORTRAIT) shouldBe 100
        }

        test("every tick in heightPercentRange round-trips losslessly on phone and tablet") {
            val types = listOf(
                ImeFormFactor.Type.PHONE_PORTRAIT,
                ImeFormFactor.Type.PHONE_LANDSCAPE,
                ImeFormFactor.Type.TABLET_PORTRAIT,
                ImeFormFactor.Type.TABLET_LANDSCAPE,
            )
            for (type in types) {
                val range = AksharWindowConfigHelper.heightPercentRange(type)
                range.first shouldBeLessThanOrEqual 100
                range.last shouldBeGreaterThanOrEqual 100
                var pct = range.first
                while (pct <= range.last) {
                    val updated = AksharWindowConfigHelper.withHeightPercent(emptyMap(), type, pct)
                    AksharWindowConfigHelper.readHeightPercent(updated, type) shouldBe pct
                    pct += AksharWindowConfigHelper.HEIGHT_STEP_PERCENT
                }
            }
        }

        test("interactive resize mode changes are immediately reflected by readHeightPercent") {
            val type = ImeFormFactor.Type.PHONE_PORTRAIT
            val rootInsets = AksharWindowConfigHelper.baselineRootInsets(type)
            val constraints = ImeWindowConstraints.of(rootInsets, ImeWindowMode.Fixed.NORMAL)
            val initialSpec = ImeWindowSpec.Fixed(
                fixedMode = ImeWindowMode.Fixed.NORMAL,
                props = constraints.defaultProps,
                constraints = constraints,
                userPreferredOptions = ImeWindowSpec.Fallback.userPreferredOptions,
            )
            // Dragging top edge upward (negative y) grows the keyboard.
            val resizedSpec = initialSpec.resizedBy(
                offset = DpOffset(0.dp, (-45).dp),
                handle = ImeWindowResizeHandle.TOP,
                rowCount = FlorisImeSizing.effectiveSizingRowCount(numberRowEnabled = false),
                smartbarRowCount = 1,
            ).shouldBeInstanceOf<ImeWindowSpec.Fixed>()

            val storedConfig = ImeWindowConfig.Default.copy(
                fixedProps = mapOf(ImeWindowMode.Fixed.NORMAL to resizedSpec.props),
            )
            val percent = AksharWindowConfigHelper.readHeightPercent(mapOf(type to storedConfig), type)
            percent shouldBeGreaterThanOrEqual 115
        }

        test("resetHeight restores 100 percent height while preserving layout mode and padding") {
            val portrait = ImeFormFactor.Type.PHONE_PORTRAIT
            val landscape = ImeFormFactor.Type.PHONE_LANDSCAPE
            var configByType: ImeWindowConfigByType = emptyMap()
            configByType = AksharWindowConfigHelper.withLayoutMode(
                configByType,
                portrait,
                AksharWindowLayoutMode.ONE_HANDED_RIGHT,
            )
            configByType = AksharWindowConfigHelper.withHeightPercent(configByType, portrait, 125)
            configByType = AksharWindowConfigHelper.withHeightPercent(configByType, landscape, 90)

            val reset = AksharWindowConfigHelper.resetHeight(configByType, portrait, landscape)
            AksharWindowConfigHelper.readHeightPercent(reset, portrait) shouldBe 100
            AksharWindowConfigHelper.readHeightPercent(reset, landscape) shouldBe 100
            AksharWindowConfigHelper.readLayoutMode(reset, portrait) shouldBe AksharWindowLayoutMode.ONE_HANDED_RIGHT
        }
    }

    context("layout mode, width and full reset") {
        test("switches cleanly between Standard, One-Handed Left, One-Handed Right and Floating") {
            val type = ImeFormFactor.Type.PHONE_PORTRAIT
            var configByType: ImeWindowConfigByType = emptyMap()

            for (mode in AksharWindowLayoutMode.entries) {
                configByType = AksharWindowConfigHelper.withLayoutMode(configByType, type, mode)
                AksharWindowConfigHelper.readLayoutMode(configByType, type) shouldBe mode
            }

            val reset = AksharWindowConfigHelper.resetWindowLayout(
                configByType,
                ImeFormFactor.Type.PHONE_PORTRAIT,
                ImeFormFactor.Type.PHONE_LANDSCAPE,
            )
            AksharWindowConfigHelper.hasCustomWindowConfig(
                reset,
                ImeFormFactor.Type.PHONE_PORTRAIT,
                ImeFormFactor.Type.PHONE_LANDSCAPE,
            ) shouldBe false
            AksharWindowConfigHelper.readLayoutMode(reset, type) shouldBe AksharWindowLayoutMode.STANDARD
        }

        test("width adjustment preserves one-handed left docking") {
            val type = ImeFormFactor.Type.PHONE_PORTRAIT
            var configByType = AksharWindowConfigHelper.withLayoutMode(
                emptyMap(),
                type,
                AksharWindowLayoutMode.ONE_HANDED_LEFT,
            )
            configByType = AksharWindowConfigHelper.withWidthPercent(configByType, type, 75)
            AksharWindowConfigHelper.readLayoutMode(configByType, type) shouldBe AksharWindowLayoutMode.ONE_HANDED_LEFT
            AksharWindowConfigHelper.readWidthPercent(configByType, type) shouldBe 75
        }
    }

    context("layout-invariant keyboard sizing row count") {
        test("sizing row count depends only on number row setting, never on subtype row count") {
            FlorisImeSizing.effectiveSizingRowCount(numberRowEnabled = false) shouldBe 4
            FlorisImeSizing.effectiveSizingRowCount(numberRowEnabled = true) shouldBe 5
        }
    }

    context("Akshar +25 percent taller default keyboard height") {
        test("fixed default heights are 25 percent taller than upstream baseline factors across form factors") {
            val expectedFactors = mapOf(
                ImeFormFactor.Type.PHONE_PORTRAIT to 0.325f,
                ImeFormFactor.Type.PHONE_LANDSCAPE to 0.5875f,
                ImeFormFactor.Type.TABLET_PORTRAIT to 0.275f,
                ImeFormFactor.Type.TABLET_LANDSCAPE to 0.4375f,
            )
            for ((type, expectedFactor) in expectedFactors) {
                val rootInsets = AksharWindowConfigHelper.baselineRootInsets(type)
                val constraints = ImeWindowConstraints.of(rootInsets, ImeWindowMode.Fixed.NORMAL)
                val expectedHeight = ImeWindowConstraints.BaselineScreens.getValue(type).height * expectedFactor
                constraints.defKeyboardHeight shouldBe expectedHeight
            }
        }

        test("onboarding height presets fit cleanly inside phone portrait slider range") {
            val range = AksharWindowConfigHelper.heightPercentRange(ImeFormFactor.Type.PHONE_PORTRAIT)
            range.first shouldBeLessThanOrEqual 85
            range.last shouldBeGreaterThanOrEqual 130
        }
    }
})
