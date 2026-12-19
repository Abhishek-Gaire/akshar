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

package dev.patrickgold.florisboard.ime.handwriting

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class StrokeTemplateHandwritingRecognizerTest {
    private val recognizer = StrokeTemplateHandwritingRecognizer()

    private fun strokeOf(
        vararg coords: Pair<Float, Float>,
        scale: Float = 200f,
        offsetX: Float = 40f,
        offsetY: Float = 25f,
    ): InkStroke {
        val points = coords.mapIndexed { idx, (x, y) ->
            InkPoint(
                x = x * scale + offsetX,
                y = y * scale + offsetY,
                timestampMs = idx * 12L,
            )
        }
        return InkStroke(points)
    }

    private fun arcStroke(
        cx: Float,
        cy: Float,
        rx: Float,
        ry: Float,
        startDeg: Float,
        endDeg: Float,
        steps: Int = 24,
        scale: Float = 200f,
        offsetX: Float = 40f,
        offsetY: Float = 25f,
    ): InkStroke {
        val points = (0..steps).map { i ->
            val deg = startDeg + (endDeg - startDeg) * (i.toFloat() / steps)
            val rad = deg * (PI / 180.0)
            InkPoint(
                x = (cx + rx * cos(rad).toFloat()) * scale + offsetX,
                y = (cy + ry * sin(rad).toFloat()) * scale + offsetY,
                timestampMs = i * 12L,
            )
        }
        return InkStroke(points)
    }

    @Test
    fun emptyAndDegenerateStrokesAreHandledSafely() = runTest {
        assertNull(recognizer.normalizeStrokes(emptyList()))
        assertNull(recognizer.normalizeStrokes(listOf(InkStroke(emptyList()))))

        assertTrue(recognizer.recognize(emptyList(), HandwritingLanguage.NEPALI).isEmpty())
        assertTrue(recognizer.recognize(listOf(InkStroke(emptyList())), HandwritingLanguage.ENGLISH).isEmpty())

        val singleDot = listOf(InkStroke(listOf(InkPoint(100f, 100f, 0L))))
        val normalizedDot = recognizer.normalizeStrokes(singleDot)
        assertNotNull(normalizedDot)
        assertEquals(StrokeTemplateHandwritingRecognizer.RESAMPLE_COUNT, normalizedDot.points.size)
        assertTrue(normalizedDot.points.all { !it.x.isNaN() && !it.y.isNaN() })

        assertTrue(recognizer.recognize(singleDot, HandwritingLanguage.NEPALI, maxCandidates = 0).isEmpty())
    }

    @Test
    fun strokeNormalizationResamplesBoundsAndDetectsShirorekha() {
        val kaWithShirorekha = listOf(
            strokeOf(0.50f to 0.18f, 0.50f to 0.90f),
            strokeOf(
                0.48f to 0.45f, 0.22f to 0.40f, 0.18f to 0.58f,
                0.45f to 0.58f, 0.76f to 0.44f, 0.84f to 0.60f, 0.70f to 0.78f,
            ),
            strokeOf(0.12f to 0.16f, 0.88f to 0.16f),
        )
        val normalizedKa = recognizer.normalizeStrokes(kaWithShirorekha)
        assertNotNull(normalizedKa)
        assertEquals(StrokeTemplateHandwritingRecognizer.RESAMPLE_COUNT, normalizedKa.points.size)
        assertEquals(3, normalizedKa.strokeCount)
        assertTrue(normalizedKa.hasShirorekha, "Expected Devanagari shirorekha bar to be detected")
        assertTrue(
            normalizedKa.points.all { it.x in -0.01f..1.01f && it.y in -0.01f..1.01f },
            "All normalized points should stay within unit bounding space",
        )

        val danda = listOf(strokeOf(0.50f to 0.08f, 0.50f to 0.94f))
        val normalizedDanda = recognizer.normalizeStrokes(danda)
        assertNotNull(normalizedDanda)
        assertFalse(normalizedDanda.hasShirorekha, "Single vertical stroke must not be flagged as shirorekha")
        assertTrue(normalizedDanda.aspectRatio < 0.2f, "Vertical danda should have narrow aspect ratio")
    }

    @Test
    fun nepaliDigitsAndDandaRecognizedInTopCandidates() = runTest {
        // Nepali zero ० (drawn starting at 0 deg, both clockwise and counter-clockwise)
        val zeroCw = listOf(arcStroke(0.50f, 0.50f, 0.35f, 0.42f, 0f, 360f))
        val zeroCwResults = recognizer.recognize(zeroCw, HandwritingLanguage.NEPALI)
        assertTrue("०" in zeroCwResults.take(3), "Expected ० in top 3, got $zeroCwResults")

        val zeroCcw = listOf(arcStroke(0.50f, 0.50f, 0.38f, 0.40f, 360f, 0f))
        val zeroCcwResults = recognizer.recognize(zeroCcw, HandwritingLanguage.NEPALI)
        assertTrue("०" in zeroCcwResults.take(3), "Expected ० (CCW) in top 3, got $zeroCcwResults")

        // Nepali one १
        val oneNepali = listOf(
            strokeOf(
                0.34f to 0.25f, 0.26f to 0.16f, 0.44f to 0.12f,
                0.56f to 0.30f, 0.62f to 0.62f, 0.65f to 0.88f,
            ),
        )
        val oneResults = recognizer.recognize(oneNepali, HandwritingLanguage.NEPALI)
        assertTrue("१" in oneResults.take(3), "Expected १ in top 3, got $oneResults")

        // Devanagari danda ।
        val danda = listOf(strokeOf(0.50f to 0.08f, 0.51f to 0.50f, 0.49f to 0.94f))
        val dandaResults = recognizer.recognize(danda, HandwritingLanguage.NEPALI)
        assertEquals("।", dandaResults.firstOrNull(), "Expected । as top candidate, got $dandaResults")
    }

    @Test
    fun nepaliCoreCharactersRecognizedInTopCandidates() = runTest {
        // क with shirorekha
        val ka = listOf(
            strokeOf(0.50f to 0.18f, 0.50f to 0.90f),
            strokeOf(
                0.48f to 0.45f, 0.22f to 0.40f, 0.18f to 0.58f,
                0.45f to 0.58f, 0.76f to 0.44f, 0.84f to 0.60f, 0.70f to 0.78f,
            ),
            strokeOf(0.12f to 0.16f, 0.88f to 0.16f),
        )
        val kaResults = recognizer.recognize(ka, HandwritingLanguage.NEPALI)
        assertTrue("क" in kaResults.take(3), "Expected क in top 3, got $kaResults")

        // क without shirorekha
        val kaNoShiro = ka.take(2)
        val kaNoShiroResults = recognizer.recognize(kaNoShiro, HandwritingLanguage.NEPALI)
        assertTrue("क" in kaNoShiroResults.take(3), "Expected क (without shirorekha) in top 3, got $kaNoShiroResults")

        // म
        val ma = listOf(
            strokeOf(0.28f to 0.18f, 0.28f to 0.64f, 0.18f to 0.58f, 0.34f to 0.52f, 0.74f to 0.52f),
            strokeOf(0.74f to 0.18f, 0.74f to 0.90f),
            strokeOf(0.10f to 0.16f, 0.88f to 0.16f),
        )
        val maResults = recognizer.recognize(ma, HandwritingLanguage.NEPALI)
        assertTrue("म" in maResults.take(3), "Expected म in top 3, got $maResults")

        // अ
        val vowelA = listOf(
            strokeOf(
                0.18f to 0.26f, 0.44f to 0.22f, 0.48f to 0.38f, 0.30f to 0.50f,
                0.52f to 0.64f, 0.44f to 0.84f, 0.18f to 0.78f,
            ),
            strokeOf(0.46f to 0.52f, 0.76f to 0.52f),
            strokeOf(0.76f to 0.18f, 0.76f to 0.92f),
            strokeOf(0.10f to 0.16f, 0.90f to 0.16f),
        )
        val aResults = recognizer.recognize(vowelA, HandwritingLanguage.NEPALI)
        assertTrue("अ" in aResults.take(3), "Expected अ in top 3, got $aResults")
    }

    @Test
    fun englishLettersAndDigitsRecognizedInTopCandidates() = runTest {
        val letterO = listOf(arcStroke(0.50f, 0.50f, 0.40f, 0.40f, 0f, 360f))
        val oResults = recognizer.recognize(letterO, HandwritingLanguage.ENGLISH)
        assertTrue("O" in oResults.take(3), "Expected O in top 3, got $oResults")

        val letterL = listOf(strokeOf(0.20f to 0.12f, 0.20f to 0.88f, 0.82f to 0.88f))
        val lResults = recognizer.recognize(letterL, HandwritingLanguage.ENGLISH)
        assertTrue("L" in lResults.take(3), "Expected L in top 3, got $lResults")

        val letterC = listOf(arcStroke(0.55f, 0.50f, 0.35f, 0.40f, -40f, -320f))
        val cResults = recognizer.recognize(letterC, HandwritingLanguage.ENGLISH)
        assertTrue("C" in cResults.take(3), "Expected C in top 3, got $cResults")

        val digit1 = listOf(strokeOf(0.50f to 0.10f, 0.50f to 0.92f))
        val oneResults = recognizer.recognize(digit1, HandwritingLanguage.ENGLISH)
        assertTrue("1" in oneResults.take(3), "Expected 1 in top 3, got $oneResults")

        val digit7 = listOf(strokeOf(0.18f to 0.14f, 0.82f to 0.14f, 0.36f to 0.90f))
        val sevenResults = recognizer.recognize(digit7, HandwritingLanguage.ENGLISH)
        assertTrue("7" in sevenResults.take(3), "Expected 7 in top 3, got $sevenResults")
    }

    @Test
    fun resultsAreDistinctAndRespectMaxCandidates() = runTest {
        val letterL = listOf(strokeOf(0.20f to 0.12f, 0.20f to 0.88f, 0.82f to 0.88f))
        val results = recognizer.recognize(letterL, HandwritingLanguage.ENGLISH, maxCandidates = 4)
        assertEquals(4, results.size)
        assertEquals(results.distinct(), results, "Recognized candidates must be deduplicated")
    }
}
