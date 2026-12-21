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

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.patrickgold.florisboard.R
import dev.patrickgold.florisboard.clipboardManager
import dev.patrickgold.florisboard.editorInstance
import dev.patrickgold.florisboard.ime.editor.EditorInstance
import dev.patrickgold.florisboard.ime.smartbar.SelectionActionsPolicy
import dev.patrickgold.florisboard.ime.text.key.KeyVariation
import dev.patrickgold.florisboard.ime.theme.FlorisImeUi
import dev.patrickgold.florisboard.keyboardManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.florisboard.lib.android.showShortToast
import org.florisboard.lib.compose.florisVerticalScroll
import org.florisboard.lib.compose.stringRes
import org.florisboard.lib.snygg.ui.SnyggButton
import org.florisboard.lib.snygg.ui.SnyggText

/**
 * Outcome of one offline sticker send attempt.
 */
enum class StickerSendOutcome {
    SENT,
    PRIVACY_BLOCKED,
    UNSUPPORTED_APP,
    RENDER_FAILED;

    /** User-facing feedback string for this outcome, or `null` when no toast is needed. */
    val feedbackRes: Int?
        get() = when (this) {
            SENT -> null
            PRIVACY_BLOCKED -> R.string.akshar__stickers__privacy_blocked
            UNSUPPORTED_APP -> R.string.akshar__stickers__unsupported_app
            RENDER_FAILED -> R.string.akshar__stickers__send_failed
        }
}

/**
 * Shared, 100% offline sticker send pipeline used by the Emoji / Media panel Stickers tab and the
 * Smartbar Selection Actions bar.
 *
 * 1. Refuses immediately in password / PIN / sensitive / Incognito editors.
 * 2. Checks that the host editor accepts PNG images **before** rendering anything.
 * 3. Renders the sticker PNG off the main thread ([Dispatchers.IO]) via [NepaliStickerRenderer].
 * 4. Commits it on the main thread through `commitContent`.
 */
object NepaliStickerSender {
    suspend fun send(
        context: Context,
        editorInstance: EditorInstance,
        stickerId: String,
        text: String,
        subtitle: String,
        style: NepaliStickerStyle,
        isPrivacyBlocked: Boolean,
    ): StickerSendOutcome {
        if (isPrivacyBlocked) return StickerSendOutcome.PRIVACY_BLOCKED
        if (!editorInstance.acceptsImageStickers()) return StickerSendOutcome.UNSUPPORTED_APP
        val uri = withContext(Dispatchers.IO) {
            runCatching {
                NepaliStickerRenderer.renderToContentUri(
                    context = context,
                    stickerId = stickerId,
                    rawText = text,
                    subtitle = subtitle,
                    style = style,
                )
            }.getOrNull()
        } ?: return StickerSendOutcome.RENDER_FAILED
        val sent = withContext(Dispatchers.Main.immediate) {
            runCatching {
                editorInstance.commitStickerContent(
                    uri = uri,
                    mimeType = NepaliStickerPacks.STICKER_MIME_TYPE,
                    description = text,
                )
            }.getOrDefault(false)
        }
        return if (sent) StickerSendOutcome.SENT else StickerSendOutcome.UNSUPPORTED_APP
    }

    /** Sends a sticker and shows a short toast for any outcome other than [StickerSendOutcome.SENT]. */
    suspend fun sendWithFeedback(
        context: Context,
        editorInstance: EditorInstance,
        stickerId: String,
        text: String,
        subtitle: String,
        style: NepaliStickerStyle,
        isPrivacyBlocked: Boolean,
    ): StickerSendOutcome {
        val outcome = send(context, editorInstance, stickerId, text, subtitle, style, isPrivacyBlocked)
        val res = outcome.feedbackRes
        if (res != null) {
            runCatching { context.showShortToast(context.getString(res)) }
        }
        return outcome
    }
}

/**
 * Stickers tab of the Emoji / Media panel: curated original Nepali sticker packs plus quick
 * offline text-to-sticker creation, one tap away from the Smartbar Emoji button.
 */
@Composable
fun NepaliStickersPanel(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val keyboardManager by context.keyboardManager()
    val editorInstance by context.editorInstance()
    val clipboardManager by context.clipboardManager()
    val scope = rememberCoroutineScope()

    val primaryClip by clipboardManager.primaryClipFlow.collectAsState()
    val activeContent by editorInstance.activeContentFlow.collectAsState()
    val activeInfo by editorInstance.activeInfoFlow.collectAsState()
    val activeState by keyboardManager.activeState.collectAsState()

    val isPasswordField = remember(activeInfo, activeState.keyVariation) {
        activeState.keyVariation == KeyVariation.PASSWORD ||
            SelectionActionsPolicy.isPasswordVariation(activeInfo.inputAttributes.variation)
    }
    val isPrivacyBlocked = isPasswordField || activeState.isIncognitoMode ||
        activeInfo.imeOptions.flagNoPersonalizedLearning

    // Safe custom sticker text: selected text, composing text, or a non-sensitive clipboard text.
    val safeSourceText = remember(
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

    Column(
        modifier = modifier
            .fillMaxWidth()
            .florisVerticalScroll()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        NepaliStickersSection(
            sourceText = safeSourceText,
            isPrivacyBlocked = isPrivacyBlocked,
            palette = palette,
            onSendSticker = { id, text, subtitle, style ->
                scope.launch {
                    NepaliStickerSender.sendWithFeedback(
                        context = context,
                        editorInstance = editorInstance,
                        stickerId = id,
                        text = text,
                        subtitle = subtitle,
                        style = style,
                        isPrivacyBlocked = isPrivacyBlocked,
                    )
                }
            },
        )
        Spacer(modifier = Modifier.height(4.dp))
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

