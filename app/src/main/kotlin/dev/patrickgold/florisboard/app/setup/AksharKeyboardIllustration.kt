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

package dev.patrickgold.florisboard.app.setup

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.KeyboardVoice
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.SentimentSatisfiedAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import dev.patrickgold.florisboard.R
import dev.patrickgold.florisboard.app.FlorisPreferenceStore
import dev.patrickgold.florisboard.app.settings.theme.IllustrationColors
import dev.patrickgold.florisboard.app.settings.theme.MiniKeyCap
import dev.patrickgold.florisboard.app.settings.theme.rememberIllustrationColors
import dev.patrickgold.florisboard.app.settings.theme.rememberThemePreviewStylesheets
import dev.patrickgold.florisboard.extensionManager
import dev.patrickgold.florisboard.ime.core.AksharSubtypeDisplay
import dev.patrickgold.florisboard.ime.theme.migrateLegacyThemeId
import dev.patrickgold.florisboard.lib.ext.ExtensionComponentName
import dev.patrickgold.florisboard.themeManager
import dev.patrickgold.jetpref.datastore.model.collectAsState
import kotlinx.coroutines.flow.update
import org.florisboard.lib.color.MaterialYouFlags
import org.florisboard.lib.compose.stringRes
import org.florisboard.lib.snygg.SnyggStylesheet
import org.florisboard.lib.snygg.ui.ProvideSnyggTheme
import org.florisboard.lib.snygg.ui.rememberSnyggTheme

/**
 * Interactive spotlight targets reported by [AksharKeyboardIllustration] for the Quick Guide tour.
 */
enum class TourTarget {
    WHOLE_KEYBOARD,
    FLAG,
    CALENDAR,
    EMOJI,
    ENTER,
    JOINER,
    THEME,
    PANEL_WAKYANSA,
    PANEL_PREETI,
}

private val LocalIllustrationIsNightTheme = compositionLocalOf<Boolean?> { null }

/**
 * Wraps [content] with [ProvideSnyggTheme] configured for either the user's currently active
 * keyboard theme (when [themeId] is `null`) or a specific theme component identified by [themeId].
 *
 * When [themeId] is `null`, the active theme comes directly from `ThemeManager.activeThemeInfo`
 * (respecting day/night mode, system dark mode, time-of-day schedule, and legacy ID migration).
 * When [themeId] is non-null, stylesheets are loaded and cached via
 * [rememberThemePreviewStylesheets] (which delegates to `loadThemePreviewStylesheet`).
 */
@Composable
fun ThemedIllustration(
    themeId: ExtensionComponentName? = null,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val prefs by FlorisPreferenceStore
    val themeManager by context.themeManager()
    val extensionManager by context.extensionManager()

    val accentColor by prefs.theme.accentColor.collectAsState()
    val activeThemeInfo by themeManager.activeThemeInfo.collectAsState()
    val indexedThemeExtensions by extensionManager.themes.collectAsState()
    val indexedConfigs by themeManager.indexedThemeConfigs.collectAsState()
    val previewStylesheets = rememberThemePreviewStylesheets(indexedThemeExtensions)

    val systemInDarkTheme = isSystemInDarkTheme()
    LaunchedEffect(systemInDarkTheme) {
        themeManager.configurationChangeCounter.update { it + 1 }
    }

    val resolvedThemeId = themeId?.let(::migrateLegacyThemeId)

    val stylesheet: SnyggStylesheet
    val materialYouFlags: MaterialYouFlags
    val isNightTheme: Boolean

    if (resolvedThemeId == null) {
        stylesheet = activeThemeInfo.stylesheet
        materialYouFlags = activeThemeInfo.config.materialYouFlags
        isNightTheme = activeThemeInfo.config.isNightTheme
    } else {
        val targetConfig = indexedConfigs.first[resolvedThemeId]
        stylesheet = previewStylesheets[resolvedThemeId]
            ?: activeThemeInfo.takeIf { it.name == resolvedThemeId }?.stylesheet
            ?: activeThemeInfo.stylesheet
        materialYouFlags = targetConfig?.materialYouFlags ?: activeThemeInfo.config.materialYouFlags
        isNightTheme = targetConfig?.isNightTheme ?: activeThemeInfo.config.isNightTheme
    }

    val snyggTheme = rememberSnyggTheme(stylesheet)
    CompositionLocalProvider(LocalIllustrationIsNightTheme provides isNightTheme) {
        ProvideSnyggTheme(
            snyggTheme = snyggTheme,
            dynamicAccentColor = accentColor,
            materialYouFlags = materialYouFlags,
            content = content,
        )
    }
}

