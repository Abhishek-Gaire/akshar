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

package dev.patrickgold.florisboard.app.settings.keyboard

import android.content.res.Configuration
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.patrickgold.florisboard.FlorisImeService
import dev.patrickgold.florisboard.R
import dev.patrickgold.florisboard.app.FlorisPreferenceModel
import dev.patrickgold.florisboard.ime.window.AksharWindowConfigHelper
import dev.patrickgold.florisboard.ime.window.AksharWindowLayoutMode
import dev.patrickgold.florisboard.ime.window.ImeFormFactor
import dev.patrickgold.florisboard.ime.window.ImeWindowConfig
import dev.patrickgold.florisboard.ime.window.ImeWindowConfigByType
import dev.patrickgold.florisboard.lib.compose.LocalPreviewFieldController
import dev.patrickgold.jetpref.datastore.model.collectAsState
import dev.patrickgold.jetpref.datastore.ui.Preference
import dev.patrickgold.jetpref.datastore.ui.PreferenceUiScope
import dev.patrickgold.jetpref.material.ui.JetPrefAlertDialog
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.florisboard.lib.android.showShortToast
import org.florisboard.lib.compose.stringRes
import kotlin.math.roundToInt

/**
 * Keyboard Height, Width, Layout Mode (Standard / One-Handed / Floating), Interactive Resize,
 * and Reset controls under Settings -> Keyboard -> Layout & Sizing.
 *
 * Uses `prefs.keyboard.windowConfig` ([ImeWindowConfigByType]) as the single source of truth so
 * Settings and the keyboard's live interactive Resize / One-Handed / Floating controls stay
 * strictly two-way synchronized with zero conflicting preferences.
 */
