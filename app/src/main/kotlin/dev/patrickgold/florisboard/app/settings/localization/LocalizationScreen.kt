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

package dev.patrickgold.florisboard.app.settings.localization

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.patrickgold.florisboard.R
import dev.patrickgold.florisboard.app.LocalNavController
import dev.patrickgold.florisboard.app.Routes
import dev.patrickgold.florisboard.app.enumDisplayEntriesOf
import dev.patrickgold.florisboard.ime.core.AksharDefaultSubtypes
import dev.patrickgold.florisboard.ime.core.AksharSubtypeDisplay
import dev.patrickgold.florisboard.ime.core.DisplayLanguageNamesIn
import dev.patrickgold.florisboard.ime.core.Subtype
import dev.patrickgold.florisboard.ime.keyboard.LayoutType
import dev.patrickgold.florisboard.keyboardManager
import dev.patrickgold.florisboard.lib.compose.FlorisScreen
import dev.patrickgold.florisboard.subtypeManager
import dev.patrickgold.jetpref.datastore.model.collectAsState
import dev.patrickgold.jetpref.datastore.ui.ListPreference
import dev.patrickgold.jetpref.datastore.ui.Preference
import dev.patrickgold.jetpref.datastore.ui.PreferenceGroup
import dev.patrickgold.jetpref.datastore.ui.SwitchPreference
import dev.patrickgold.jetpref.material.ui.JetPrefAlertDialog
import kotlinx.serialization.json.Json
import org.florisboard.lib.android.showShortToastSync
import org.florisboard.lib.compose.FlorisInfoCard
import org.florisboard.lib.compose.FlorisWarningCard
import org.florisboard.lib.compose.stringRes

internal val SubtypeSaver = Saver<MutableState<Subtype?>, String>(
    save = {
        Json.encodeToString<Subtype?>(it.value)
    },
    restore = {
        mutableStateOf(Json.decodeFromString(it))
    },
)

private data class AksharLayoutCardSpec(
    val preset: Subtype,
    val titleRes: Int,
    val descriptionRes: Int,
    val previewKeys: List<String>,
    val shiftPreviewKeys: List<String>? = null,
    val fullNormalRows: List<List<String>>? = null,
    val fullShiftRows: List<List<String>>? = null,
    val badgeRes: Int? = null,
)

private val UNICODE_PHONETIC_NORMAL_ROWS: List<List<String>> = listOf(
    listOf("ट", "◌ौ", "◌े", "र", "त", "य", "◌ु", "◌ि", "◌ो", "प", "इ"),
    listOf("◌ा", "स", "द", "उ", "ग", "ह", "ज", "क", "ल", "ए", "ॐ"),
    listOf("⇧", "ष", "ड", "च", "व", "ब", "न", "म", "◌्", "⌫"),
)

private val UNICODE_PHONETIC_SHIFT_ROWS: List<List<String>> = listOf(
    listOf("ठ", "औ", "◌ै", "◌ृ", "थ", "ञ", "◌ू", "◌ी", "ओ", "फ", "ई"),
    listOf("आ", "श", "ध", "ऊ", "घ", "अ", "झ", "ख", "॥", "ऐ", "◌ः"),
    listOf("⇧", "ऋ", "ढ", "छ", "◌ँ", "भ", "ण", "◌ं", "ङ", "⌫"),
)

