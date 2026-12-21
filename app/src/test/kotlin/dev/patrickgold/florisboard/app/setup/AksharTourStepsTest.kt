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

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AksharTourStepsTest {

    private fun resolveAppDir(): File {
        val candidates = listOf(File("."), File("app"))
        return candidates.firstOrNull {
            File(it, "src/main/assets/ime/theme/org.projectakshar.themes/extension.json").isFile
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
    fun `tour steps cover the 9 expected ids in order with distinct titles and bodies`() {
        val steps = AksharTourSteps.ALL
        val expectedIds = listOf(
            "keyboard",
            "flag",
            "calendar",
            "wakyansa",
            "long_press_enter",
            "themes",
            "emoji",
            "preeti",
            "joiner",
        )
        assertEquals(expectedIds, steps.map { it.id })
        assertEquals(steps.size, steps.map { it.titleRes }.distinct().size)
        assertEquals(steps.size, steps.map { it.bodyRes }.distinct().size)
        assertEquals(
            steps.size * 2,
            (steps.map { it.titleRes } + steps.map { it.bodyRes }).distinct().size,
        )
    }

    @Test
    fun `tour steps configure panel targets and actions accurately`() {
        val byId = AksharTourSteps.ALL.associateBy { it.id }

        assertEquals(TourTarget.WHOLE_KEYBOARD, byId.getValue("keyboard").target)
        assertEquals(TourTarget.FLAG, byId.getValue("flag").target)
        assertEquals(TourTarget.CALENDAR, byId.getValue("calendar").target)
        assertEquals(TourTarget.PANEL_WAKYANSA, byId.getValue("wakyansa").target)
        assertEquals(TourTarget.ENTER, byId.getValue("long_press_enter").target)
        assertEquals(TourTarget.THEME, byId.getValue("themes").target)
        assertEquals(TourTarget.EMOJI, byId.getValue("emoji").target)
        assertEquals(TourTarget.PANEL_PREETI, byId.getValue("preeti").target)
        assertEquals(TourTarget.JOINER, byId.getValue("joiner").target)

        assertTrue(byId.getValue("wakyansa").showsPanel)
        assertTrue(byId.getValue("preeti").showsPanel)
        val panelIds = AksharTourSteps.ALL.filter { it.showsPanel }.map { it.id }.toSet()
        assertEquals(setOf("wakyansa", "preeti"), panelIds)

        assertEquals(TourAction.OPEN_THEMES, byId.getValue("themes").action)
        assertEquals(TourAction.OPEN_LAYOUTS, byId.getValue("flag").action)
        for (step in AksharTourSteps.ALL) {
            if (step.id != "themes" && step.id != "flag") {
                assertNull(step.action, "Unexpected action on step ${step.id}")
            }
        }
    }

    @Test
    fun `resolveSelectedPanelTabIndex selects matching panel target and defaults to date tab`() {
        assertEquals(0, resolveSelectedPanelTabIndex(null))
        assertEquals(1, resolveSelectedPanelTabIndex(TourTarget.PANEL_WAKYANSA))
        assertEquals(2, resolveSelectedPanelTabIndex(TourTarget.PANEL_PREETI))
        assertEquals(0, resolveSelectedPanelTabIndex(TourTarget.CALENDAR))
        assertEquals(0, resolveSelectedPanelTabIndex(TourTarget.WHOLE_KEYBOARD))
    }

    @Test
    fun `AksharTourState tracks index boundaries and signals exit on back from first`() {
        val state = AksharTourState(9)
        assertEquals(0, state.index)
        assertTrue(state.isFirst)
        assertFalse(state.isLast)

        assertFalse(state.back(), "back() on first step must return false to request exit")
        assertEquals(0, state.index)

        for (expected in 1..8) {
            assertTrue(state.next(), "next() should advance to step $expected")
            assertEquals(expected, state.index)
            assertFalse(state.isFirst)
            assertEquals(expected == 8, state.isLast)
        }

        assertTrue(state.isLast)
        assertFalse(state.next(), "next() on last step must return false")
        assertEquals(8, state.index)

        assertTrue(state.back(), "back() from last step must return true")
        assertEquals(7, state.index)
        assertFalse(state.isLast)

        state.jumpTo(3)
        assertEquals(3, state.index)
        state.jumpTo(-10)
        assertEquals(0, state.index)
        state.jumpTo(99)
        assertEquals(8, state.index)

        val single = AksharTourState(1)
        assertTrue(single.isFirst)
        assertTrue(single.isLast)
        assertFalse(single.back())
        assertFalse(single.next())

        assertFailsWith<IllegalArgumentException> { AksharTourState(0) }
    }

    @Test
    fun `cycleThemePreviewIds all exist in bundled Akshar themes manifest`() {
        val previewIds = cycleThemePreviewIds()
        assertEquals(
            listOf(
                "akshar_everest_day",
                "akshar_chandra_surya_night",
                "akshar_dhaka_topi_day",
                "akshar_himalayan_night",
            ),
            previewIds,
        )

        val appDir = resolveAppDir()
        val themeDir = File(appDir, "src/main/assets/ime/theme/org.projectakshar.themes")
        val manifest = Json.parseToJsonElement(File(themeDir, "extension.json").readText(Charsets.UTF_8)).jsonObject
        val bundledIds = manifest["themes"]!!.jsonArray
            .map { it.jsonObject["id"]!!.jsonPrimitive.content }
            .toSet()

        for (id in previewIds) {
            assertTrue(id in bundledIds, "Preview theme id '$id' missing from org.projectakshar.themes/extension.json")
            assertTrue(
                File(themeDir, "stylesheets/$id.json").isFile,
                "Stylesheet missing for preview theme '$id'",
            )
        }
    }

    @Test
    fun `every tour step and chrome string exists in both default and Nepali strings resources`() {
        val appDir = resolveAppDir()
        val enStrings = parseStringResources(File(appDir, "src/main/res/values/strings.xml"))
        val neStrings = parseStringResources(File(appDir, "src/main/res/values-ne/strings.xml"))

        val requiredNames = buildList {
            for (step in AksharTourSteps.ALL) {
                add("akshar__tour__${step.id}__title")
                add("akshar__tour__${step.id}__body")
            }
            add("akshar__tour__next")
            add("akshar__tour__back")
            add("akshar__tour__finish")
            add("akshar__tour__step_of")
            add("akshar__tour__open_themes")
            add("akshar__tour__open_layouts")
            add("akshar__guide__title")
            add("akshar__guide__skip_btn")
        }

        for (name in requiredNames) {
            val en = assertNotNull(enStrings[name], "Missing default string '$name'")
            val ne = assertNotNull(neStrings[name], "Missing Nepali string '$name'")
            assertTrue(en.isNotBlank(), "Blank default string '$name'")
            assertTrue(ne.isNotBlank(), "Blank Nepali string '$name'")
            assertFalse(en.contains('\u2014'), "Default string '$name' must not contain an em dash")
            assertFalse(ne.contains('\u2014'), "Nepali string '$name' must not contain an em dash")
        }

        val enStepOf = enStrings.getValue("akshar__tour__step_of")
        val neStepOf = neStrings.getValue("akshar__tour__step_of")
        assertTrue(enStepOf.contains("%1\$d") && enStepOf.contains("%2\$d"))
        assertTrue(neStepOf.contains("%1\$d") && neStepOf.contains("%2\$d"))

        val removedGuideNames = listOf(
            "akshar__guide__hero_title",
            "akshar__guide__hero_subtitle",
            "akshar__guide__flag_switch__title",
            "akshar__guide__flag_switch__summary",
            "akshar__guide__shift_enter__title",
            "akshar__guide__shift_enter__summary",
            "akshar__guide__zwj_zwnj__title",
            "akshar__guide__zwj_zwnj__summary",
            "akshar__guide__bs_date__title",
            "akshar__guide__bs_date__summary",
            "akshar__guide__snippets__title",
            "akshar__guide__snippets__summary",
            "akshar__guide__emoji__title",
            "akshar__guide__emoji__summary",
            "akshar__guide__toolbar__title",
            "akshar__guide__toolbar__summary",
            "akshar__guide__manage_layouts_btn",
            "akshar__guide__height_settings_btn",
            "akshar__guide__done_btn",
        )
        for (name in removedGuideNames) {
            assertFalse(name in enStrings, "Unused string '$name' must be removed from values/strings.xml")
            assertFalse(name in neStrings, "Unused string '$name' must be removed from values-ne/strings.xml")
        }
    }
}