@Composable
fun PreferenceUiScope<FlorisPreferenceModel>.AksharWindowSizingPreferences() {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val previewFieldController = LocalPreviewFieldController.current
    val scope = rememberCoroutineScope()

    val windowConfigByType by prefs.keyboard.windowConfig.collectAsState()
    val numberRowEnabled by prefs.keyboard.numberRow.collectAsState()

    val (portraitType, landscapeType) = remember(configuration.smallestScreenWidthDp) {
        AksharWindowConfigHelper.formFactorPairForDevice(configuration.smallestScreenWidthDp)
    }
    val isCurrentlyLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val activeType = if (isCurrentlyLandscape) landscapeType else portraitType

    val portraitHeightPct = AksharWindowConfigHelper.readHeightPercent(windowConfigByType, portraitType)
    val landscapeHeightPct = AksharWindowConfigHelper.readHeightPercent(windowConfigByType, landscapeType)
    val portraitWidthPct = AksharWindowConfigHelper.readWidthPercent(windowConfigByType, portraitType)
    val landscapeWidthPct = AksharWindowConfigHelper.readWidthPercent(windowConfigByType, landscapeType)
    val activeLayoutMode = AksharWindowConfigHelper.readLayoutMode(windowConfigByType, activeType)
    val hasCustomLayout = AksharWindowConfigHelper.hasCustomWindowConfig(
        windowConfigByType,
        portraitType,
        landscapeType,
    )

    var showHeightDialog by remember { mutableStateOf(false) }
    var showWidthDialog by remember { mutableStateOf(false) }
    var showModeDialog by remember { mutableStateOf(false) }
    var showResetConfirmDialog by remember { mutableStateOf(false) }

    // 1. Keyboard height (Portrait & Landscape sliders + live visual preview + Reset to default)
    Preference(
        title = stringRes(R.string.akshar__keyboard__height__label),
        summary = stringRes(
            R.string.akshar__keyboard__height__summary,
            "portrait" to portraitHeightPct,
            "landscape" to landscapeHeightPct,
        ),
        onClick = { showHeightDialog = true },
    )

    // 2. Keyboard layout mode (Standard / One-Handed Left / One-Handed Right / Floating)
    Preference(
        title = stringRes(R.string.akshar__keyboard__layout_mode__label),
        summary = layoutModeLabel(activeLayoutMode),
        onClick = { showModeDialog = true },
    )

    // 3. Keyboard width (Portrait & Landscape width percentage + Reset to default)
    Preference(
        title = stringRes(R.string.akshar__keyboard__width__label),
        summary = stringRes(
            R.string.akshar__keyboard__width__summary,
            "portrait" to portraitWidthPct,
            "landscape" to landscapeWidthPct,
        ),
        onClick = { showWidthDialog = true },
    )

    // 4. Live interactive drag-to-resize on the preview keyboard
    Preference(
        title = stringRes(R.string.akshar__keyboard__interactive_resize__label),
        summary = stringRes(R.string.akshar__keyboard__interactive_resize__summary),
        onClick = {
            runCatching { previewFieldController?.focusRequester?.requestFocus() }
            scope.launch {
                delay(180L)
                FlorisImeService.windowControllerOrNull()?.editor?.enable()
            }
        },
    )

    // 5. Reset keyboard size & position
    Preference(
        title = stringRes(R.string.akshar__keyboard__reset_layout__label),
        summary = if (hasCustomLayout) {
            stringRes(R.string.akshar__keyboard__reset_layout__summary_custom)
        } else {
            stringRes(R.string.akshar__keyboard__reset_layout__summary_default)
        },
        enabledIf = { hasCustomLayout },
        onClick = { showResetConfirmDialog = true },
    )

    if (showHeightDialog) {
        KeyboardHeightDialog(
            initialConfig = windowConfigByType,
            portraitType = portraitType,
            landscapeType = landscapeType,
            initialPreviewLandscape = isCurrentlyLandscape,
            numberRowEnabled = numberRowEnabled,
            onApplyLive = { updated ->
                scope.launch { prefs.keyboard.windowConfig.set(updated) }
            },
            onDismiss = {
                showHeightDialog = false
            },
        )
    }

    if (showWidthDialog) {
        KeyboardWidthDialog(
            initialConfig = windowConfigByType,
            portraitType = portraitType,
            landscapeType = landscapeType,
            onApplyLive = { updated ->
                scope.launch { prefs.keyboard.windowConfig.set(updated) }
            },
            onDismiss = {
                showWidthDialog = false
            },
        )
    }

    if (showModeDialog) {
        KeyboardLayoutModeDialog(
            activeMode = activeLayoutMode,
            onSelectMode = { mode ->
                scope.launch {
                    val latest = prefs.keyboard.windowConfig.get()
                    val updated = AksharWindowConfigHelper.withLayoutMode(latest, activeType, mode)
                    prefs.keyboard.windowConfig.set(updated)
                }
                showModeDialog = false
            },
            onResetDefault = {
                scope.launch {
                    val latest = prefs.keyboard.windowConfig.get()
                    val updated = AksharWindowConfigHelper.withLayoutMode(
                        latest,
                        activeType,
                        AksharWindowLayoutMode.STANDARD,
                    )
                    prefs.keyboard.windowConfig.set(updated)
                }
                showModeDialog = false
            },
            onDismiss = { showModeDialog = false },
        )
    }

    if (showResetConfirmDialog) {
        JetPrefAlertDialog(
            title = stringRes(R.string.akshar__keyboard__reset_layout__label),
            confirmLabel = stringRes(R.string.action__yes),
            dismissLabel = stringRes(R.string.action__no),
            onConfirm = {
                scope.launch {
                    val latest = prefs.keyboard.windowConfig.get()
                    val reset = AksharWindowConfigHelper.resetWindowLayout(latest, portraitType, landscapeType)
                    prefs.keyboard.windowConfig.set(reset)
                    context.showShortToast(R.string.akshar__keyboard__reset_layout__toast)
                }
                showResetConfirmDialog = false
            },
            onDismiss = { showResetConfirmDialog = false },
        ) {
            Text(text = stringRes(R.string.akshar__keyboard__reset_layout__confirm_message))
        }
    }
}