private val AKSHAR_LAYOUT_CARD_SPECS: List<AksharLayoutCardSpec> = listOf(
    AksharLayoutCardSpec(
        preset = AksharDefaultSubtypes.TRADITIONAL_BAKAMAN,
        titleRes = R.string.akshar__localization__layout_bakaman__title,
        descriptionRes = R.string.akshar__localization__layout_bakaman__desc,
        previewKeys = listOf("ब", "क", "म", "ा", "न"),
    ),
    AksharLayoutCardSpec(
        preset = AksharDefaultSubtypes.ROMANIZED_NEPALI,
        titleRes = R.string.akshar__localization__layout_romanized__title,
        descriptionRes = R.string.akshar__localization__layout_romanized__desc,
        previewKeys = listOf("hamro", "→", "हाम्रो"),
    ),
    AksharLayoutCardSpec(
        preset = AksharDefaultSubtypes.UNICODE_PHONETIC,
        titleRes = R.string.akshar__localization__layout_unicode_phonetic__title,
        descriptionRes = R.string.akshar__localization__layout_unicode_phonetic__desc,
        previewKeys = listOf("ट", "◌ौ", "◌े", "र", "त", "य"),
        shiftPreviewKeys = listOf("ठ", "औ", "◌ै", "◌ृ", "थ", "ञ"),
        fullNormalRows = UNICODE_PHONETIC_NORMAL_ROWS,
        fullShiftRows = UNICODE_PHONETIC_SHIFT_ROWS,
        badgeRes = R.string.akshar__localization__community_requested_badge,
    ),
    AksharLayoutCardSpec(
        preset = AksharDefaultSubtypes.DIRECT_NEPALI_ALPHABET,
        titleRes = R.string.akshar__localization__layout_alphabet__title,
        descriptionRes = R.string.akshar__localization__layout_alphabet__desc,
        previewKeys = listOf("अ", "आ", "इ", "ई", "उ"),
    ),
    AksharLayoutCardSpec(
        preset = AksharDefaultSubtypes.PREETI_HALF_SHIFT,
        titleRes = R.string.akshar__localization__layout_preeti__title,
        descriptionRes = R.string.akshar__localization__layout_preeti__desc,
        previewKeys = listOf("क्", "ख्", "ग्", "ब", "क"),
    ),
    AksharLayoutCardSpec(
        preset = AksharDefaultSubtypes.ENGLISH_QWERTY,
        titleRes = R.string.akshar__localization__layout_english__title,
        descriptionRes = R.string.akshar__localization__layout_english__desc,
        previewKeys = listOf("Q", "W", "E", "R", "T", "Y"),
    ),
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LocalizationScreen() = FlorisScreen {
    title = stringRes(R.string.settings__localization__title)
    previewFieldVisible = true
    iconSpaceReserved = false

    val navController = LocalNavController.current
    val context = LocalContext.current
    val keyboardManager by context.keyboardManager()
    val subtypeManager by context.subtypeManager()
    var chosenSubtypeToDelete: Subtype? by rememberSaveable(saver = SubtypeSaver) { mutableStateOf(null) }

    floatingActionButton {
        ExtendedFloatingActionButton(
            icon = {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = stringRes(R.string.settings__localization__subtype_add_title),
                )
            },
            text = {
                Text(
                    text = stringRes(R.string.settings__localization__subtype_add_title),
                )
            },
            shape = FloatingActionButtonDefaults.extendedFabShape,
            onClick = { navController.navigate(Routes.Settings.SubtypeAdd) },
        )
    }

    content {
        val subtypes by subtypeManager.subtypesFlow.collectAsState()

        PreferenceGroup(title = stringRes(R.string.akshar__localization__layouts_group__title)) {
            FlorisInfoCard(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                text = stringRes(R.string.akshar__localization__unicode_note),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (spec in AKSHAR_LAYOUT_CARD_SPECS) {
                    val isEnabled = subtypeManager.isPresetEnabled(spec.preset, subtypes)
                    AksharLayoutPreviewCard(
                        spec = spec,
                        isEnabled = isEnabled,
                        onToggle = { desired ->
                            val ok = subtypeManager.setPresetEnabled(spec.preset, desired)
                            if (!ok) {
                                context.showShortToastSync(R.string.akshar__localization__cannot_disable_last_layout)
                            }
                        },
                    )
                }
            }
        }

        ListPreference(
            prefs.localization.displayLanguageNamesIn,
            title = stringRes(R.string.settings__localization__display_language_names_in__label),
            entries = enumDisplayEntriesOf(DisplayLanguageNamesIn::class),
        )
        SwitchPreference(
            prefs.localization.displayKeyboardLabelsInSubtypeLanguage,
            title = stringRes(R.string.settings__localization__display_keyboard_labels_in_subtype_language),
        )
        SwitchPreference(
            prefs.localization.preetiIkarReorder,
            title = stringRes(R.string.settings__localization__preeti_ikar_reorder__label),
            summary = stringRes(R.string.settings__localization__preeti_ikar_reorder__summary),
        )
        Preference(
            title = stringRes(R.string.settings__localization__language_pack_title),
            summary = stringRes(R.string.settings__localization__language_pack_summary),
            onClick = {
                navController.navigate(Routes.Settings.LanguagePackManager(LanguagePackManagerScreenAction.MANAGE))
            },
        )
        PreferenceGroup(title = stringRes(R.string.settings__localization__group_subtypes__label)) {
            if (subtypes.isEmpty()) {
                FlorisWarningCard(
                    modifier = Modifier.padding(all = 8.dp),
                    text = stringRes(R.string.settings__localization__subtype_no_subtypes_configured_warning),
                )
            } else {
                val currencySets by keyboardManager.resources.currencySets.collectAsState()
                val layouts by keyboardManager.resources.layouts.collectAsState()
                for (subtype in subtypes) {
                    val cMeta = layouts[LayoutType.CHARACTERS]?.get(subtype.layoutMap.characters)
                    val sMeta = layouts[LayoutType.SYMBOLS]?.get(subtype.layoutMap.symbols)
                    val currMeta = currencySets[subtype.currencySet]
                    val summary = stringRes(
                        id = R.string.settings__localization__subtype_summary,
                        "characters_name" to (cMeta?.label ?: "null"),
                        "symbols_name" to (sMeta?.label ?: "null"),
                        "currency_set_name" to (currMeta?.label ?: "null"),
                    )
                    Preference(
                        title = AksharSubtypeDisplay.pickerDisplayName(subtype),
                        summary = summary,
                        modifier = Modifier.combinedClickable(
                            onClick = {
                                navController.navigate(
                                    Routes.Settings.SubtypeEdit(subtype.id)
                                )
                            },
                            onLongClick = {
                                chosenSubtypeToDelete = subtype
                            },
                        )
                    )
                }
            }
            Preference(
                title = stringRes(R.string.akshar__localization__restore_defaults__label),
                summary = stringRes(R.string.akshar__localization__restore_defaults__summary),
                onClick = {
                    subtypeManager.addSubtypesIfMissing(AksharDefaultSubtypes.ALL)
                    context.showShortToastSync(R.string.akshar__localization__restore_defaults__toast)
                },
            )
            Spacer(modifier = Modifier.height(72.dp))
        }
    }

    DeleteSubtypeConfirmationDialog(
        subtypeToDelete = chosenSubtypeToDelete,
        onDismiss = {
            chosenSubtypeToDelete = null
        },
        onConfirm = {
            chosenSubtypeToDelete?.let { subtypeManager.removeSubtype(subtypeToRemove = it) }
            chosenSubtypeToDelete = null
        }
    )
}

