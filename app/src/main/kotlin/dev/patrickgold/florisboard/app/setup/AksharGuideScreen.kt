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

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EmojiFlags
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.SentimentSatisfiedAlt
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.patrickgold.florisboard.R
import dev.patrickgold.florisboard.app.LocalNavController
import dev.patrickgold.florisboard.app.Routes
import dev.patrickgold.florisboard.lib.compose.FlorisScreen
import org.florisboard.lib.compose.FlorisCanvasIcon
import org.florisboard.lib.compose.stringRes

internal data class AksharGuideTopic(
    val id: String,
    val badge: String,
    @StringRes val titleRes: Int,
    @StringRes val summaryRes: Int,
)

internal object AksharGuideTopics {
    val ALL: List<AksharGuideTopic> = listOf(
        AksharGuideTopic(
            id = "flag_switch",
            badge = "🇳🇵 / 🇺🇸→🇳🇵",
            titleRes = R.string.akshar__guide__flag_switch__title,
            summaryRes = R.string.akshar__guide__flag_switch__summary,
        ),
        AksharGuideTopic(
            id = "shift_enter",
            badge = "Hold ↵",
            titleRes = R.string.akshar__guide__shift_enter__title,
            summaryRes = R.string.akshar__guide__shift_enter__summary,
        ),
        AksharGuideTopic(
            id = "zwj_zwnj",
            badge = "▸|◂ · ◂|▸",
            titleRes = R.string.akshar__guide__zwj_zwnj__title,
            summaryRes = R.string.akshar__guide__zwj_zwnj__summary,
        ),
        AksharGuideTopic(
            id = "bs_date",
            badge = "BS · AD",
            titleRes = R.string.akshar__guide__bs_date__title,
            summaryRes = R.string.akshar__guide__bs_date__summary,
        ),
        AksharGuideTopic(
            id = "preformatted_snippets",
            badge = "Snippets",
            titleRes = R.string.akshar__guide__snippets__title,
            summaryRes = R.string.akshar__guide__snippets__summary,
        ),
        AksharGuideTopic(
            id = "emoji_search",
            badge = "😊 Emoji",
            titleRes = R.string.akshar__guide__emoji__title,
            summaryRes = R.string.akshar__guide__emoji__summary,
        ),
        AksharGuideTopic(
            id = "toolbar_tools",
            badge = "··· Tools",
            titleRes = R.string.akshar__guide__toolbar__title,
            summaryRes = R.string.akshar__guide__toolbar__summary,
        ),
    )

    fun iconFor(id: String): ImageVector = when (id) {
        "flag_switch" -> Icons.Default.EmojiFlags
        "shift_enter" -> Icons.AutoMirrored.Filled.KeyboardReturn
        "zwj_zwnj" -> Icons.AutoMirrored.Filled.CompareArrows
        "bs_date" -> Icons.Default.CalendarMonth
        "preformatted_snippets" -> Icons.AutoMirrored.Outlined.LibraryBooks
        "emoji_search" -> Icons.Default.SentimentSatisfiedAlt
        else -> Icons.Default.MoreHoriz
    }
}

@Composable
fun AksharGuideScreen(fromSetup: Boolean = false) = FlorisScreen {
    title = stringRes(R.string.akshar__guide__title)
    navigationIconVisible = !fromSetup
    previewFieldVisible = true

    val navController = LocalNavController.current

    fun openHome() {
        navController.navigate(Routes.Settings.Home) {
            popUpTo(Routes.Settings.QuickGuide(fromSetup = fromSetup)) {
                inclusive = true
            }
        }
    }

    if (fromSetup) {
        actions {
            TextButton(onClick = { openHome() }) {
                Text(text = stringRes(R.string.akshar__guide__skip_btn))
            }
        }
    }

    content {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FlorisCanvasIcon(
                        modifier = Modifier.requiredSize(44.dp),
                        iconId = R.mipmap.floris_app_icon,
                        contentDescription = stringRes(R.string.about__app_icon_content_description),
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringRes(R.string.akshar__guide__hero_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringRes(R.string.akshar__guide__hero_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f),
                        )
                    }
                }
            }

            for (topic in AksharGuideTopics.ALL) {
                GuideTopicCard(topic = topic)
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (fromSetup) {
                            openHome()
                        }
                        navController.navigate(Routes.Settings.Localization)
                    },
                ) {
                    Text(text = stringRes(R.string.akshar__guide__manage_layouts_btn))
                }
                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (fromSetup) {
                            openHome()
                        }
                        navController.navigate(Routes.Settings.Keyboard)
                    },
                ) {
                    Text(text = stringRes(R.string.akshar__guide__height_settings_btn))
                }
            }

            if (fromSetup) {
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { openHome() },
                ) {
                    Text(text = stringRes(R.string.akshar__guide__done_btn))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun GuideTopicCard(topic: AksharGuideTopic) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = AksharGuideTopics.iconFor(topic.id),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(8.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringRes(topic.titleRes),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                    ) {
                        Text(
                            text = topic.badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringRes(topic.summaryRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
