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

data class InkPoint(val x: Float, val y: Float, val timestampMs: Long)

data class InkStroke(val points: List<InkPoint>)

enum class HandwritingLanguage(val label: String) {
    NEPALI("नेपाली"),
    ENGLISH("English"),
}

interface HandwritingRecognizer {
    val engineName: String

    suspend fun recognize(
        strokes: List<InkStroke>,
        language: HandwritingLanguage,
        maxCandidates: Int = 6,
    ): List<String>

    fun close()
}