/**
 * Theme-aware drawn Akshar keyboard illustration used across the Quick Guide tour, Welcome screen,
 * and Settings Home. Must be composed inside [ThemedIllustration] (or [ProvideSnyggTheme]).
 *
 * Mirrors Akshar's real Smartbar layout (mic, calendar, smiley, clipboard, overflow, and the
 * right-aligned flag badge) above either four Nepali key rows or a simplified Nepali utilities
 * panel when [showUtilitiesPanel] is `true`.
 *
 * @param modifier Layout modifier for the illustration root. When no fixed height is supplied,
 *  the illustration sizes itself to `min(220.dp, maxWidth * 0.62f)`.
 * @param showUtilitiesPanel When `true`, replaces the four keyboard rows with the Nepali
 *  utilities panel (tab chips `मिति`, `वाक्यांश`, `Preeti ↔ यूनिकोड`, `शैली` and three sample
 *  rows) while keeping the top toolbar visible.
 * @param onTargetBounds Invoked with each visible [TourTarget]'s bounding [Rect] in **pixels
 *  relative to this [AksharKeyboardIllustration]'s own root top-left origin `(0f, 0f)`**,
 *  computed via the root `LayoutCoordinates.localBoundingBoxOf(child, clipBounds = false)` for
 *  nested elements and `Rect(Offset.Zero, rootSize)` for [TourTarget.WHOLE_KEYBOARD] and
 *  [TourTarget.THEME]. An overlay matching this composable's bounds (for example `Modifier.matchParentSize()`
 *  inside a shared `Box`) can draw directly using these rects without coordinate conversion.
 */
