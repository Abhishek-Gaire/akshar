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

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.patrickgold.florisboard.BuildConfig
import dev.patrickgold.florisboard.R
import dev.patrickgold.florisboard.clipboardManager
import dev.patrickgold.florisboard.editorInstance
import dev.patrickgold.florisboard.ime.ImeUiMode
import dev.patrickgold.florisboard.ime.editor.InputAttributes
import dev.patrickgold.florisboard.ime.keyboard.FlorisImeSizing
import dev.patrickgold.florisboard.ime.text.key.KeyVariation
import dev.patrickgold.florisboard.ime.theme.FlorisImeUi
import dev.patrickgold.florisboard.keyboardManager
import org.akshar.linguistics.BikramSambatCalendar
import org.akshar.linguistics.DevanagariScript
import org.akshar.linguistics.NepaliSnippets
import org.akshar.linguistics.PreetiUnicodeConverter
import org.florisboard.lib.android.showShortToastSync
import org.florisboard.lib.compose.florisHorizontalScroll
import org.florisboard.lib.compose.florisVerticalScroll
import org.florisboard.lib.compose.stringRes
import org.florisboard.lib.snygg.ui.SnyggBox
import org.florisboard.lib.snygg.ui.SnyggButton
import org.florisboard.lib.snygg.ui.SnyggChip
import org.florisboard.lib.snygg.ui.SnyggColumn
import org.florisboard.lib.snygg.ui.SnyggIcon
import org.florisboard.lib.snygg.ui.SnyggRow
import org.florisboard.lib.snygg.ui.SnyggText
import org.florisboard.lib.snygg.ui.rememberSnyggThemeQuery
import java.util.TimeZone

private enum class NepaliUtilityTab(val label: String) {
    DATE("मिति / Date"),
    SNIPPETS("वाक्यांश"),
    NUMERALS("१२३ ↔ 123"),
    PREETI("Preeti ↔ यूनिकोड"),
    STYLISH("Style / शैली"),
    STICKERS("स्टिकर / Stickers"),
    TRANSLATE("अनुवाद / Translate"),
}

private enum class PreetiDirection(val label: String) {
    PREETI_TO_UNICODE("Preeti → Unicode"),
    UNICODE_TO_PREETI("Unicode → Preeti"),
}

private val QuickTranslatePhrases = listOf(
    "नमस्ते",
    "धन्यवाद",
    "तपाईंलाई कस्तो छ",
    "सञ्चै छु",
    "शुभ बिहानी",
    "जन्मदिनको शुभकामना",
    "बाटोमा छु",
    "एकछिन पर्खनुहोस्",
    "Thank you",
    "Good morning",
    "See you again",
    "I need help",
    "Please call me",
    "How much does this cost",
)

/**
 * Dedicated Nepali-specific utilities panel powered by the shared KMP `:core:nepali-linguistics`
 * module and offline Akshar helpers:
 * - Bikram Sambat (1970-2100 BS) & Gregorian date insertion with day stepper;
 * - Categorized Nepali greetings, honorifics, formal letter, administrative & symbol snippets;
 * - Nepali (`०-९`) <-> ASCII (`0-9`) numeral conversion on selected or non-sensitive clipboard text;
 * - Clean-room Preeti <-> Unicode legacy text conversion (strictly separate from normal typing);
 * - Stylish English Unicode text converter with Devanagari script guard & accessibility warning;
 * - Pluggable opt-in offline Nepali <-> English phrasebook & word lookup with privacy blocking.
 */
