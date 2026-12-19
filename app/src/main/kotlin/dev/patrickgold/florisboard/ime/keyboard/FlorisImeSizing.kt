/*
 * Copyright (C) 2021-2025 The FlorisBoard Contributors
 * Modified 2026 by The Akshar Contributors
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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.patrickgold.florisboard.app.FlorisPreferenceStore
import dev.patrickgold.florisboard.ime.nlp.NlpInlineAutofill
import dev.patrickgold.florisboard.ime.smartbar.ExtendedActionsPlacement
import dev.patrickgold.florisboard.ime.smartbar.InlineSuggestionsChipMargin
import dev.patrickgold.florisboard.ime.smartbar.SmartbarLayout
import dev.patrickgold.florisboard.ime.window.LocalWindowController
import dev.patrickgold.jetpref.datastore.model.collectAsState

private val LocalKeyboardRowBaseHeight = compositionLocalOf { 65.dp }
private val LocalSmartbarHeight = compositionLocalOf { 40.dp }

object FlorisImeSizing {
    internal const val BASELINE_ROW_COUNT: Int = 4
    internal const val NUMBER_ROW_COUNT: Int = 5

    /**
     * Returns a layout-invariant effective row count for total keyboard container height.
     *
     * Keeping total height dependent only on the user's keyboard height setting and optional
     * number row (rather than each subtype's internal character row count) prevents vertical
     * jumping when switching between 4-row layouts (English QWERTY, Romanized Nepali, Nepali
     * Unicode Phonetic) and 5-row layouts (Traditional Bakaman, Preeti, Direct Nepali Alphabet).
     */
    internal fun effectiveSizingRowCount(numberRowEnabled: Boolean): Int {
        return if (numberRowEnabled) NUMBER_ROW_COUNT else BASELINE_ROW_COUNT
    }

    /**
     * Computes the per-row touch height inside the layout-invariant keyboard container so all
     * layouts (4-row and 5-row without number row; 5-row and 6-row with number row) fill the
     * exact same total height without vertical jumping or key overlap.
     */
    internal fun computeDesiredRowHeightPx(
        keyboardHeightPx: Float,
        rowBaseHeightPx: Float,
        keyboardRowCount: Int,
    ): Float {
        val safeRowCount = keyboardRowCount.coerceAtLeast(1)
        return (keyboardHeightPx / safeRowCount).coerceAtMost(rowBaseHeightPx * 1.12f)
    }

    /**
     * Scales vertical key margins strictly by actual vertical row compression relative to
     * [rowBaseHeightPx], so 4-row layouts (including Nepali Unicode Phonetic, Romanized, and
     * English QWERTY) keep identical key margins whether or not the optional number row is on,
     * while denser 5-row/6-row layouts (Bakaman, Preeti, Direct Alphabet) stay proportionally
     * crisp inside the shared container height.
     */
    internal fun computeEffectiveKeyMarginV(
        baseKeyMarginV: Float,
        keyboardHeightPx: Float,
        rowBaseHeightPx: Float,
        keyboardRowCount: Int,
    ): Float {
        if (baseKeyMarginV <= 0f || rowBaseHeightPx <= 0f || keyboardHeightPx <= 0f) {
            return baseKeyMarginV.coerceAtLeast(0f)
        }
        val rowHeight = computeDesiredRowHeightPx(keyboardHeightPx, rowBaseHeightPx, keyboardRowCount)
        val compressionRatio = (rowHeight / rowBaseHeightPx).coerceIn(0.65f, 1.0f)
        return baseKeyMarginV * compressionRatio
    }

    val keyboardRowBaseHeight: Dp
        @Composable
        @ReadOnlyComposable
        get() = LocalKeyboardRowBaseHeight.current

    val smartbarHeight: Dp
        @Composable
        @ReadOnlyComposable
        get() = LocalSmartbarHeight.current

    @Composable
    fun keyboardUiHeight(): Dp {
        val rowCount by rowCountAsState()
        return keyboardRowBaseHeight * rowCount
    }

    @Composable
    fun rowCountAsState(): State<Int> {
        val prefs by FlorisPreferenceStore
        val numberRowState = prefs.keyboard.numberRow.collectAsState()
        return remember(numberRowState) {
            derivedStateOf { effectiveSizingRowCount(numberRowState.value) }
        }
    }

    @Composable
    fun smartbarRowCountAsState(): State<Int> {
        val prefs by FlorisPreferenceStore
        val smartbarEnabled by prefs.smartbar.enabled.collectAsState()
        val smartbarLayout by prefs.smartbar.layout.collectAsState()
        val extendedActionsExpanded by prefs.smartbar.extendedActionsExpanded.collectAsState()
        val extendedActionsPlacement by prefs.smartbar.extendedActionsPlacement.collectAsState()
        return remember {
            derivedStateOf {
                if (smartbarEnabled) {
                    if (smartbarLayout == SmartbarLayout.SUGGESTIONS_ACTIONS_EXTENDED && extendedActionsExpanded &&
                        extendedActionsPlacement != ExtendedActionsPlacement.OVERLAY_APP_UI) {
                        2
                    } else {
                        1
                    }
                } else {
                    0
                }
            }
        }
    }

    @Composable
    fun smartbarUiHeight(): Dp {
        val smartbarRowCount by smartbarRowCountAsState()
        return smartbarHeight * smartbarRowCount
    }

    @Composable
    fun imeUiHeight(): Dp {
        return keyboardUiHeight() + smartbarUiHeight()
    }
}

@Deprecated("TODO: move logic fully into ImeWindow impl")
@Composable
fun ProvideKeyboardRowBaseHeight(content: @Composable () -> Unit) {
    val windowController = LocalWindowController.current
    val density = LocalDensity.current

    val windowSpec by windowController.activeWindowSpec.collectAsState()

    val heights by remember {
        derivedStateOf {
            val rowHeight = windowSpec.calcRowHeight(windowSpec.props.keyboardHeight)
            val smartbarRowHeight = windowSpec.calcSmartbarRowHeight(windowSpec.props.keyboardHeight)
            rowHeight to smartbarRowHeight
        }
    }
    val (rowHeight, smartbarRowHeight) = heights

    SideEffect {
        val marginV = InlineSuggestionsChipMargin.calculateTopPadding() +
            InlineSuggestionsChipMargin.calculateBottomPadding()
        NlpInlineAutofill.suggestionsChipHeightPx = with(density) {
            (smartbarRowHeight - marginV).roundToPx()
        }
    }

    CompositionLocalProvider(
        LocalKeyboardRowBaseHeight provides rowHeight,
        LocalSmartbarHeight provides smartbarRowHeight,
    ) {
        content()
    }
}
