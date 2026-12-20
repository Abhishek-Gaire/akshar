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

import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class WelcomeSetupLayoutTest {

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
    fun `hero title matches bilingual Akshar brand contract`() {
        assertEquals("अक्षर Akshar", AKSHAR_HERO_TITLE)
    }

    @Test
    fun `welcome illustration hides on compact heights and large font scales`() {
        // 320dp x 568dp phone after app bar and system insets (~432dp available)
        assertFalse(shouldShowWelcomeIllustration(availableHeightDp = 432f, fontScale = 1.3f))
        assertFalse(shouldShowWelcomeIllustration(availableHeightDp = 432f, fontScale = 1.0f))
        // Landscape phone viewport
        assertFalse(shouldShowWelcomeIllustration(availableHeightDp = 260f, fontScale = 1.0f))
        // Mid-height viewport with elevated accessibility font scale
        assertFalse(shouldShowWelcomeIllustration(availableHeightDp = 600f, fontScale = 1.3f))

        // Standard and tall portrait viewports
        assertTrue(shouldShowWelcomeIllustration(availableHeightDp = 604f, fontScale = 1.0f))
        assertTrue(shouldShowWelcomeIllustration(availableHeightDp = 720f, fontScale = 1.3f))
    }

    @Test
    fun `welcome minimum layout height protects active step space and scales cleanly`() {
        val compactLargeFont = welcomeMinLayoutHeightDp(showIllustration = false, stepCount = 5, fontScale = 1.3f)
        val compactDefaultFont = welcomeMinLayoutHeightDp(showIllustration = false, stepCount = 5, fontScale = 1.0f)
        val fiveStepWithArt = welcomeMinLayoutHeightDp(showIllustration = true, stepCount = 5, fontScale = 1.0f)
        val fourStepWithArt = welcomeMinLayoutHeightDp(showIllustration = true, stepCount = 4, fontScale = 1.0f)

        assertTrue(compactLargeFont > 432f, "Small 568dp phone at 1.3x must enable vertical scrolling")
        assertTrue(compactLargeFont > compactDefaultFont)
        assertTrue(fiveStepWithArt > compactDefaultFont)
        assertTrue(fiveStepWithArt > fourStepWithArt)
        assertTrue(fiveStepWithArt <= 800f, "Tall phones should fit without outer scrolling")
    }

    @Test
    fun `welcome tagline string exists in default and Nepali strings without em dashes`() {
        val appDir = resolveAppDir()
        val enStrings = parseStringResources(File(appDir, "src/main/res/values/strings.xml"))
        val neStrings = parseStringResources(File(appDir, "src/main/res/values-ne/strings.xml"))

        val enTagline = assertNotNull(enStrings["akshar__welcome__tagline"], "Missing default akshar__welcome__tagline")
        val neTagline = assertNotNull(neStrings["akshar__welcome__tagline"], "Missing Nepali akshar__welcome__tagline")

        assertEquals("Type Nepali your way. Offline and private.", enTagline)
        assertEquals("आफ्नै तरिकाले नेपाली लेख्नुहोस्। अफलाइन र सुरक्षित।", neTagline)
        assertFalse(enTagline.contains('\u2014'), "Default tagline must not contain an em dash")
        assertFalse(neTagline.contains('\u2014'), "Nepali tagline must not contain an em dash")
    }
}