@Composable
fun NepaliUtilitiesPanel(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val keyboardManager by context.keyboardManager()
    val editorInstance by context.editorInstance()
    val clipboardManager by context.clipboardManager()

    val primaryClip by clipboardManager.primaryClipFlow.collectAsState()
    val activeContent by editorInstance.activeContentFlow.collectAsState()
    val activeInfo by editorInstance.activeInfoFlow.collectAsState()
    val activeState by keyboardManager.activeState.collectAsState()

    var activeTab by remember { mutableStateOf(NepaliUtilityTab.DATE) }

    val isPasswordField = remember(activeInfo, activeState.keyVariation) {
        activeState.keyVariation == KeyVariation.PASSWORD ||
            when (activeInfo.inputAttributes.variation) {
                InputAttributes.Variation.PASSWORD,
                InputAttributes.Variation.VISIBLE_PASSWORD,
                InputAttributes.Variation.WEB_PASSWORD,
                -> true
                else -> false
            }
    }
    val isIncognito = activeState.isIncognitoMode
    val isPrivacyBlocked = isPasswordField || isIncognito

    // Safe source text for numeral / Preeti / Stylish conversion: prefers selected text, falls back
    // to non-sensitive primary clipboard text (never exposes sensitive/password clips).
    val safeSourceText = remember(activeContent.selectedText, primaryClip, isPasswordField) {
        if (isPasswordField) {
            ""
        } else {
            val selected = activeContent.selectedText
            when {
                selected.isNotBlank() -> selected
                primaryClip != null && !primaryClip!!.isSensitive -> primaryClip!!.text?.toString().orEmpty()
                else -> ""
            }
        }
    }

    // Safe candidate text for manual tap-to-translate: selected text, composing text, or non-sensitive clip.
    val safeTranslateSourceText = remember(
        activeContent.selectedText,
        activeContent.composingText,
        primaryClip,
        isPrivacyBlocked,
    ) {
        if (isPrivacyBlocked) {
            ""
        } else {
            when {
                activeContent.selectedText.isNotBlank() -> activeContent.selectedText
                activeContent.composingText.isNotBlank() -> activeContent.composingText
                primaryClip != null && !primaryClip!!.isSensitive -> primaryClip!!.text?.toString().orEmpty()
                else -> ""
            }
        }
    }

    val palette = rememberUtilitiesPalette()

    SnyggColumn(
        modifier = modifier
            .fillMaxWidth()
            .height(FlorisImeSizing.imeUiHeight()),
    ) {
        // Header row: circular outlined back button + rounded pill segmented tab rail
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                onClick = { keyboardManager.activeState.imeUiMode = ImeUiMode.TEXT },
                shape = CircleShape,
                color = palette.surface,
                contentColor = palette.onSurface,
                border = BorderStroke(1.dp, palette.cardBorder),
                modifier = Modifier
                    .size(36.dp)
                    .semantics {
                        contentDescription = "Back to keyboard"
                        role = Role.Button
                    },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(palette.surfaceVariant)
                    .florisHorizontalScroll()
                    .padding(horizontal = 4.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (tab in NepaliUtilityTab.entries) {
                    val icon = when (tab) {
                        NepaliUtilityTab.DATE -> Icons.Default.CalendarMonth
                        NepaliUtilityTab.SNIPPETS -> Icons.Default.FormatQuote
                        NepaliUtilityTab.NUMERALS -> Icons.Default.Numbers
                        NepaliUtilityTab.PREETI -> Icons.AutoMirrored.Filled.CompareArrows
                        NepaliUtilityTab.STYLISH -> Icons.Default.TextFields
                        NepaliUtilityTab.STICKERS -> Icons.Default.Image
                        NepaliUtilityTab.TRANSLATE -> Icons.Default.Translate
                    }
                    val tabLabel = when (tab) {
                        NepaliUtilityTab.STYLISH -> stringRes(R.string.akshar__utilities__tab_stylish)
                        NepaliUtilityTab.STICKERS -> stringRes(R.string.akshar__utilities__tab_stickers)
                        NepaliUtilityTab.TRANSLATE -> stringRes(R.string.akshar__utilities__tab_translate)
                        else -> tab.label
                    }
                    UtilityTabPill(
                        label = tabLabel,
                        icon = icon,
                        selected = activeTab == tab,
                        palette = palette,
                        onClick = { activeTab = tab },
                    )
                }
            }
        }

        // Body content
        SnyggColumn(
            elementName = FlorisImeUi.ClipboardContent.elementName,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 4.dp)
                .florisVerticalScroll(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when (activeTab) {
                NepaliUtilityTab.DATE -> BikramSambatDateSection(
                    palette = palette,
                    onInsert = { text -> runCatching { editorInstance.commitText(text) } },
                )
                NepaliUtilityTab.SNIPPETS -> NepaliSnippetsSection(
                    palette = palette,
                    onInsert = { text -> runCatching { editorInstance.commitText(text) } },
                )
                NepaliUtilityTab.NUMERALS -> NumeralConverterSection(
                    sourceText = safeSourceText,
                    palette = palette,
                    onInsert = { text -> runCatching { editorInstance.commitText(text) } },
                )
                NepaliUtilityTab.PREETI -> PreetiConverterSection(
                    sourceText = safeSourceText,
                    onInsert = { text -> runCatching { editorInstance.commitText(text) } },
                    onCopy = { text ->
                        runCatching {
                            clipboardManager.addNewPlaintext(text)
                            context.showShortToastSync("Converted text copied")
                        }
                    },
                )
                NepaliUtilityTab.STYLISH -> {
                    val copiedToast = stringRes(R.string.akshar__stylish__copied)
                    StylishTextSection(
                        sourceText = safeSourceText,
                        palette = palette,
                        onInsert = { text -> runCatching { editorInstance.commitText(text) } },
                        onCopy = { text ->
                            runCatching {
                                clipboardManager.addNewPlaintext(text)
                                context.showShortToastSync(copiedToast)
                            }
                        },
                    )
                }
                NepaliUtilityTab.STICKERS -> {
                    val unsupportedToast = stringRes(R.string.akshar__stickers__unsupported_app)
                    val failedToast = stringRes(R.string.akshar__stickers__send_failed)
                    val privacyBlockedToast = stringRes(R.string.akshar__stickers__privacy_blocked)
                    NepaliStickersSection(
                        sourceText = safeTranslateSourceText,
                        isPrivacyBlocked = isPrivacyBlocked,
                        palette = palette,
                        onSendSticker = { id, text, subtitle, style ->
                            if (isPrivacyBlocked) {
                                context.showShortToastSync(privacyBlockedToast)
                            } else {
                                val uri = runCatching {
                                    NepaliStickerRenderer.renderToContentUri(
                                        context = context,
                                        stickerId = id,
                                        rawText = text,
                                        subtitle = subtitle,
                                        style = style,
                                    )
                                }.getOrNull()
                                if (uri == null) {
                                    context.showShortToastSync(failedToast)
                                } else {
                                    val sent = runCatching {
                                        editorInstance.commitStickerContent(
                                            uri = uri,
                                            mimeType = NepaliStickerPacks.STICKER_MIME_TYPE,
                                            description = text,
                                        )
                                    }.getOrDefault(false)
                                    if (!sent) {
                                        context.showShortToastSync(unsupportedToast)
                                    }
                                }
                            }
                        },
                    )
                }
                NepaliUtilityTab.TRANSLATE -> {
                    val copiedToast = stringRes(R.string.akshar__translate__copied)
                    TranslationSection(
                        sourceText = safeTranslateSourceText,
                        isSensitiveField = isPasswordField,
                        isIncognitoSession = isIncognito,
                        onInsert = { text -> runCatching { editorInstance.commitText(text) } },
                        onCopy = { text ->
                            runCatching {
                                clipboardManager.addNewPlaintext(text)
                                context.showShortToastSync(copiedToast)
                            }
                        },
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

private data class UtilitiesPalette(
    val windowBg: Color,
    val onWindow: Color,
    val surface: Color,
    val onSurface: Color,
    val surfaceVariant: Color,
    val subtleAccentSurface: Color,
    val badgeSurface: Color,
    val accent: Color,
    val onAccent: Color,
    val muted: Color,
    val cardBorder: Color,
    val divider: Color,
)

@Composable
private fun rememberUtilitiesPalette(): UtilitiesPalette {
    val windowStyle = rememberSnyggThemeQuery(FlorisImeUi.Window.elementName)
    val cardStyle = rememberSnyggThemeQuery(FlorisImeUi.ClipboardItem.elementName)
    val trackStyle = rememberSnyggThemeQuery(FlorisImeUi.ClipboardFilterRow.elementName)
    val activeChipStyle = rememberSnyggThemeQuery(
        elementName = FlorisImeUi.ClipboardFilterChip.elementName,
        attributes = mapOf("state" to "active"),
    )
    val accentButtonStyle = rememberSnyggThemeQuery(FlorisImeUi.ClipboardHistoryDisabledButton.elementName)
    val hintStyle = rememberSnyggThemeQuery(FlorisImeUi.KeyHint.elementName)

    val windowBg = windowStyle.background(Color.Unspecified).takeOrElse { Color(0xFFEFEAE2) }
    val onWindow = windowStyle.foreground(Color.Unspecified).takeOrElse { Color(0xFF1B2A4A) }
    val rawSurface = cardStyle.background(Color.Unspecified).takeOrElse {
        lerp(windowBg, Color.White, 0.25f)
    }
    val surface = if (rawSurface.alpha < 0.1f) {
        lerp(windowBg, onWindow, 0.08f).copy(alpha = 0.92f)
    } else {
        rawSurface
    }
    val onSurface = cardStyle.foreground(Color.Unspecified).takeOrElse { onWindow }
    val rawTrack = trackStyle.background(Color.Unspecified).takeOrElse {
        lerp(windowBg, onWindow, 0.07f)
    }
    val surfaceVariant = if (rawTrack.alpha < 0.1f) {
        lerp(windowBg, onWindow, 0.09f)
    } else {
        rawTrack
    }
    val accent = activeChipStyle.background(Color.Unspecified).takeOrElse {
        accentButtonStyle.background(Color.Unspecified).takeOrElse { Color(0xFFC8102E) }
    }
    val onAccent = activeChipStyle.foreground(Color.Unspecified).takeOrElse {
        accentButtonStyle.foreground(Color.Unspecified).takeOrElse { Color.White }
    }
    val muted = hintStyle.foreground(Color.Unspecified).takeOrElse {
        onSurface.copy(alpha = 0.68f)
    }
    val subtleAccentSurface = lerp(surface, accent, 0.045f)
    val badgeSurface = lerp(surfaceVariant, accent, 0.06f)
    val cardBorder = lerp(onSurface, accent, 0.45f).copy(alpha = 0.22f)
    val divider = lerp(onSurface, accent, 0.30f).copy(alpha = 0.14f)

    return UtilitiesPalette(
        windowBg = windowBg,
        onWindow = onWindow,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        subtleAccentSurface = subtleAccentSurface,
        badgeSurface = badgeSurface,
        accent = accent,
        onAccent = onAccent,
        muted = muted,
        cardBorder = cardBorder,
        divider = divider,
    )
}

@Composable
private fun UtilityTabPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    palette: UtilitiesPalette,
    onClick: () -> Unit,
) {
    val bg = if (selected) palette.accent else Color.Transparent
    val fg = if (selected) palette.onAccent else palette.onSurface.copy(alpha = 0.86f)
    val iconTint = if (selected) palette.onAccent else palette.muted
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = if (selected) 11.dp else 9.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = label,
            color = fg,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

internal fun formatDayOffsetBadge(dayOffset: Int): String = when {
    dayOffset == 0 -> "आज · Today"
    dayOffset == -1 -> "हिजो · Yesterday"
    dayOffset == 1 -> "भोलि · Tomorrow"
    dayOffset > 1 -> "+${DevanagariScript.toNepaliDigits(dayOffset.toString())} दिन · +${dayOffset}d"
    else -> "-${DevanagariScript.toNepaliDigits((-dayOffset).toString())} दिन · ${dayOffset}d"
}

internal fun snippetCategoryLabels(category: NepaliSnippets.Category): Pair<String, String> = when (category) {
    NepaliSnippets.Category.GREETINGS -> "अभिवादन" to "Greetings"
    NepaliSnippets.Category.HONORIFICS -> "आदरार्थी" to "Honorifics"
    NepaliSnippets.Category.FORMAL_LETTER -> "निवेदन/पत्र" to "Formal Letters"
    NepaliSnippets.Category.ADMINISTRATIVE -> "प्रशासनिक" to "Administrative"
    NepaliSnippets.Category.PUNCTUATION -> "चिह्न/प्रतीक" to "Symbols"
}

@Composable
private fun BikramSambatDateSection(
    palette: UtilitiesPalette,
    onInsert: (String) -> Unit,
) {
    val todayEpochDay = remember { currentLocalEpochDay() }
    var dayOffset by remember { mutableIntStateOf(0) }
    val targetEpochDay = todayEpochDay + dayOffset
    val adDate = remember(targetEpochDay) { BikramSambatCalendar.adFromEpochDay(targetEpochDay) }
    val bsDate = remember(targetEpochDay) {
        runCatching { BikramSambatCalendar.bsFromEpochDay(targetEpochDay) }.getOrNull()
    }

    if (bsDate != null) {
        val nepaliDate = remember(bsDate) { BikramSambatCalendar.formatNepali(bsDate) }
        val nepaliWithWeekday = remember(bsDate) { BikramSambatCalendar.formatNepaliWithWeekday(bsDate) }
        val nepaliNumeric = remember(bsDate) { BikramSambatCalendar.formatNepaliNumeric(bsDate) }
        val bsEnglish = remember(bsDate) { BikramSambatCalendar.formatEnglish(bsDate) }
        val weekdayNepali = remember(bsDate) { BikramSambatCalendar.weekdayNepali(bsDate) }
        val adIso = remember(adDate) { adDate.toString() }
        val bsIso = remember(bsDate) { bsDate.toString() }
        val dayBadge = remember(dayOffset) { formatDayOffsetBadge(dayOffset) }

        // Hero date card with integrated day stepper controls
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.cardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .semantics(mergeDescendants = true) {
                            contentDescription = "$dayBadge: $nepaliDate ($weekdayNepali, $adIso). Tap to insert."
                            role = Role.Button
                        }
                        .clickable(role = Role.Button) { onInsert(nepaliDate) },
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = dayBadge,
                            color = palette.accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(palette.badgeSurface)
                                .padding(horizontal = 10.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = "Tap to insert",
                                color = palette.muted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                            )
                        }
                    }
                    Text(
                        text = nepaliDate,
                        color = palette.onSurface,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "$weekdayNepali · $adIso",
                        color = palette.muted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                HorizontalDivider(
                    thickness = 1.dp,
                    color = palette.divider,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DateStepperPillButton(
                        modifier = Modifier.weight(1f),
                        text = "Prev",
                        leadingIcon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        filled = false,
                        palette = palette,
                        onClick = { dayOffset -= 1 },
                    )
                    DateStepperPillButton(
                        modifier = Modifier.weight(1f),
                        text = "आज / Today",
                        filled = true,
                        palette = palette,
                        onClick = { dayOffset = 0 },
                    )
                    DateStepperPillButton(
                        modifier = Modifier.weight(1f),
                        text = "Next",
                        trailingIcon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        filled = false,
                        palette = palette,
                        onClick = { dayOffset += 1 },
                    )
                }
            }
        }

        // Section 1: Nepali (वि.सं.)
        Text(
            text = "Nepali (वि.सं.)",
            color = palette.muted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(start = 2.dp, top = 2.dp),
        )
        DateFormatCard(
            label = "बार सहित",
            value = nepaliWithWeekday,
            palette = palette,
            modifier = Modifier.fillMaxWidth(),
            onClick = { onInsert(nepaliWithWeekday) },
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DateFormatCard(
                label = "नेपाली मिति",
                value = nepaliDate,
                palette = palette,
                modifier = Modifier.weight(1f),
                onClick = { onInsert(nepaliDate) },
            )
            DateFormatCard(
                label = "अङ्क (वि.सं.)",
                value = nepaliNumeric,
                palette = palette,
                modifier = Modifier.weight(1f),
                onClick = { onInsert(nepaliNumeric) },
            )
        }

        // Section 2: English & ISO
        Text(
            text = "English & ISO",
            color = palette.muted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(start = 2.dp, top = 2.dp),
        )
        DateFormatCard(
            label = "BS (English)",
            value = bsEnglish,
            palette = palette,
            modifier = Modifier.fillMaxWidth(),
            onClick = { onInsert(bsEnglish) },
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DateFormatCard(
                label = "AD (ISO)",
                value = adIso,
                palette = palette,
                modifier = Modifier.weight(1f),
                onClick = { onInsert(adIso) },
            )
            DateFormatCard(
                label = "BS (ISO)",
                value = bsIso,
                palette = palette,
                modifier = Modifier.weight(1f),
                onClick = { onInsert(bsIso) },
            )
        }
    } else {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.cardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "AD: $adDate (outside BS ${BikramSambatCalendar.SUPPORTED_RANGE} range)",
                    color = palette.onSurface,
                    fontSize = 13.sp,
                )
                DateStepperPillButton(
                    text = "आज / Today",
                    filled = true,
                    palette = palette,
                    onClick = { dayOffset = 0 },
                )
            }
        }
    }
}

