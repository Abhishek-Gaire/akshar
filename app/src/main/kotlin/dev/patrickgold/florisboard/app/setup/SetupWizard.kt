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

enum class SetupWizardStep {
    CHOOSE_LANGUAGE,
    ENABLE_IME,
    SELECT_IME,
    NOTIFICATIONS,
    CHOOSE_LAYOUTS,
    CUSTOMIZE_APPEARANCE,
}

object SetupWizard {
    /** Quick one-tap height presets offered on the onboarding Theme & Keyboard Height screen. */
    val ONBOARDING_HEIGHT_PRESET_PERCENTS: List<Int> = listOf(85, 100, 115, 130)

    fun steps(requiresNotificationPermission: Boolean): List<SetupWizardStep> = buildList {
        add(SetupWizardStep.CHOOSE_LANGUAGE)
        add(SetupWizardStep.ENABLE_IME)
        add(SetupWizardStep.SELECT_IME)
        if (requiresNotificationPermission) {
            add(SetupWizardStep.NOTIFICATIONS)
        }
        add(SetupWizardStep.CHOOSE_LAYOUTS)
        add(SetupWizardStep.CUSTOMIZE_APPEARANCE)
    }

    fun resolveInitialStep(
        hasChosenLanguage: Boolean,
        isImeEnabled: Boolean,
        isImeSelected: Boolean,
        requiresNotificationPermission: Boolean,
        notificationPermissionState: NotificationPermissionState,
        hasConfirmedLayouts: Boolean,
    ): SetupWizardStep = when {
        !hasChosenLanguage -> SetupWizardStep.CHOOSE_LANGUAGE
        !isImeEnabled -> SetupWizardStep.ENABLE_IME
        !isImeSelected -> SetupWizardStep.SELECT_IME
        requiresNotificationPermission && notificationPermissionState == NotificationPermissionState.NOT_SET -> {
            SetupWizardStep.NOTIFICATIONS
        }
        !hasConfirmedLayouts -> SetupWizardStep.CHOOSE_LAYOUTS
        else -> SetupWizardStep.CUSTOMIZE_APPEARANCE
    }

    fun nextStep(
        steps: List<SetupWizardStep>,
        current: SetupWizardStep,
    ): SetupWizardStep? {
        val index = steps.indexOf(current)
        if (index < 0 || index >= steps.lastIndex) return null
        return steps[index + 1]
    }

    fun previousStep(
        steps: List<SetupWizardStep>,
        current: SetupWizardStep,
    ): SetupWizardStep? {
        val index = steps.indexOf(current)
        if (index <= 0) return null
        return steps[index - 1]
    }

    fun progress(
        steps: List<SetupWizardStep>,
        current: SetupWizardStep,
    ): Pair<Int, Int> {
        val total = steps.size.coerceAtLeast(1)
        val index = steps.indexOf(current).coerceAtLeast(0)
        return (index + 1) to total
    }

    fun canContinueDirectly(
        step: SetupWizardStep,
        isImeEnabled: Boolean,
        isImeSelected: Boolean,
        notificationPermissionState: NotificationPermissionState,
    ): Boolean = when (step) {
        SetupWizardStep.CHOOSE_LANGUAGE -> true
        SetupWizardStep.ENABLE_IME -> isImeEnabled
        SetupWizardStep.SELECT_IME -> isImeSelected
        SetupWizardStep.NOTIFICATIONS -> notificationPermissionState != NotificationPermissionState.NOT_SET
        SetupWizardStep.CHOOSE_LAYOUTS -> true
        SetupWizardStep.CUSTOMIZE_APPEARANCE -> true
    }

    fun fromNameOrDefault(
        name: String,
        steps: List<SetupWizardStep>,
        fallback: SetupWizardStep,
    ): SetupWizardStep {
        val parsed = SetupWizardStep.entries.firstOrNull { it.name == name }
        return if (parsed != null && parsed in steps) parsed else fallback
    }
}