@Composable
private fun AksharLayoutPreviewCard(
    spec: AksharLayoutCardSpec,
    isEnabled: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    var showShift by remember { mutableStateOf(false) }
    var expandedFullPreview by remember { mutableStateOf(false) }

    val cardShape = RoundedCornerShape(14.dp)
    val borderColor = if (isEnabled) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }
    val containerColor = if (isEnabled) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.18f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
    }
    val flagBadge = remember(spec.preset) { AksharSubtypeDisplay.flagBadge(spec.preset) }
    val activeMiniKeys = if (showShift && spec.shiftPreviewKeys != null) {
        spec.shiftPreviewKeys
    } else {
        spec.previewKeys
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(width = if (isEnabled) 1.5.dp else 1.dp, color = borderColor, shape = cardShape),
        shape = cardShape,
        color = containerColor,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = flagBadge,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = stringRes(spec.titleRes),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (spec.badgeRes != null) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                text = stringRes(spec.badgeRes),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                    Text(
                        text = stringRes(spec.descriptionRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = isEnabled,
                    onCheckedChange = onToggle,
                )
            }

            // Keycap preview strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (keyLabel in activeMiniKeys) {
                    KeycapPreviewChip(label = keyLabel)
                }
            }

            if (spec.shiftPreviewKeys != null || (spec.fullNormalRows != null && spec.fullShiftRows != null)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (spec.shiftPreviewKeys != null) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LayerTogglePill(
                                label = stringRes(R.string.akshar__localization__preview_normal),
                                selected = !showShift,
                                onClick = { showShift = false },
                            )
                            LayerTogglePill(
                                label = stringRes(R.string.akshar__localization__preview_shift),
                                selected = showShift,
                                onClick = { showShift = true },
                            )
                        }
                    }
                    if (spec.fullNormalRows != null && spec.fullShiftRows != null) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { expandedFullPreview = !expandedFullPreview }
                                .padding(vertical = 2.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringRes(
                                    if (expandedFullPreview) {
                                        R.string.akshar__localization__preview_hide_full
                                    } else {
                                        R.string.akshar__localization__preview_show_full
                                    }
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Icon(
                                modifier = Modifier.size(18.dp),
                                imageVector = if (expandedFullPreview) {
                                    Icons.Default.KeyboardArrowUp
                                } else {
                                    Icons.Default.KeyboardArrowDown
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            if (spec.fullNormalRows != null && spec.fullShiftRows != null) {
                AnimatedVisibility(visible = expandedFullPreview) {
                    val rows = if (showShift) spec.fullShiftRows else spec.fullNormalRows
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        for (row in rows) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                for (keyCap in row) {
                                    val isActionKey = keyCap == "⇧" || keyCap == "⌫"
                                    Box(
                                        modifier = Modifier
                                            .weight(if (isActionKey) 1.35f else 1f)
                                            .height(28.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(
                                                if (isActionKey && keyCap == "⇧" && showShift) {
                                                    MaterialTheme.colorScheme.primaryContainer
                                                } else if (isActionKey) {
                                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                                } else {
                                                    MaterialTheme.colorScheme.surface
                                                }
                                            )
                                            .clickable(enabled = keyCap == "⇧") {
                                                showShift = !showShift
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = keyCap,
                                            fontSize = 11.sp,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            color = if (isActionKey && keyCap == "⇧" && showShift) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KeycapPreviewChip(label: String) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun LayerTogglePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

@Composable
fun DeleteSubtypeConfirmationDialog(
    subtypeToDelete: Subtype?,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    subtypeToDelete?.let {
        JetPrefAlertDialog(
            title = stringRes(R.string.settings__localization__subtype_delete_confirmation_title),
            confirmLabel = stringRes(R.string.action__yes),
            dismissLabel = stringRes(R.string.action__no),
            onDismiss = onDismiss,
            onConfirm = onConfirm,
        ) {
            Text(stringRes(R.string.settings__localization__subtype_delete_confirmation_warning))
        }
    }
}