@Composable
private fun KeyboardHeightDialog(
    initialConfig: ImeWindowConfigByType,
    portraitType: ImeFormFactor.Type,
    landscapeType: ImeFormFactor.Type,
    initialPreviewLandscape: Boolean,
    numberRowEnabled: Boolean,
    onApplyLive: (ImeWindowConfigByType) -> Unit,
    onDismiss: () -> Unit,
) {
    val portraitConfig = initialConfig[portraitType] ?: ImeWindowConfig.Default
    val landscapeConfig = initialConfig[landscapeType] ?: ImeWindowConfig.Default
    val portraitRange = remember(portraitType, portraitConfig) {
        AksharWindowConfigHelper.heightPercentRange(portraitType, portraitConfig)
    }
    val landscapeRange = remember(landscapeType, landscapeConfig) {
        AksharWindowConfigHelper.heightPercentRange(landscapeType, landscapeConfig)
    }

    var workingConfig by remember { mutableStateOf(initialConfig) }
    var portraitPct by remember {
        mutableIntStateOf(AksharWindowConfigHelper.readHeightPercent(initialConfig, portraitType))
    }
    var landscapePct by remember {
        mutableIntStateOf(AksharWindowConfigHelper.readHeightPercent(initialConfig, landscapeType))
    }
    var previewLandscape by remember { mutableStateOf(initialPreviewLandscape) }

    val previewPct = if (previewLandscape) landscapePct else portraitPct
    val previewType = if (previewLandscape) landscapeType else portraitType
    val previewLayoutMode = AksharWindowConfigHelper.readLayoutMode(workingConfig, previewType)
    val previewWidthPct = AksharWindowConfigHelper.readWidthPercent(workingConfig, previewType)

    JetPrefAlertDialog(
        title = stringRes(R.string.akshar__keyboard__height__dialog_title),
        confirmLabel = stringRes(R.string.action__ok),
        dismissLabel = stringRes(R.string.action__cancel),
        neutralLabel = stringRes(R.string.action__default),
        onConfirm = {
            onApplyLive(workingConfig)
            onDismiss()
        },
        onDismiss = {
            // Revert any live preview writes made while dragging sliders.
            onApplyLive(initialConfig)
            onDismiss()
        },
        onNeutral = {
            val reset = AksharWindowConfigHelper.resetHeight(workingConfig, portraitType, landscapeType)
            workingConfig = reset
            portraitPct = AksharWindowConfigHelper.DEFAULT_HEIGHT_PERCENT
            landscapePct = AksharWindowConfigHelper.DEFAULT_HEIGHT_PERCENT
            onApplyLive(reset)
        },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Live miniature keyboard height preview
            KeyboardHeightPreviewCard(
                heightPercent = previewPct,
                widthPercent = previewWidthPct,
                layoutMode = previewLayoutMode,
                isLandscape = previewLandscape,
                rowCount = if (numberRowEnabled) 5 else 4,
                onSelectLandscape = { previewLandscape = it },
            )

            // Portrait height slider
            PercentSliderSection(
                label = stringRes(R.string.screen_orientation__portrait),
                percent = portraitPct,
                range = portraitRange,
                step = AksharWindowConfigHelper.HEIGHT_STEP_PERCENT,
                onPercentChange = { nextPct ->
                    previewLandscape = false
                    portraitPct = nextPct
                    val updated = AksharWindowConfigHelper.withHeightPercent(workingConfig, portraitType, nextPct)
                    workingConfig = updated
                    onApplyLive(updated)
                },
            )

            // Landscape height slider
            PercentSliderSection(
                label = stringRes(R.string.screen_orientation__landscape),
                percent = landscapePct,
                range = landscapeRange,
                step = AksharWindowConfigHelper.HEIGHT_STEP_PERCENT,
                onPercentChange = { nextPct ->
                    previewLandscape = true
                    landscapePct = nextPct
                    val updated = AksharWindowConfigHelper.withHeightPercent(workingConfig, landscapeType, nextPct)
                    workingConfig = updated
                    onApplyLive(updated)
                },
            )

            Text(
                text = stringRes(R.string.akshar__keyboard__height__sync_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun KeyboardHeightPreviewCard(
    heightPercent: Int,
    widthPercent: Int,
    layoutMode: AksharWindowLayoutMode,
    isLandscape: Boolean,
    rowCount: Int,
    onSelectLandscape: (Boolean) -> Unit,
) {
    val sizeDescriptor = when {
        heightPercent < 90 -> stringRes(R.string.akshar__keyboard__height__size_compact)
        heightPercent > 110 -> stringRes(R.string.akshar__keyboard__height__size_tall)
        else -> stringRes(R.string.akshar__keyboard__height__size_normal)
    }
    val baseHeightDp = if (isLandscape) 64f else 82f
    val targetHeight by animateDpAsState(
        targetValue = (baseHeightDp * (heightPercent / 100f)).coerceIn(44f, 128f).dp,
        label = "keyboard_height_preview",
    )
    val widthFraction by animateFloatAsState(
        targetValue = (widthPercent / 100f).coerceIn(0.55f, 1f),
        label = "keyboard_width_preview",
    )
    val boxAlignment = when (layoutMode) {
        AksharWindowLayoutMode.ONE_HANDED_LEFT -> Alignment.BottomStart
        AksharWindowLayoutMode.ONE_HANDED_RIGHT -> Alignment.BottomEnd
        AksharWindowLayoutMode.FLOATING -> Alignment.Center
        AksharWindowLayoutMode.STANDARD -> Alignment.BottomCenter
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${stringRes(R.string.akshar__keyboard__height__preview_label)}: $heightPercent% ($sizeDescriptor)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(onClick = { onSelectLandscape(false) }) {
                        Text(
                            text = stringRes(R.string.screen_orientation__portrait),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (!isLandscape) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                    TextButton(onClick = { onSelectLandscape(true) }) {
                        Text(
                            text = stringRes(R.string.screen_orientation__landscape),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isLandscape) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
            }

            // Scaled device frame showing live keyboard silhouette height & alignment
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(142.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.background)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(10.dp),
                    )
                    .padding(6.dp),
                contentAlignment = boxAlignment,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(widthFraction)
                        .height(targetHeight)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    // Smartbar candidate strip silhouette
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                    )
                    // Key rows silhouette
                    repeat(rowCount) { rowIdx ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            val keysInRow = if (rowIdx == rowCount - 1) 5 else 8
                            repeat(keysInRow) { keyIdx ->
                                val keyWeight = if (rowIdx == rowCount - 1 && keyIdx == 2) 2.6f else 1f
                                Box(
                                    modifier = Modifier
                                        .weight(keyWeight)
                                        .height(24.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(
                                            if (rowIdx == rowCount - 1 && keyIdx == 2) {
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                            } else {
                                                MaterialTheme.colorScheme.surface
                                            }
                                        ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyboardWidthDialog(
    initialConfig: ImeWindowConfigByType,
    portraitType: ImeFormFactor.Type,
    landscapeType: ImeFormFactor.Type,
    onApplyLive: (ImeWindowConfigByType) -> Unit,
    onDismiss: () -> Unit,
) {
    val portraitConfig = initialConfig[portraitType] ?: ImeWindowConfig.Default
    val landscapeConfig = initialConfig[landscapeType] ?: ImeWindowConfig.Default
    val portraitRange = remember(portraitType, portraitConfig) {
        AksharWindowConfigHelper.widthPercentRange(portraitType, portraitConfig)
    }
    val landscapeRange = remember(landscapeType, landscapeConfig) {
        AksharWindowConfigHelper.widthPercentRange(landscapeType, landscapeConfig)
    }

    var workingConfig by remember { mutableStateOf(initialConfig) }
    var portraitPct by remember {
        mutableIntStateOf(AksharWindowConfigHelper.readWidthPercent(initialConfig, portraitType))
    }
    var landscapePct by remember {
        mutableIntStateOf(AksharWindowConfigHelper.readWidthPercent(initialConfig, landscapeType))
    }

    JetPrefAlertDialog(
        title = stringRes(R.string.akshar__keyboard__width__dialog_title),
        confirmLabel = stringRes(R.string.action__ok),
        dismissLabel = stringRes(R.string.action__cancel),
        neutralLabel = stringRes(R.string.action__default),
        onConfirm = {
            onApplyLive(workingConfig)
            onDismiss()
        },
        onDismiss = {
            onApplyLive(initialConfig)
            onDismiss()
        },
        onNeutral = {
            val resetP = AksharWindowConfigHelper.withWidthPercent(
                workingConfig,
                portraitType,
                portraitRange.last,
            )
            val resetAll = AksharWindowConfigHelper.withWidthPercent(
                resetP,
                landscapeType,
                landscapeRange.last,
            )
            workingConfig = resetAll
            portraitPct = AksharWindowConfigHelper.readWidthPercent(resetAll, portraitType)
            landscapePct = AksharWindowConfigHelper.readWidthPercent(resetAll, landscapeType)
            onApplyLive(resetAll)
        },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PercentSliderSection(
                label = stringRes(R.string.screen_orientation__portrait),
                percent = portraitPct,
                range = portraitRange,
                step = AksharWindowConfigHelper.WIDTH_STEP_PERCENT,
                onPercentChange = { nextPct ->
                    portraitPct = nextPct
                    val updated = AksharWindowConfigHelper.withWidthPercent(workingConfig, portraitType, nextPct)
                    workingConfig = updated
                    onApplyLive(updated)
                },
            )
            PercentSliderSection(
                label = stringRes(R.string.screen_orientation__landscape),
                percent = landscapePct,
                range = landscapeRange,
                step = AksharWindowConfigHelper.WIDTH_STEP_PERCENT,
                onPercentChange = { nextPct ->
                    landscapePct = nextPct
                    val updated = AksharWindowConfigHelper.withWidthPercent(workingConfig, landscapeType, nextPct)
                    workingConfig = updated
                    onApplyLive(updated)
                },
            )
        }
    }
}

@Composable
private fun KeyboardLayoutModeDialog(
    activeMode: AksharWindowLayoutMode,
    onSelectMode: (AksharWindowLayoutMode) -> Unit,
    onResetDefault: () -> Unit,
    onDismiss: () -> Unit,
) {
    JetPrefAlertDialog(
        title = stringRes(R.string.akshar__keyboard__layout_mode__label),
        dismissLabel = stringRes(R.string.action__cancel),
        neutralLabel = stringRes(R.string.action__default),
        onDismiss = onDismiss,
        onNeutral = onResetDefault,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            for (mode in AksharWindowLayoutMode.entries) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(role = Role.RadioButton) { onSelectMode(mode) }
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = activeMode == mode,
                        onClick = null,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = layoutModeLabel(mode),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            Text(
                modifier = Modifier.padding(top = 6.dp),
                text = stringRes(R.string.akshar__keyboard__layout_mode__hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun PercentSliderSection(
    label: String,
    percent: Int,
    range: IntRange,
    step: Int,
    onPercentChange: (Int) -> Unit,
) {
    val span = (range.last - range.first).coerceAtLeast(0)
    val steps = if (step > 0 && span > step) (span / step) - 1 else 0
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = stringRes(R.string.unit__percent__symbol, "v" to percent),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = percent.coerceIn(range.first, range.last).toFloat(),
            onValueChange = { raw ->
                val snapped = if (step > 0) {
                    ((raw / step.toFloat()).roundToInt() * step).coerceIn(range.first, range.last)
                } else {
                    raw.roundToInt().coerceIn(range.first, range.last)
                }
                if (snapped != percent) {
                    onPercentChange(snapped)
                }
            },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = steps,
            enabled = range.first < range.last,
        )
    }
}

@Composable
private fun layoutModeLabel(mode: AksharWindowLayoutMode): String = when (mode) {
    AksharWindowLayoutMode.STANDARD -> stringRes(R.string.akshar__keyboard__layout_mode__standard)
    AksharWindowLayoutMode.ONE_HANDED_LEFT -> stringRes(R.string.akshar__keyboard__layout_mode__one_handed_left)
    AksharWindowLayoutMode.ONE_HANDED_RIGHT -> stringRes(R.string.akshar__keyboard__layout_mode__one_handed_right)
    AksharWindowLayoutMode.FLOATING -> stringRes(R.string.akshar__keyboard__layout_mode__floating)
}