@Composable
private fun DateStepperPillButton(
    text: String,
    filled: Boolean,
    palette: UtilitiesPalette,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (filled) palette.accent else palette.subtleAccentSurface,
        contentColor = if (filled) palette.onAccent else palette.onSurface,
        border = if (filled) null else BorderStroke(1.dp, palette.cardBorder),
        modifier = modifier.height(36.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(2.dp))
            }
            Text(
                text = text,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            if (trailingIcon != null) {
                Spacer(modifier = Modifier.width(2.dp))
                Icon(
                    imageVector = trailingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun DateFormatCard(
    label: String,
    value: String,
    palette: UtilitiesPalette,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val cardA11y = "$label: $value"
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = palette.surface,
        contentColor = palette.onSurface,
        border = BorderStroke(1.dp, palette.cardBorder),
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = cardA11y
            role = Role.Button
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    color = palette.muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = null,
                    tint = palette.muted.copy(alpha = 0.78f),
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = value,
                color = palette.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NepaliSnippetsSection(
    palette: UtilitiesPalette,
    onInsert: (String) -> Unit,
) {
    var selectedCategory by remember { mutableStateOf(NepaliSnippets.Category.GREETINGS) }
    val snippets = remember(selectedCategory) { NepaliSnippets.byCategory(selectedCategory) }
    val (selectedNepaliLabel, selectedEnglishLabel) = remember(selectedCategory) {
        snippetCategoryLabels(selectedCategory)
    }

    // Category selector card
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.subtleAccentSurface,
        border = BorderStroke(1.dp, palette.cardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Category",
                    color = palette.muted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = "${snippets.size} phrases",
                    color = palette.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (cat in NepaliSnippets.Category.entries) {
                    val isSelected = selectedCategory == cat
                    val (catLabel, _) = snippetCategoryLabels(cat)
                    Surface(
                        onClick = { selectedCategory = cat },
                        shape = CircleShape,
                        color = if (isSelected) palette.accent else palette.surface,
                        contentColor = if (isSelected) palette.onAccent else palette.onSurface,
                        border = if (isSelected) null else BorderStroke(1.dp, palette.cardBorder),
                    ) {
                        Text(
                            text = catLabel,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }
    }

    // Active category subheader + tap hint
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "$selectedNepaliLabel · $selectedEnglishLabel",
            color = palette.muted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "Tap to insert",
            color = palette.muted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Normal,
            maxLines = 1,
        )
    }

    // Ordered phrase tiles
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (snippet in snippets) {
            Surface(
                onClick = { onInsert(snippet.text) },
                shape = RoundedCornerShape(14.dp),
                color = palette.surface,
                contentColor = palette.onSurface,
                border = BorderStroke(1.dp, palette.cardBorder),
                modifier = Modifier.semantics {
                    contentDescription = snippet.text
                    role = Role.Button
                },
            ) {
                Text(
                    text = snippet.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NumeralConverterSection(
    sourceText: String,
    palette: UtilitiesPalette,
    onInsert: (String) -> Unit,
) {
    // Quick Nepali digits & currency row
    val quickItems = remember {
        listOf("०", "१", "२", "३", "४", "५", "६", "७", "८", "९", "₨", "रु.", "।", "॥")
    }
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        for (item in quickItems) {
            Surface(
                onClick = { onInsert(item) },
                shape = RoundedCornerShape(12.dp),
                color = palette.surface,
                contentColor = palette.onSurface,
                border = BorderStroke(1.dp, palette.cardBorder),
            ) {
                Text(
                    text = item,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }
    }

    if (sourceText.isBlank()) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = palette.surface,
            contentColor = palette.onSurface,
            border = BorderStroke(1.dp, palette.cardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                modifier = Modifier.padding(12.dp),
                text = "Select text or copy numbers to convert between नेपाली (०-९) and English (0-9) digits.",
                color = palette.muted,
                fontSize = 12.sp,
            )
        }
    } else {
        val toNepali = remember(sourceText) { DevanagariScript.toNepaliDigits(sourceText) }
        val toAscii = remember(sourceText) { DevanagariScript.toAsciiDigits(sourceText) }
        UtilityInsertCard(
            label = "→ नेपाली अङ्क (Tap to insert)",
            value = toNepali,
            palette = palette,
            modifier = Modifier.fillMaxWidth(),
            onClick = { onInsert(toNepali) },
        )
        UtilityInsertCard(
            label = "→ English digits (Tap to insert)",
            value = toAscii,
            palette = palette,
            modifier = Modifier.fillMaxWidth(),
            onClick = { onInsert(toAscii) },
        )
    }
}

@Composable
private fun PreetiConverterSection(
    sourceText: String,
    onInsert: (String) -> Unit,
    onCopy: (String) -> Unit,
) {
    var direction by remember { mutableStateOf(PreetiDirection.PREETI_TO_UNICODE) }

    SnyggRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (dir in PreetiDirection.entries) {
            SnyggChip(
                elementName = FlorisImeUi.ClipboardFilterChip.elementName,
                attributes = mapOf("state" to if (direction == dir) "active" else "inactive"),
                onClick = { direction = dir },
                imageVector = Icons.Default.SwapHoriz,
                text = dir.label,
            )
        }
    }

    if (sourceText.isBlank()) {
        SnyggBox(
            elementName = FlorisImeUi.ClipboardItem.elementName,
            attributes = mapOf("type" to "text"),
            modifier = Modifier.fillMaxWidth(),
        ) {
            SnyggText(
                modifier = Modifier.padding(8.dp),
                text = "Select text or copy legacy Preeti / Unicode Nepali text to preview and insert the converted output. " +
                    "Sensitive clipboard entries are never read.",
            )
        }
    } else {
        val converted = remember(sourceText, direction) {
            when (direction) {
                PreetiDirection.PREETI_TO_UNICODE -> PreetiUnicodeConverter.preetiToUnicode(sourceText)
                PreetiDirection.UNICODE_TO_PREETI -> PreetiUnicodeConverter.unicodeToPreeti(sourceText)
            }
        }
        SnyggBox(
            elementName = FlorisImeUi.ClipboardItem.elementName,
            attributes = mapOf("type" to "text"),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Source: ${sourceText.take(120)}",
                    color = LocalContentColor.current.copy(alpha = 0.7f),
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = converted.take(240),
                    color = LocalContentColor.current,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        SnyggRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SnyggButton(
                elementName = FlorisImeUi.ClipboardHistoryDisabledButton.elementName,
                onClick = { onInsert(converted) },
            ) {
                SnyggText(text = "Insert Converted")
            }
            SnyggButton(
                elementName = FlorisImeUi.ClipboardHistoryDisabledButton.elementName,
                onClick = { onCopy(converted) },
            ) {
                SnyggIcon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = "Copy converted text",
                )
                Spacer(modifier = Modifier.width(6.dp))
                SnyggText(text = "Copy")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StylishTextSection(
    sourceText: String,
    palette: UtilitiesPalette,
    onInsert: (String) -> Unit,
    onCopy: (String) -> Unit,
) {
    val effectiveInput = if (sourceText.isNotBlank()) sourceText else StylishTextConverter.DEFAULT_PREVIEW_SAMPLE
    var selectedStyle by remember { mutableStateOf(StylishTextStyle.BOLD) }
    val previews = remember(effectiveInput) { StylishTextConverter.convertAll(effectiveInput) }

    // Mandatory bilingual accessibility warning for screen readers (TalkBack / VoiceOver)
    SnyggBox(
        elementName = FlorisImeUi.ClipboardItem.elementName,
        attributes = mapOf("type" to "text"),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Top,
        ) {
            SnyggIcon(
                modifier = Modifier.size(16.dp),
                imageVector = Icons.Default.Warning,
                contentDescription = null,
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringRes(R.string.akshar__stylish__a11y_warning),
                    color = LocalContentColor.current,
                    fontSize = 11.sp,
                )
                Text(
                    text = stringRes(R.string.akshar__stylish__devanagari_guard),
                    color = LocalContentColor.current.copy(alpha = 0.72f),
                    fontSize = 10.sp,
                )
            }
        }
    }

    if (sourceText.isBlank()) {
        Text(
            modifier = Modifier.padding(horizontal = 2.dp),
            text = stringRes(R.string.akshar__stylish__empty_hint),
            color = LocalContentColor.current.copy(alpha = 0.75f),
            fontSize = 11.sp,
        )
    }

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        for ((style, converted) in previews) {
            UtilityInsertCard(
                label = "${style.displayName} (${style.sampleGlyphs})",
                value = converted.take(120),
                palette = palette,
                onClick = {
                    selectedStyle = style
                    onInsert(converted)
                },
            )
        }
    }

    val selectedConverted = remember(effectiveInput, selectedStyle) {
        StylishTextConverter.convert(effectiveInput, selectedStyle)
    }
    SnyggRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SnyggButton(
            elementName = FlorisImeUi.ClipboardHistoryDisabledButton.elementName,
            onClick = { onCopy(selectedConverted) },
        ) {
            SnyggIcon(
                imageVector = Icons.Default.ContentCopy,
                contentDescription = null,
            )
            Spacer(modifier = Modifier.width(6.dp))
            SnyggText(text = "Copy ${selectedStyle.displayName}")
        }
        Text(
            text = stringRes(R.string.akshar__stylish__insert_action),
            color = LocalContentColor.current.copy(alpha = 0.7f),
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TranslationSection(
    sourceText: String,
    isSensitiveField: Boolean,
    isIncognitoSession: Boolean,
    onInsert: (String) -> Unit,
    onCopy: (String) -> Unit,
) {
    val engine = AksharTranslationRegistry.defaultEngine
    val isPrivacyBlocked = isSensitiveField || isIncognitoSession
    var direction by remember { mutableStateOf(TranslationDirection.AUTO) }
    var lastResult by remember { mutableStateOf<TranslationResult?>(null) }

    // Clear any prior translation immediately if user focuses a password/PIN field or toggles Incognito.
    LaunchedEffect(isPrivacyBlocked) {
        if (isPrivacyBlocked) {
            lastResult = null
        }
    }

    // Edition isolation badge (Strict Offline vs Full)
    SnyggBox(
        elementName = FlorisImeUi.ClipboardItem.elementName,
        attributes = mapOf("type" to "text"),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            text = if (BuildConfig.IS_OFFLINE_EDITION) {
                stringRes(R.string.akshar__translate__offline_badge)
            } else {
                stringRes(R.string.akshar__translate__full_badge)
            },
            color = LocalContentColor.current,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
        )
    }

    if (isPrivacyBlocked) {
        SnyggBox(
            elementName = FlorisImeUi.ClipboardItem.elementName,
            attributes = mapOf("type" to "text"),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SnyggIcon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                )
                SnyggText(text = stringRes(R.string.akshar__translate__privacy_blocked))
            }
        }
        return
    }

    // Direction selector chips
    SnyggRow(
        modifier = Modifier
            .fillMaxWidth()
            .florisHorizontalScroll(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val dirLabels = listOf(
            TranslationDirection.AUTO to stringRes(R.string.akshar__translate__direction_auto),
            TranslationDirection.NEPALI_TO_ENGLISH to stringRes(R.string.akshar__translate__direction_ne_en),
            TranslationDirection.ENGLISH_TO_NEPALI to stringRes(R.string.akshar__translate__direction_en_ne),
        )
        for ((dir, label) in dirLabels) {
            SnyggChip(
                elementName = FlorisImeUi.ClipboardFilterChip.elementName,
                attributes = mapOf("state" to if (direction == dir) "active" else "inactive"),
                onClick = { direction = dir },
                text = label,
            )
        }
    }

    // Explicit manual Tap-to-Translate action bar (NEVER auto-sends keystrokes)
    if (sourceText.isBlank()) {
        SnyggBox(
            elementName = FlorisImeUi.ClipboardItem.elementName,
            attributes = mapOf("type" to "text"),
            modifier = Modifier.fillMaxWidth(),
        ) {
            SnyggText(
                modifier = Modifier.padding(8.dp),
                text = stringRes(R.string.akshar__translate__empty_hint),
            )
        }
    } else {
        SnyggBox(
            elementName = FlorisImeUi.ClipboardItem.elementName,
            attributes = mapOf("type" to "text"),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = sourceText.take(160),
                    color = LocalContentColor.current,
                    fontSize = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                SnyggRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SnyggButton(
                        elementName = FlorisImeUi.ClipboardHistoryDisabledButton.elementName,
                        onClick = {
                            lastResult = engine.translateOnDemand(
                                TranslationRequest(
                                    text = sourceText,
                                    direction = direction,
                                    isSensitiveField = isSensitiveField,
                                    isIncognitoSession = isIncognitoSession,
                                )
                            )
                        },
                    ) {
                        SnyggIcon(
                            imageVector = Icons.Default.Translate,
                            contentDescription = null,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        SnyggText(text = stringRes(R.string.akshar__translate__tap_button))
                    }
                }
                Text(
                    text = stringRes(R.string.akshar__translate__tap_notice),
                    color = LocalContentColor.current.copy(alpha = 0.68f),
                    fontSize = 10.sp,
                )
            }
        }
    }

    // Explicit translation result display (only populated after user taps Translate or a phrase chip)
    val result = lastResult
    if (result != null) {
        SnyggBox(
            elementName = FlorisImeUi.ClipboardItem.elementName,
            attributes = mapOf("type" to "text"),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                when (result.matchType) {
                    TranslationMatchType.BLOCKED_PRIVACY -> {
                        SnyggText(text = stringRes(R.string.akshar__translate__privacy_blocked))
                    }
                    TranslationMatchType.NOT_FOUND -> {
                        SnyggText(
                            text = stringRes(
                                R.string.akshar__translate__not_found,
                                "query" to result.sourceText.take(40),
                            ),
                        )
                    }
                    else -> {
                        Text(
                            text = "${result.sourceText} ->",
                            color = LocalContentColor.current.copy(alpha = 0.7f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = result.translatedText,
                            color = LocalContentColor.current,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        SnyggRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SnyggButton(
                                elementName = FlorisImeUi.ClipboardHistoryDisabledButton.elementName,
                                onClick = { onInsert(result.translatedText) },
                            ) {
                                SnyggText(text = stringRes(R.string.akshar__translate__insert_button))
                            }
                            SnyggButton(
                                elementName = FlorisImeUi.ClipboardHistoryDisabledButton.elementName,
                                onClick = { onCopy(result.translatedText) },
                            ) {
                                SnyggIcon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = null,
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                SnyggText(text = stringRes(R.string.akshar__translate__copy_button))
                            }
                        }
                        if (result.alternatives.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                for (alt in result.alternatives) {
                                    SnyggChip(
                                        elementName = FlorisImeUi.ClipboardFilterChip.elementName,
                                        onClick = { onInsert(alt) },
                                        text = alt,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Quick everyday phrases (explicit tap-to-translate)
    Text(
        modifier = Modifier.padding(top = 2.dp),
        text = stringRes(R.string.akshar__translate__quick_phrases),
        color = LocalContentColor.current.copy(alpha = 0.75f),
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
    )
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (phrase in QuickTranslatePhrases) {
            SnyggChip(
                elementName = FlorisImeUi.ClipboardFilterChip.elementName,
                onClick = {
                    lastResult = engine.translateOnDemand(
                        TranslationRequest(
                            text = phrase,
                            direction = TranslationDirection.AUTO,
                            isSensitiveField = isSensitiveField,
                            isIncognitoSession = isIncognitoSession,
                        )
                    )
                },
                text = phrase,
            )
        }
    }
}

@Composable
private fun UtilityInsertCard(
    label: String,
    value: String,
    palette: UtilitiesPalette,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val cardA11y = "$label: $value"
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = palette.surface,
        contentColor = palette.onSurface,
        border = BorderStroke(1.dp, palette.cardBorder),
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = cardA11y
            role = Role.Button
        },
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = label,
                color = palette.muted,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                color = palette.onSurface,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NepaliStickersSection(
    sourceText: String,
    isPrivacyBlocked: Boolean,
    palette: UtilitiesPalette,
    onSendSticker: (id: String, text: String, subtitle: String, style: NepaliStickerStyle) -> Unit,
) {
    var selectedCategory by remember { mutableStateOf(NepaliStickerCategory.GREETINGS) }
    var selectedStyle by remember { mutableStateOf(NepaliStickerStyle.CRIMSON_FESTIVE) }
    val stickers = remember(selectedCategory) { NepaliStickerPacks.stickersForCategory(selectedCategory) }
    val normalizedCustom = remember(sourceText) { NepaliStickerPacks.normalizeStickerText(sourceText) }
    val previewText = if (!isPrivacyBlocked && normalizedCustom.isNotEmpty()) {
        normalizedCustom
    } else {
        NepaliStickerPacks.DEFAULT_CUSTOM_SAMPLE
    }

    // Offline provenance badge
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.subtleAccentSurface,
        border = BorderStroke(1.dp, palette.cardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = stringRes(R.string.akshar__stickers__badge),
            color = palette.accent,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }

    // Custom offline text-to-sticker card
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.cardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringRes(R.string.akshar__stickers__custom_title),
                color = palette.muted,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
            if (isPrivacyBlocked) {
                Text(
                    text = stringRes(R.string.akshar__stickers__privacy_blocked),
                    color = palette.muted,
                    fontSize = 11.sp,
                )
            } else {
                // Live preview swatch matching selected sticker style
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(selectedStyle.bgTopArgb),
                    border = BorderStroke(2.dp, Color(selectedStyle.borderArgb)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = previewText,
                        color = Color(selectedStyle.textArgb),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    )
                }
                if (normalizedCustom.isEmpty()) {
                    Text(
                        text = stringRes(R.string.akshar__stickers__custom_hint),
                        color = palette.muted,
                        fontSize = 11.sp,
                    )
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for (style in NepaliStickerStyle.entries) {
                        val isSelected = selectedStyle == style
                        Surface(
                            onClick = { selectedStyle = style },
                            shape = CircleShape,
                            color = Color(style.bgTopArgb),
                            border = BorderStroke(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) palette.accent else Color(style.borderArgb),
                            ),
                        ) {
                            Text(
                                text = style.labelEn,
                                color = Color(style.textArgb),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
                SnyggButton(
                    elementName = FlorisImeUi.ClipboardHistoryDisabledButton.elementName,
                    onClick = {
                        onSendSticker(NepaliStickerPacks.CUSTOM_STICKER_ID, previewText, "", selectedStyle)
                    },
                ) {
                    SnyggText(text = stringRes(R.string.akshar__stickers__send_custom))
                }
            }
        }
    }

    // Curated Nepali cultural sticker packs
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (cat in NepaliStickerCategory.entries) {
            val isSelected = selectedCategory == cat
            Surface(
                onClick = { selectedCategory = cat },
                shape = CircleShape,
                color = if (isSelected) palette.accent else palette.surface,
                contentColor = if (isSelected) palette.onAccent else palette.onSurface,
                border = if (isSelected) null else BorderStroke(1.dp, palette.cardBorder),
            ) {
                Text(
                    text = "${cat.labelNe} / ${cat.labelEn}",
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                )
            }
        }
    }

    Text(
        text = stringRes(R.string.akshar__stickers__tap_to_send),
        color = palette.muted,
        fontSize = 11.sp,
        modifier = Modifier.padding(horizontal = 2.dp),
    )

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (item in stickers) {
            val itemStyle = item.defaultStyle
            Surface(
                onClick = { onSendSticker(item.id, item.text, item.subtitle, itemStyle) },
                shape = RoundedCornerShape(16.dp),
                color = Color(itemStyle.bgTopArgb),
                border = BorderStroke(1.5.dp, Color(itemStyle.borderArgb)),
                modifier = Modifier.semantics(mergeDescendants = true) {
                    contentDescription = "${item.text} ${item.subtitle}"
                    role = Role.Button
                },
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = item.text,
                        color = Color(itemStyle.textArgb),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                    )
                    Text(
                        text = item.subtitle,
                        color = Color(itemStyle.subtitleArgb),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private fun currentLocalEpochDay(): Long {
    val nowMs = System.currentTimeMillis()
    val localMs = nowMs + TimeZone.getDefault().getOffset(nowMs)
    return Math.floorDiv(localMs, 86_400_000L)
}
