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

package dev.patrickgold.florisboard.app.settings

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.SentimentSatisfiedAlt
import androidx.compose.material.icons.filled.SmartButton
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.ui.graphics.vector.ImageVector
import dev.patrickgold.florisboard.R
import dev.patrickgold.florisboard.app.Routes

/**
 * Single navigation row rendered inside a Settings Home section card.
 */
data class HomeEntry(
    val key: String,
    val icon: ImageVector,
    @StringRes val titleRes: Int,
    @StringRes val summaryRes: Int,
    val route: Any,
)

/**
 * Named group of related [HomeEntry] items displayed together as one card on Settings Home.
 */
data class HomeSection(
    @StringRes val titleRes: Int,
    val entries: List<HomeEntry>,
)

/**
 * IME readiness status shown in the Settings Home hero card.
 */
internal enum class HomeImeStatus {
    READY,
    NOT_ENABLED,
    NOT_SELECTED,
}

/**
 * Resolves the Settings Home IME readiness state, prioritizing system enablement before selection.
 */
internal fun resolveHomeImeStatus(
    isEnabled: Boolean,
    isSelected: Boolean,
): HomeImeStatus = when {
    !isEnabled -> HomeImeStatus.NOT_ENABLED
    !isSelected -> HomeImeStatus.NOT_SELECTED
    else -> HomeImeStatus.READY
}

/**
 * Ordered catalog of all Settings Home sections and their entries.
 */
object HomeSections {
    val ALL: List<HomeSection> = listOf(
        HomeSection(
            titleRes = R.string.akshar__home__section_typing,
            entries = listOf(
                HomeEntry(
                    key = "localization",
                    icon = Icons.Default.Language,
                    titleRes = R.string.settings__localization__title,
                    summaryRes = R.string.akshar__home__localization__summary,
                    route = Routes.Settings.Localization,
                ),
                HomeEntry(
                    key = "keyboard",
                    icon = Icons.Outlined.Keyboard,
                    titleRes = R.string.settings__keyboard__title,
                    summaryRes = R.string.akshar__home__keyboard__summary,
                    route = Routes.Settings.Keyboard,
                ),
                HomeEntry(
                    key = "typing",
                    icon = Icons.Default.Spellcheck,
                    titleRes = R.string.settings__typing__title,
                    summaryRes = R.string.akshar__home__typing__summary,
                    route = Routes.Settings.Typing,
                ),
                HomeEntry(
                    key = "gestures",
                    icon = Icons.Default.Gesture,
                    titleRes = R.string.settings__gestures__title,
                    summaryRes = R.string.akshar__home__gestures__summary,
                    route = Routes.Settings.Gestures,
                ),
            ),
        ),
        HomeSection(
            titleRes = R.string.akshar__home__section_look,
            entries = listOf(
                HomeEntry(
                    key = "theme",
                    icon = Icons.Outlined.Palette,
                    titleRes = R.string.settings__theme__title,
                    summaryRes = R.string.akshar__home__theme__summary,
                    route = Routes.Settings.Theme,
                ),
                HomeEntry(
                    key = "smartbar",
                    icon = Icons.Default.SmartButton,
                    titleRes = R.string.settings__smartbar__title,
                    summaryRes = R.string.akshar__home__smartbar__summary,
                    route = Routes.Settings.Smartbar,
                ),
            ),
        ),
        HomeSection(
            titleRes = R.string.akshar__home__section_extras,
            entries = listOf(
                HomeEntry(
                    key = "calendar",
                    icon = Icons.Default.CalendarMonth,
                    titleRes = R.string.akshar__calendar__title,
                    summaryRes = R.string.akshar__home__calendar__summary,
                    route = Routes.Tools.Calendar,
                ),
                HomeEntry(
                    key = "clipboard",
                    icon = Icons.AutoMirrored.Outlined.Assignment,
                    titleRes = R.string.settings__clipboard__title,
                    summaryRes = R.string.akshar__home__clipboard__summary,
                    route = Routes.Settings.Clipboard,
                ),
                HomeEntry(
                    key = "media",
                    icon = Icons.Default.SentimentSatisfiedAlt,
                    titleRes = R.string.settings__media__title,
                    summaryRes = R.string.akshar__home__media__summary,
                    route = Routes.Settings.Media,
                ),
                HomeEntry(
                    key = "extensions",
                    icon = Icons.Default.Extension,
                    titleRes = R.string.ext__home__title,
                    summaryRes = R.string.akshar__home__extensions__summary,
                    route = Routes.Ext.Home,
                ),
            ),
        ),
        HomeSection(
            titleRes = R.string.akshar__home__section_app,
            entries = listOf(
                HomeEntry(
                    key = "other",
                    icon = Icons.Outlined.Build,
                    titleRes = R.string.settings__other__title,
                    summaryRes = R.string.akshar__home__other__summary,
                    route = Routes.Settings.Other,
                ),
                HomeEntry(
                    key = "about",
                    icon = Icons.Outlined.Info,
                    titleRes = R.string.about__title,
                    summaryRes = R.string.akshar__home__about__summary,
                    route = Routes.Settings.About,
                ),
            ),
        ),
    )
}
