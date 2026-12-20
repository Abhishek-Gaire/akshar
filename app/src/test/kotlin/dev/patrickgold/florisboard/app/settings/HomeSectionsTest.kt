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

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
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
import dev.patrickgold.florisboard.R
import dev.patrickgold.florisboard.app.Routes
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class HomeSectionsTest {

    private fun resolveAppDir(): File {
        val candidates = listOf(File("."), File("app"))
        return candidates.firstOrNull {
            File(it, "src/main/res/values/strings.xml").isFile
        } ?: error("Could not locate app module directory from ${File(".").absolutePath}")
    }

    private fun parseStringResources(file: File): Map<String, String> {
        assertTrue(file.isFile, "Missing strings.xml at ${file.path}")
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = document.getElementsByTagName("string")
        val result = LinkedHashMap<String, String>(nodes.length)
        for (i in 0 until nodes.length) {
            val element = nodes.item(i) as? Element ?: continue
            val name = element.getAttribute("name").orEmpty()
            if (name.isNotBlank()) {
                result[name] = element.textContent.orEmpty()
            }
        }
        return result
    }

    @Test
    fun `sections have the four expected titles in order`() {
        assertEquals(
            listOf(
                R.string.akshar__home__section_typing,
                R.string.akshar__home__section_look,
                R.string.akshar__home__section_extras,
                R.string.akshar__home__section_app,
            ),
            HomeSections.ALL.map { it.titleRes },
        )
    }

    @Test
    fun `entries match expected keys and grouping across all four sections`() {
        val groupedKeys = HomeSections.ALL.map { section -> section.entries.map { it.key } }
        assertEquals(
            listOf(
                listOf("localization", "keyboard", "typing", "gestures"),
                listOf("theme", "smartbar"),
                listOf("clipboard", "media", "extensions"),
                listOf("other", "about"),
            ),
            groupedKeys,
        )

        val allEntries = HomeSections.ALL.flatMap { it.entries }
        assertEquals(11, allEntries.size)
        assertEquals(11, allEntries.map { it.key }.distinct().size)
        assertEquals(11, allEntries.map { it.titleRes }.distinct().size)
        assertEquals(11, allEntries.map { it.summaryRes }.distinct().size)
    }

    @Test
    fun `union of routes equals the 11 settings routes previously on HomeScreen`() {
        val allEntries = HomeSections.ALL.flatMap { it.entries }
        val expectedRoutes = setOf<Any>(
            Routes.Settings.Localization,
            Routes.Settings.Theme,
            Routes.Settings.Keyboard,
            Routes.Settings.Smartbar,
            Routes.Settings.Typing,
            Routes.Settings.Gestures,
            Routes.Settings.Clipboard,
            Routes.Settings.Media,
            Routes.Ext.Home,
            Routes.Settings.Other,
            Routes.Settings.About,
        )

        val actualRoutes = allEntries.map { it.route }
        assertEquals(expectedRoutes.size, actualRoutes.size)
        assertEquals(expectedRoutes, actualRoutes.toSet())
        assertFalse(
            Routes.Settings.QuickGuide(fromSetup = false) in actualRoutes,
            "QuickGuide should be launched from the preview tour button, not inside a settings section",
        )
    }

    @Test
    fun `each entry preserves its existing icon, title, summary and route`() {
        val byKey = HomeSections.ALL.flatMap { it.entries }.associateBy { it.key }

        assertEquals(
            HomeEntry(
                key = "localization",
                icon = Icons.Default.Language,
                titleRes = R.string.settings__localization__title,
                summaryRes = R.string.akshar__home__localization__summary,
                route = Routes.Settings.Localization,
            ),
            byKey.getValue("localization"),
        )
        assertEquals(
            HomeEntry(
                key = "keyboard",
                icon = Icons.Outlined.Keyboard,
                titleRes = R.string.settings__keyboard__title,
                summaryRes = R.string.akshar__home__keyboard__summary,
                route = Routes.Settings.Keyboard,
            ),
            byKey.getValue("keyboard"),
        )
        assertEquals(
            HomeEntry(
                key = "typing",
                icon = Icons.Default.Spellcheck,
                titleRes = R.string.settings__typing__title,
                summaryRes = R.string.akshar__home__typing__summary,
                route = Routes.Settings.Typing,
            ),
            byKey.getValue("typing"),
        )
        assertEquals(
            HomeEntry(
                key = "gestures",
                icon = Icons.Default.Gesture,
                titleRes = R.string.settings__gestures__title,
                summaryRes = R.string.akshar__home__gestures__summary,
                route = Routes.Settings.Gestures,
            ),
            byKey.getValue("gestures"),
        )
        assertEquals(
            HomeEntry(
                key = "theme",
                icon = Icons.Outlined.Palette,
                titleRes = R.string.settings__theme__title,
                summaryRes = R.string.akshar__home__theme__summary,
                route = Routes.Settings.Theme,
            ),
            byKey.getValue("theme"),
        )
        assertEquals(
            HomeEntry(
                key = "smartbar",
                icon = Icons.Default.SmartButton,
                titleRes = R.string.settings__smartbar__title,
                summaryRes = R.string.akshar__home__smartbar__summary,
                route = Routes.Settings.Smartbar,
            ),
            byKey.getValue("smartbar"),
        )
        assertEquals(
            HomeEntry(
                key = "clipboard",
                icon = Icons.AutoMirrored.Outlined.Assignment,
                titleRes = R.string.settings__clipboard__title,
                summaryRes = R.string.akshar__home__clipboard__summary,
                route = Routes.Settings.Clipboard,
            ),
            byKey.getValue("clipboard"),
        )
        assertEquals(
            HomeEntry(
                key = "media",
                icon = Icons.Default.SentimentSatisfiedAlt,
                titleRes = R.string.settings__media__title,
                summaryRes = R.string.akshar__home__media__summary,
                route = Routes.Settings.Media,
            ),
            byKey.getValue("media"),
        )
        assertEquals(
            HomeEntry(
                key = "extensions",
                icon = Icons.Default.Extension,
                titleRes = R.string.ext__home__title,
                summaryRes = R.string.akshar__home__extensions__summary,
                route = Routes.Ext.Home,
            ),
            byKey.getValue("extensions"),
        )
        assertEquals(
            HomeEntry(
                key = "other",
                icon = Icons.Outlined.Build,
                titleRes = R.string.settings__other__title,
                summaryRes = R.string.akshar__home__other__summary,
                route = Routes.Settings.Other,
            ),
            byKey.getValue("other"),
        )
        assertEquals(
            HomeEntry(
                key = "about",
                icon = Icons.Outlined.Info,
                titleRes = R.string.about__title,
                summaryRes = R.string.akshar__home__about__summary,
                route = Routes.Settings.About,
            ),
            byKey.getValue("about"),
        )
    }

    @Test
    fun `resolveHomeImeStatus prioritizes enabled over selected and reports ready when both hold`() {
        assertEquals(HomeImeStatus.NOT_ENABLED, resolveHomeImeStatus(isEnabled = false, isSelected = false))
        assertEquals(HomeImeStatus.NOT_ENABLED, resolveHomeImeStatus(isEnabled = false, isSelected = true))
        assertEquals(HomeImeStatus.NOT_SELECTED, resolveHomeImeStatus(isEnabled = true, isSelected = false))
        assertEquals(HomeImeStatus.READY, resolveHomeImeStatus(isEnabled = true, isSelected = true))
    }

    @Test
    fun `home strings exist in default and Nepali resources without em dashes`() {
        val appDir = resolveAppDir()
        val enStrings = parseStringResources(File(appDir, "src/main/res/values/strings.xml"))
        val neStrings = parseStringResources(File(appDir, "src/main/res/values-ne/strings.xml"))

        val requiredNames = buildList {
            add("akshar__home__section_typing")
            add("akshar__home__section_look")
            add("akshar__home__section_extras")
            add("akshar__home__section_app")
            add("akshar__home__status_ready")
            add("akshar__home__take_tour")
            add("akshar__welcome__tagline")
            add("settings__home__title")
            add("settings__home__ime_not_enabled")
            add("settings__home__ime_not_selected")
            for (entry in HomeSections.ALL.flatMap { it.entries }) {
                add("akshar__home__${entry.key}__summary")
            }
        }

        for (name in requiredNames) {
            val en = assertNotNull(enStrings[name], "Missing default string '$name'")
            val ne = assertNotNull(neStrings[name], "Missing Nepali string '$name'")
            assertTrue(en.isNotBlank(), "Blank default string '$name'")
            assertTrue(ne.isNotBlank(), "Blank Nepali string '$name'")
            assertFalse(en.contains('\u2014'), "Default string '$name' must not contain an em dash")
            assertFalse(ne.contains('\u2014'), "Nepali string '$name' must not contain an em dash")
        }
    }

    @Test
    fun `HomeScreen removes legacy 0_4 beta comment block and wires hero, preview tour and sections`() {
        val appDir = resolveAppDir()
        val source = File(
            appDir,
            "src/main/kotlin/dev/patrickgold/florisboard/app/settings/HomeScreen.kt",
        ).readText(Charsets.UTF_8)

        assertFalse(source.contains("0.4 alpha"), "Legacy 0.4 beta comment block must be deleted")
        assertFalse(
            source.contains("homeIsBetaToolboxCollapsed"),
            "Unused homeIsBetaToolboxCollapsed state must be removed",
        )
        assertFalse(source.contains("FlorisErrorCard"), "Legacy FlorisErrorCard should be replaced by hero status chip")
        assertFalse(
            source.contains("FlorisWarningCard"),
            "Legacy FlorisWarningCard should be replaced by hero status chip",
        )

        assertTrue(source.contains("AksharHero("))
        assertTrue(source.contains("ThemedIllustration"))
        assertTrue(source.contains("AksharKeyboardIllustration("))
        assertTrue(source.contains("FilledTonalButton("))
        assertTrue(source.contains("ElevatedCard("))
        assertTrue(source.contains("Routes.Settings.QuickGuide(fromSetup = false)"))
        assertTrue(source.contains("foregroundOnly = true"))
        assertTrue(source.contains("previewFieldVisible = true"))
    }
}