@Composable
fun AksharKeyboardIllustration(
    modifier: Modifier = Modifier,
    showUtilitiesPanel: Boolean = false,
    onTargetBounds: (TourTarget, Rect) -> Unit = { _, _ -> },
) {
    val isNightTheme = LocalIllustrationIsNightTheme.current ?: isSystemInDarkTheme()
    val colors = rememberIllustrationColors(isNightTheme)
    val currentOnTargetBounds by rememberUpdatedState(onTargetBounds)
    val boundsTracker = remember { TargetBoundsTracker() }
    val description = stringRes(
        if (showUtilitiesPanel) {
            R.string.akshar__illustration__utilities_description
        } else {
            R.string.akshar__illustration__keyboard_description
        }
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { rootCoords ->
                boundsTracker.onRootPositioned(rootCoords, currentOnTargetBounds)
            }
            .clearAndSetSemantics {
                contentDescription = description
            },
    ) {
        val effectiveWidth = if (constraints.hasBoundedWidth) maxWidth else 360.dp
        val defaultHeight = min(220.dp, effectiveWidth * 0.62f)
        val illustrationHeight = when {
            constraints.hasFixedHeight -> maxHeight
            constraints.hasBoundedHeight -> min(defaultHeight, maxHeight)
            else -> defaultHeight
        }

        val widthScale = (effectiveWidth.value / 360f).coerceIn(0.72f, 1.15f)
        val heightScale = (illustrationHeight.value / 220f).coerceIn(0.50f, 1.10f)
        val scale = minOf(widthScale, heightScale)

        val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val framePadding = (6f * scale).coerceAtLeast(3.5f).dp
        val rowSpacing = (4.5f * scale).coerceAtLeast(2.5f).dp
        val keySpacing = (3.5f * scale).coerceAtLeast(2f).dp
        val frameCorner = (12f * scale).coerceAtLeast(8f).dp
        val keyCorner = (5.5f * scale).coerceAtLeast(3.5f).dp
        val toolbarCorner = (7f * scale).coerceAtLeast(4.5f).dp

        val rowHeightDp = ((illustrationHeight.value - framePadding.value * 2f - rowSpacing.value * 4f) / 5f)
            .coerceAtLeast(14f)
        val maxGlyphSp = (rowHeightDp * 0.60f) / fontScale
        val maxSmallSp = (rowHeightDp * 0.50f) / fontScale

        val keyFontSizeSp = minOf(13f * scale, maxGlyphSp).coerceAtLeast(6.5f)
        val smallKeyFontSizeSp = minOf(10f * scale, maxSmallSp).coerceAtLeast(6f)
        val enterFontSizeSp = minOf(14f * scale, maxGlyphSp).coerceAtLeast(7f)
        val flagFontSizeSp = minOf(13f * scale, maxGlyphSp).coerceAtLeast(6.5f)
        val tabFontSizeSp = minOf(9.5f * scale, maxSmallSp).coerceAtLeast(6f)
        val iconSize = (15f * scale).coerceIn(9.5f, 18f).dp

        val frameShape = RoundedCornerShape(frameCorner)
        val reportTarget: (TourTarget, LayoutCoordinates) -> Unit = { target, coords ->
            boundsTracker.report(target, coords, currentOnTargetBounds)
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(illustrationHeight)
                .clip(frameShape)
                .background(colors.windowBg)
                .border(1.dp, colors.frameOutline, frameShape)
                .padding(framePadding),
            verticalArrangement = Arrangement.spacedBy(rowSpacing),
        ) {
            IllustrationToolbarRow(
                colors = colors,
                showUtilitiesPanel = showUtilitiesPanel,
                iconSize = iconSize,
                flagFontSizeSp = flagFontSizeSp,
                cornerRadius = toolbarCorner,
                itemSpacing = keySpacing,
                scale = scale,
                onTargetPositioned = reportTarget,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.95f),
            )

            if (showUtilitiesPanel) {
                IllustrationUtilitiesPanel(
                    colors = colors,
                    iconSize = iconSize,
                    tabFontSizeSp = tabFontSizeSp,
                    rowFontSizeSp = smallKeyFontSizeSp,
                    rowSpacing = rowSpacing,
                    keyCorner = keyCorner,
                    scale = scale,
                    onTargetPositioned = reportTarget,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(4f),
                )
            } else {
                IllustrationKeyRows(
                    colors = colors,
                    keyFontSizeSp = keyFontSizeSp,
                    smallKeyFontSizeSp = smallKeyFontSizeSp,
                    enterFontSizeSp = enterFontSizeSp,
                    rowSpacing = rowSpacing,
                    keySpacing = keySpacing,
                    keyCorner = keyCorner,
                    onTargetPositioned = reportTarget,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(4f),
                )
            }
        }
    }
}

private class TargetBoundsTracker {
    private var root: LayoutCoordinates? = null
    private val targets = mutableMapOf<TourTarget, LayoutCoordinates>()
    private val lastReported = mutableMapOf<TourTarget, Rect>()

    fun report(
        target: TourTarget,
        coordinates: LayoutCoordinates,
        onTargetBounds: (TourTarget, Rect) -> Unit,
    ) {
        val previous = targets.put(target, coordinates)
        val rootCoords = root ?: return
        if (!rootCoords.isAttached || !coordinates.isAttached) return
        val rect = rootCoords.localBoundingBoxOf(coordinates, clipBounds = false)
        if (previous !== coordinates || lastReported[target] != rect) {
            lastReported[target] = rect
            onTargetBounds(target, rect)
        }
    }

    fun onRootPositioned(
        rootCoords: LayoutCoordinates,
        onTargetBounds: (TourTarget, Rect) -> Unit,
    ) {
        val previousRoot = root
        root = rootCoords
        if (!rootCoords.isAttached) return
        val fullRect = Rect(Offset.Zero, rootCoords.size.toSize())
        val rootChanged = previousRoot !== rootCoords
        emitIfChanged(TourTarget.WHOLE_KEYBOARD, fullRect, rootChanged, onTargetBounds)
        emitIfChanged(TourTarget.THEME, fullRect, rootChanged, onTargetBounds)

        val iterator = targets.entries.iterator()
        while (iterator.hasNext()) {
            val (target, childCoords) = iterator.next()
            if (!childCoords.isAttached) {
                iterator.remove()
                lastReported.remove(target)
            } else {
                val rect = rootCoords.localBoundingBoxOf(childCoords, clipBounds = false)
                emitIfChanged(target, rect, force = false, onTargetBounds = onTargetBounds)
            }
        }
    }

