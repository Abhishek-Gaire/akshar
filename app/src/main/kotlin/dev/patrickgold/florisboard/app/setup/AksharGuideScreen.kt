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

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.patrickgold.florisboard.R
import dev.patrickgold.florisboard.app.LocalNavController
import dev.patrickgold.florisboard.app.Routes
import dev.patrickgold.florisboard.ime.theme.AKSHAR_CORE_THEMES_EXT_ID
import dev.patrickgold.florisboard.lib.compose.FlorisScreen
import dev.patrickgold.florisboard.lib.ext.ExtensionComponentName
import kotlinx.coroutines.delay
import org.florisboard.lib.compose.stringRes
import java.util.Locale

private const val THEME_CYCLE_INTERVAL_MS = 1600L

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

    fun exitTour() {
        if (fromSetup) {
            openHome()
        } else {
            navController.popBackStack()
        }
    }

    fun handleTourAction(action: TourAction) {
        if (fromSetup) {
            openHome()
        }
        when (action) {
            TourAction.OPEN_LAYOUTS -> navController.navigate(Routes.Settings.Localization)
            TourAction.OPEN_THEMES -> navController.navigate(Routes.Settings.Theme)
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
        val steps = AksharTourSteps.ALL
        var savedIndex by rememberSaveable { mutableIntStateOf(0) }
        val tourState = remember(steps.size) {
            AksharTourState(stepCount = steps.size, initialIndex = savedIndex)
        }

        fun stepNext(): Boolean {
            val moved = tourState.next()
            savedIndex = tourState.index
            return moved
        }

        fun stepBack(): Boolean {
            val moved = tourState.back()
            savedIndex = tourState.index
            return moved
        }

        fun stepJumpTo(targetIndex: Int) {
            tourState.jumpTo(targetIndex)
            savedIndex = tourState.index
        }

        BackHandler {
            if (!stepBack()) {
                exitTour()
            }
        }

        val currentIndex = savedIndex.coerceIn(0, steps.lastIndex)
        val currentStep = steps[currentIndex]
        val isFirst = tourState.isFirst
        val isLast = tourState.isLast
        val reducedMotion = rememberReducedMotionEnabled()

        val previewThemeIds = remember { cycleThemePreviewIds() }
        var themeCycleIndex by remember { mutableIntStateOf(0) }
        LaunchedEffect(currentStep.target, reducedMotion) {
            themeCycleIndex = 0
            if (currentStep.target == TourTarget.THEME && !reducedMotion && previewThemeIds.size > 1) {
                while (true) {
                    delay(THEME_CYCLE_INTERVAL_MS)
                    themeCycleIndex = (themeCycleIndex + 1) % previewThemeIds.size
                }
            }
        }

        val illustrationThemeId = if (currentStep.target == TourTarget.THEME && previewThemeIds.isNotEmpty()) {
            ExtensionComponentName(AKSHAR_CORE_THEMES_EXT_ID, previewThemeIds[themeCycleIndex])
        } else {
            null
        }

        val targetBounds = remember { mutableStateMapOf<TourTarget, Rect>() }
        val stepOfTemplate = stringRes(R.string.akshar__tour__step_of)
        val stepOfLabel = String.format(Locale.getDefault(), stepOfTemplate, currentIndex + 1, steps.size)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                ThemedIllustration(themeId = illustrationThemeId) {
                    AksharKeyboardIllustration(
                        modifier = Modifier.fillMaxWidth(),
                        showUtilitiesPanel = currentStep.showsPanel,
                        activePanelTarget = currentStep.target,
                        onTargetBounds = { target, rect ->
                            if (target == TourTarget.WHOLE_KEYBOARD && targetBounds[target] != rect) {
                                if (currentStep.showsPanel) {
                                    targetBounds.remove(TourTarget.ENTER)
                                    targetBounds.remove(TourTarget.JOINER)
                                } else {
                                    targetBounds.remove(TourTarget.PANEL_WAKYANSA)
                                    targetBounds.remove(TourTarget.PANEL_PREETI)
                                }
                            }
                            if (targetBounds[target] != rect) {
                                targetBounds[target] = rect
                            }
                        },
                    )
                }
                GuideSpotlight(
                    target = targetBounds[currentStep.target],
                    ringColor = MaterialTheme.colorScheme.primary,
                    reducedMotion = reducedMotion,
                    modifier = Modifier.matchParentSize(),
                )
            }

            TourCaptionCard(
                step = currentStep,
                stepOfLabel = stepOfLabel,
                onAction = { handleTourAction(it) },
            )

            TourStepDots(
                stepCount = steps.size,
                currentIndex = currentIndex,
                stepOfTemplate = stepOfTemplate,
                reducedMotion = reducedMotion,
                onSelectStep = { stepJumpTo(it) },
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    enabled = !isFirst || !fromSetup,
                    onClick = {
                        if (!stepBack()) {
                            exitTour()
                        }
                    },
                ) {
                    Text(text = stringRes(R.string.akshar__tour__back))
                }
                Button(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (!stepNext()) {
                            exitTour()
                        }
                    },
                ) {
                    Text(
                        text = stringRes(
                            if (isLast) {
                                R.string.akshar__tour__finish
                            } else {
                                R.string.akshar__tour__next
                            }
                        ),
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun TourCaptionCard(
    step: AksharTourStep,
    stepOfLabel: String,
    onAction: (TourAction) -> Unit,
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringRes(step.titleRes),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = stepOfLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Text(
                text = stringRes(step.bodyRes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            val action = step.action
            if (action != null) {
                OutlinedButton(
                    onClick = { onAction(action) },
                ) {
                    Text(
                        text = stringRes(
                            when (action) {
                                TourAction.OPEN_THEMES -> R.string.akshar__tour__open_themes
                                TourAction.OPEN_LAYOUTS -> R.string.akshar__tour__open_layouts
                            }
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun TourStepDots(
    stepCount: Int,
    currentIndex: Int,
    stepOfTemplate: String,
    reducedMotion: Boolean,
    onSelectStep: (Int) -> Unit,
) {
    val dotSpec: AnimationSpec<Dp> = if (reducedMotion) {
        snap()
    } else {
        tween(durationMillis = 200)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (dotIndex in 0 until stepCount) {
            val isSelected = dotIndex == currentIndex
            val dotWidth by animateDpAsState(
                targetValue = if (isSelected) 20.dp else 8.dp,
                animationSpec = dotSpec,
                label = "tourDotWidth_$dotIndex",
            )
            val dotColor = if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
            val dotLabel = String.format(Locale.getDefault(), stepOfTemplate, dotIndex + 1, stepCount)

            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = { onSelectStep(dotIndex) })
                    .semantics {
                        contentDescription = dotLabel
                        selected = isSelected
                        role = Role.Tab
                    }
                    .padding(horizontal = 6.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(dotWidth)
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
            }
        }
    }
}
