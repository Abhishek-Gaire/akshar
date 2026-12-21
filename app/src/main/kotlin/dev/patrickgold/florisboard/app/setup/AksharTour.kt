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
import dev.patrickgold.florisboard.R

/**
 * Optional shortcut destination shown on a Quick Guide tour step.
 */
enum class TourAction {
    OPEN_THEMES,
    OPEN_LAYOUTS,
}

/**
 * Single step in the graphical Quick Guide tour.
 */
data class AksharTourStep(
    val id: String,
    val target: TourTarget,
    @StringRes val titleRes: Int,
    @StringRes val bodyRes: Int,
    val showsPanel: Boolean = false,
    val action: TourAction? = null,
)

/**
 * Ordered catalog of all Quick Guide tour steps.
 */
object AksharTourSteps {
    val ALL: List<AksharTourStep> = listOf(
        AksharTourStep(
            id = "keyboard",
            target = TourTarget.WHOLE_KEYBOARD,
            titleRes = R.string.akshar__tour__keyboard__title,
            bodyRes = R.string.akshar__tour__keyboard__body,
        ),
        AksharTourStep(
            id = "flag",
            target = TourTarget.FLAG,
            titleRes = R.string.akshar__tour__flag__title,
            bodyRes = R.string.akshar__tour__flag__body,
            action = TourAction.OPEN_LAYOUTS,
        ),
        AksharTourStep(
            id = "calendar",
            target = TourTarget.CALENDAR,
            titleRes = R.string.akshar__tour__calendar__title,
            bodyRes = R.string.akshar__tour__calendar__body,
        ),
        AksharTourStep(
            id = "wakyansa",
            target = TourTarget.PANEL_WAKYANSA,
            titleRes = R.string.akshar__tour__wakyansa__title,
            bodyRes = R.string.akshar__tour__wakyansa__body,
            showsPanel = true,
        ),
        AksharTourStep(
            id = "long_press_enter",
            target = TourTarget.ENTER,
            titleRes = R.string.akshar__tour__long_press_enter__title,
            bodyRes = R.string.akshar__tour__long_press_enter__body,
        ),
        AksharTourStep(
            id = "themes",
            target = TourTarget.THEME,
            titleRes = R.string.akshar__tour__themes__title,
            bodyRes = R.string.akshar__tour__themes__body,
            action = TourAction.OPEN_THEMES,
        ),
        AksharTourStep(
            id = "emoji",
            target = TourTarget.EMOJI,
            titleRes = R.string.akshar__tour__emoji__title,
            bodyRes = R.string.akshar__tour__emoji__body,
        ),
        AksharTourStep(
            id = "preeti",
            target = TourTarget.PANEL_PREETI,
            titleRes = R.string.akshar__tour__preeti__title,
            bodyRes = R.string.akshar__tour__preeti__body,
            showsPanel = true,
        ),
        AksharTourStep(
            id = "joiner",
            target = TourTarget.JOINER,
            titleRes = R.string.akshar__tour__joiner__title,
            bodyRes = R.string.akshar__tour__joiner__body,
        ),
    )
}

/**
 * Pure step-index state machine for the Quick Guide tour.
 */
class AksharTourState @JvmOverloads constructor(
    val stepCount: Int,
    initialIndex: Int = 0,
) {
    init {
        require(stepCount > 0) { "stepCount must be positive, got $stepCount" }
    }

    var index: Int = initialIndex.coerceIn(0, stepCount - 1)
        private set

    val isFirst: Boolean
        get() = index == 0

    val isLast: Boolean
        get() = index == stepCount - 1

    fun next(): Boolean {
        if (isLast) return false
        index += 1
        return true
    }

    /**
     * Moves to the previous step, or returns `false` on the first step to signal that the caller
     * should exit the tour.
     */
    fun back(): Boolean {
        if (isFirst) return false
        index -= 1
        return true
    }

    fun jumpTo(targetIndex: Int) {
        index = targetIndex.coerceIn(0, stepCount - 1)
    }
}

/**
 * Bundled theme component IDs (under `org.projectakshar.themes`) cycled during the themes tour step.
 */
fun cycleThemePreviewIds(): List<String> = listOf(
    "akshar_everest_day",
    "akshar_chandra_surya_night",
    "akshar_dhaka_topi_day",
    "akshar_himalayan_night",
)