    private fun emitIfChanged(
        target: TourTarget,
        rect: Rect,
        force: Boolean,
        onTargetBounds: (TourTarget, Rect) -> Unit,
    ) {
        if (force || lastReported[target] != rect) {
            lastReported[target] = rect
            onTargetBounds(target, rect)
        }
    }
}

private data class ToolbarIconSpec(
    val icon: ImageVector,
    val target: TourTarget? = null,
    val isCalendar: Boolean = false,
)

private val TOOLBAR_ICONS = listOf(
    ToolbarIconSpec(icon = Icons.Default.KeyboardVoice),
    ToolbarIconSpec(icon = Icons.Default.CalendarMonth, target = TourTarget.CALENDAR, isCalendar = true),
    ToolbarIconSpec(icon = Icons.Default.SentimentSatisfiedAlt, target = TourTarget.EMOJI),
    ToolbarIconSpec(icon = Icons.AutoMirrored.Outlined.Assignment),
    ToolbarIconSpec(icon = Icons.Default.MoreHoriz),
)

@Composable
private fun IllustrationToolbarRow(
    colors: IllustrationColors,
    showUtilitiesPanel: Boolean,
    iconSize: Dp,
    flagFontSizeSp: Float,
    cornerRadius: Dp,
    itemSpacing: Dp,
    scale: Float,
    onTargetPositioned: (TourTarget, LayoutCoordinates) -> Unit,
    modifier: Modifier = Modifier,
) {
    val barShape = RoundedCornerShape(cornerRadius)
    val flagShape = RoundedCornerShape((cornerRadius.value * 0.85f).dp)
    val iconTint = colors.onWindow.copy(alpha = 0.84f)

    Row(
        modifier = modifier
            .clip(barShape)
            .background(colors.smartbarBg.copy(alpha = 0.9f))
            .padding(horizontal = (4f * scale).coerceAtLeast(2.5f).dp, vertical = (2f * scale).coerceAtLeast(1.5f).dp),
        horizontalArrangement = Arrangement.spacedBy(itemSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (spec in TOOLBAR_ICONS) {
            val isHighlighted = spec.isCalendar && showUtilitiesPanel
            val pillShape = RoundedCornerShape((cornerRadius.value * 0.75f).dp)
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(1f, matchHeightConstraintsFirst = true)
                    .then(
                        if (spec.target != null) {
                            Modifier.onGloballyPositioned { coords ->
                                onTargetPositioned(spec.target, coords)
                            }
                        } else {
                            Modifier
                        }
                    )
                    .clip(pillShape)
                    .background(if (isHighlighted) colors.candidateHighlightBg else Color.Transparent),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = spec.icon,
                    contentDescription = null,
                    tint = if (isHighlighted) colors.candidateHighlightFg else iconTint,
                    modifier = Modifier.size(iconSize),
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // Right-aligned language flag badge mirroring SmartbarLanguageSwitchButton
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .onGloballyPositioned { coords ->
                    onTargetPositioned(TourTarget.FLAG, coords)
                }
                .clip(flagShape)
                .background(colors.modifierKeyBg)
                .border(0.5.dp, colors.frameOutline, flagShape)
                .padding(horizontal = (7f * scale).coerceAtLeast(4f).dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = AksharSubtypeDisplay.FLAG_NEPAL,
                color = colors.onWindow,
                fontSize = flagFontSizeSp.sp,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

private val KEY_ROW_1 = listOf("क", "ख", "ग", "घ", "च", "ज", "ट")
private val KEY_ROW_2 = listOf("त", "थ", "द", "न", "प", "म", "र")
private val KEY_ROW_3 = listOf("ल", "व", "स", "ह", "य")

@Composable
private fun IllustrationKeyRows(
    colors: IllustrationColors,
    keyFontSizeSp: Float,
    smallKeyFontSizeSp: Float,
    enterFontSizeSp: Float,
    rowSpacing: Dp,
    keySpacing: Dp,
    keyCorner: Dp,
    onTargetPositioned: (TourTarget, LayoutCoordinates) -> Unit,
    modifier: Modifier = Modifier,
) {
    val keyBorder = if (colors.isBorderless) Color.Transparent else colors.frameOutline.copy(alpha = 0.14f)

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(rowSpacing),
    ) {
        // Row 1
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(keySpacing),
        ) {
            for (glyph in KEY_ROW_1) {
                MiniKeyCap(
                    label = glyph,
                    background = colors.keyBg,
                    foreground = colors.keyFg,
                    borderColor = keyBorder,
                    fontSizeSp = keyFontSizeSp,
                    cornerRadius = keyCorner,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Row 2
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(keySpacing),
        ) {
            for (glyph in KEY_ROW_2) {
                MiniKeyCap(
                    label = glyph,
                    background = colors.keyBg,
                    foreground = colors.keyFg,
                    borderColor = keyBorder,
                    fontSizeSp = keyFontSizeSp,
                    cornerRadius = keyCorner,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Row 3 (Shift + Nepali glyphs + Backspace)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(keySpacing),
        ) {
            MiniKeyCap(
                label = "⇧",
                background = colors.modifierKeyBg,
                foreground = colors.mutedFg,
                borderColor = Color.Transparent,
                fontSizeSp = keyFontSizeSp,
                cornerRadius = keyCorner,
                modifier = Modifier.weight(1.25f),
            )
            for (glyph in KEY_ROW_3) {
                MiniKeyCap(
                    label = glyph,
                    background = colors.keyBg,
                    foreground = colors.keyFg,
                    borderColor = keyBorder,
                    fontSizeSp = keyFontSizeSp,
                    cornerRadius = keyCorner,
                    modifier = Modifier.weight(1f),
                )
            }
            MiniKeyCap(
                label = "⌫",
                background = colors.modifierKeyBg,
                foreground = colors.mutedFg,
                borderColor = Color.Transparent,
                fontSizeSp = keyFontSizeSp,
                cornerRadius = keyCorner,
                modifier = Modifier.weight(1.25f),
            )
        }

        // Row 4 (Symbols + Spacebar + Joiner + Enter)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(keySpacing),
        ) {
            MiniKeyCap(
                label = "१२३",
                background = colors.modifierKeyBg,
                foreground = colors.mutedFg,
                borderColor = Color.Transparent,
                fontSizeSp = smallKeyFontSizeSp,
                cornerRadius = keyCorner,
                modifier = Modifier.weight(1.35f),
            )
            MiniKeyCap(
                label = "नेपाली",
                background = if (colors.isBorderless) colors.modifierKeyBg else colors.keyBg,
                foreground = colors.mutedFg,
                borderColor = keyBorder,
                fontSizeSp = smallKeyFontSizeSp,
                cornerRadius = keyCorner,
                modifier = Modifier.weight(3.1f),
            )
            MiniKeyCap(
                label = "▸|◂",
                background = colors.modifierKeyBg,
                foreground = colors.keyFg,
                borderColor = Color.Transparent,
                fontSizeSp = smallKeyFontSizeSp,
                cornerRadius = keyCorner,
                modifier = Modifier
                    .weight(1.15f)
                    .onGloballyPositioned { coords ->
                        onTargetPositioned(TourTarget.JOINER, coords)
                    },
            )
            MiniKeyCap(
                label = "↵",
                background = colors.enterBg,
                foreground = colors.enterFg,
                borderColor = Color.Transparent,
                fontSizeSp = enterFontSizeSp,
                cornerRadius = keyCorner,
                modifier = Modifier
                    .weight(1.4f)
                    .onGloballyPositioned { coords ->
                        onTargetPositioned(TourTarget.ENTER, coords)
                    },
            )
        }
    }
}

private data class UtilityTabChipSpec(
    val label: String,
    val weight: Float,
    val selected: Boolean = false,
    val target: TourTarget? = null,
)

private val PANEL_TAB_CHIPS = listOf(
    UtilityTabChipSpec(label = "मिति", weight = 0.70f, selected = true),
    UtilityTabChipSpec(label = "वाक्यांश", weight = 1.0f, target = TourTarget.PANEL_WAKYANSA),
    UtilityTabChipSpec(label = "Preeti ↔ यूनिकोड", weight = 2.1f, target = TourTarget.PANEL_PREETI),
    UtilityTabChipSpec(label = "शैली", weight = 0.70f),
)

private data class UtilitySampleRowSpec(
    val primary: String,
    val badge: String,
)

private val PANEL_SAMPLE_ROWS = listOf(
    UtilitySampleRowSpec(primary = "नमस्ते, तपाईंलाई कस्तो छ?", badge = "वाक्यांश"),
    UtilitySampleRowSpec(primary = "धन्यवाद · शुभ बिहानी", badge = "अभिवादन"),
    UtilitySampleRowSpec(primary = "२०८३ पुस ५ · वि.सं.", badge = "मिति"),
)

@Composable
private fun IllustrationUtilitiesPanel(
    colors: IllustrationColors,
    iconSize: Dp,
    tabFontSizeSp: Float,
    rowFontSizeSp: Float,
    rowSpacing: Dp,
    keyCorner: Dp,
    scale: Float,
    onTargetPositioned: (TourTarget, LayoutCoordinates) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardBg = if (colors.isBorderless) colors.modifierKeyBg else colors.keyBg
    val cardShape = RoundedCornerShape(keyCorner)
    val badgeShape = RoundedCornerShape((keyCorner.value * 0.75f).dp)
    val badgeFontSizeSp = (rowFontSizeSp * 0.85f).coerceAtLeast(5.5f)

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(rowSpacing),
    ) {
        // Panel header: circular back button + segmented tab chip rail mirroring NepaliUtilitiesPanel
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.95f),
            horizontalArrangement = Arrangement.spacedBy((4f * scale).coerceAtLeast(2.5f).dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(1f, matchHeightConstraintsFirst = true)
                    .clip(CircleShape)
                    .background(cardBg)
                    .border(0.75.dp, colors.frameOutline, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = null,
                    tint = colors.onWindow,
                    modifier = Modifier.size((iconSize.value * 0.85f).dp),
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(colors.smartbarBg)
                    .padding(horizontal = (3f * scale).coerceAtLeast(2f).dp, vertical = (2f * scale).coerceAtLeast(1.5f).dp),
                horizontalArrangement = Arrangement.spacedBy((3f * scale).coerceAtLeast(2f).dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (tab in PANEL_TAB_CHIPS) {
                    val chipBg = if (tab.selected) colors.accentBg else cardBg
                    val chipFg = if (tab.selected) colors.enterFg else colors.keyFg
                    Box(
                        modifier = Modifier
                            .weight(tab.weight)
                            .fillMaxHeight()
                            .then(
                                if (tab.target != null) {
                                    Modifier.onGloballyPositioned { coords ->
                                        onTargetPositioned(tab.target, coords)
                                    }
                                } else {
                                    Modifier
                                }
                            )
                            .clip(CircleShape)
                            .background(chipBg)
                            .then(
                                if (!tab.selected) {
                                    Modifier.border(0.5.dp, colors.frameOutline, CircleShape)
                                } else {
                                    Modifier
                                }
                            )
                            .padding(horizontal = (4f * scale).coerceAtLeast(2f).dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = tab.label,
                            color = chipFg,
                            fontSize = tabFontSizeSp.sp,
                            fontWeight = if (tab.selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // Three sample rows mirroring utility snippet and date cards
        for (sample in PANEL_SAMPLE_ROWS) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(cardShape)
                    .background(cardBg)
                    .border(0.5.dp, colors.frameOutline, cardShape)
                    .padding(horizontal = (8f * scale).coerceAtLeast(5f).dp),
                horizontalArrangement = Arrangement.spacedBy((6f * scale).coerceAtLeast(4f).dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = sample.primary,
                    color = colors.keyFg,
                    fontSize = rowFontSizeSp.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .clip(badgeShape)
                        .background(colors.candidateHighlightBg)
                        .padding(
                            horizontal = (6f * scale).coerceAtLeast(4f).dp,
                            vertical = (2f * scale).coerceAtLeast(1f).dp,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = sample.badge,
                        color = colors.candidateHighlightFg,
                        fontSize = badgeFontSizeSp.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}
