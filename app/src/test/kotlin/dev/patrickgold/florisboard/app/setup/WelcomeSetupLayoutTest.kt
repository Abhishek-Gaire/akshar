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
    fun `welcome illustration shows only when viewport is at least 340dp wide and 600dp tall`() {
        // 320dp x 568dp phone after app bar and system insets (~432dp available)
        assertFalse(shouldShowWelcomeIllustration(availableWidthDp = 320f, availableHeightDp = 432f))
        // Narrow tall phone (below 340dp width)
        assertFalse(shouldShowWelcomeIllustration(availableWidthDp = 320f, availableHeightDp = 640f))
        // Wide enough but shorter than 600dp
        assertFalse(shouldShowWelcomeIllustration(availableWidthDp = 360f, availableHeightDp = 599f))
        // Landscape phone viewport
        assertFalse(shouldShowWelcomeIllustration(availableWidthDp = 800f, availableHeightDp = 260f))

        // Exact threshold and standard portrait phones
        assertTrue(shouldShowWelcomeIllustration(availableWidthDp = 340f, availableHeightDp = 600f))
        assertTrue(shouldShowWelcomeIllustration(availableWidthDp = 393f, availableHeightDp = 715f))
    }

    @Test
    fun `stepsLayoutHeightDp preserves active step minimum on compact and large-font viewports`() {
        assertTrue(
            WELCOME_MIN_ACTIVE_STEP_HEIGHT_DP >= 300f,
            "Active step minimum must fit compact layout checklist cards and Continue button",
        )

        // 568dp viewport with 300dp measured hero, 5 steps, 1.3x font scale
        val compactLargeFont = stepsLayoutHeightDp(
            viewportDp = 568f,
            heroDp = 300f,
            stepCount = 5,
            fontScale = 1.3f,
        )
        val chrome13 = 5 * WELCOME_STEP_HEADER_HEIGHT_DP * 1.3f + WELCOME_FOOTER_HEIGHT_DP * 1.3f
        assertTrue(
            compactLargeFont - chrome13 >= WELCOME_MIN_ACTIVE_STEP_HEIGHT_DP,
            "Expected active step room >= $WELCOME_MIN_ACTIVE_STEP_HEIGHT_DP, got ${compactLargeFont - chrome13}",
        )

        // Even at 1.5x and 2.0x font scale or when measured hero exceeds viewport height
        for (scale in listOf(1.5f, 2.0f)) {
            val height = stepsLayoutHeightDp(
                viewportDp = 432f,
                heroDp = 460f,
                stepCount = 5,
                fontScale = scale,
            )
            val chrome = 5 * WELCOME_STEP_HEADER_HEIGHT_DP * scale + WELCOME_FOOTER_HEIGHT_DP * scale
            assertTrue(
                height - chrome >= WELCOME_MIN_ACTIVE_STEP_HEIGHT_DP,
                "Scale $scale left only ${height - chrome}dp for active step",
            )
        }

        // Monotonic scaling across step count and font scale; sub-1.0 font scale never shrinks minimums
        val fourStepDefault = stepsLayoutHeightDp(viewportDp = 568f, heroDp = 300f, stepCount = 4, fontScale = 1.0f)
        val fiveStepDefault = stepsLayoutHeightDp(viewportDp = 568f, heroDp = 300f, stepCount = 5, fontScale = 1.0f)
        val fiveStepSmallFont = stepsLayoutHeightDp(viewportDp = 568f, heroDp = 300f, stepCount = 5, fontScale = 0.85f)
        assertTrue(fiveStepDefault > fourStepDefault)
        assertTrue(compactLargeFont > fiveStepDefault)
        assertEquals(fiveStepDefault, fiveStepSmallFont, 0.001f)
    }

    @Test
    fun `stepsLayoutHeightDp equals remaining viewport height when everything fits`() {
        // Tall viewport where remaining height exceeds stepsMinHeightDp for 5 steps
        val tallFiveSteps = stepsLayoutHeightDp(
            viewportDp = 1100f,
            heroDp = 280f,
            stepCount = 5,
            fontScale = 1.0f,
        )
        assertEquals(1100f - 280f, tallFiveSteps, 0.001f)

        // Roomy viewport for 4 steps (Android < 13)
        val roomyFourSteps = stepsLayoutHeightDp(
            viewportDp = 900f,
            heroDp = 220f,
            stepCount = 4,
            fontScale = 1.0f,
        )
        assertEquals(900f - 220f, roomyFourSteps, 0.001f)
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
