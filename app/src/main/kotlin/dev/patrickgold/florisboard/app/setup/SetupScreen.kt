/*
 * Copyright (C) 2021-2025 The FlorisBoard Contributors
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

import android.content.Context
import android.content.Intent
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import dev.patrickgold.florisboard.R
import dev.patrickgold.florisboard.app.FlorisAppActivity
import dev.patrickgold.florisboard.app.FlorisPreferenceModel
import dev.patrickgold.florisboard.app.FlorisPreferenceStore
import dev.patrickgold.florisboard.app.LocalNavController
import dev.patrickgold.florisboard.app.Routes
import dev.patrickgold.florisboard.app.settings.localization.AksharLayoutPresetChecklist
import dev.patrickgold.florisboard.lib.compose.FlorisScreen
import dev.patrickgold.florisboard.lib.compose.FlorisScreenScope
import dev.patrickgold.florisboard.lib.util.InputMethodUtils
import dev.patrickgold.florisboard.lib.util.launchActivity
import dev.patrickgold.florisboard.lib.util.launchUrl
import dev.patrickgold.jetpref.datastore.model.collectAsState
import dev.patrickgold.jetpref.datastore.ui.PreferenceUiScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.florisboard.lib.android.AndroidVersion
import org.florisboard.lib.compose.FlorisBulletSpacer
import org.florisboard.lib.compose.FlorisStep
import org.florisboard.lib.compose.FlorisStepLayout
import org.florisboard.lib.compose.FlorisStepState
import org.florisboard.lib.compose.florisVerticalScroll
import org.florisboard.lib.compose.stringRes

@Composable
fun SetupScreen() = FlorisScreen {
    title = stringRes(R.string.setup__title)
    navigationIconVisible = false
    scrollable = false

    val navController = LocalNavController.current
    val context = LocalContext.current

    val prefs by FlorisPreferenceStore
    val scope = rememberCoroutineScope()

    val isFlorisBoardEnabled by InputMethodUtils.observeIsFlorisboardEnabled(foregroundOnly = true)
    val isFlorisBoardSelected by InputMethodUtils.observeIsFlorisboardSelected(foregroundOnly = true)
    val hasNotificationPermission by prefs.internal.notificationPermissionState.collectAsState()

    val requestNotification =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            scope.launch {
                if (isGranted) {
                    prefs.internal.notificationPermissionState.set(NotificationPermissionState.GRANTED)
                } else {
                    prefs.internal.notificationPermissionState.set(NotificationPermissionState.DENIED)
                }
            }
        }

    content(
        isFlorisBoardEnabled,
        isFlorisBoardSelected,
        context,
        navController,
        requestNotification,
        hasNotificationPermission,
        scope,
    )
}

@Composable
private fun FlorisScreenScope.content(
    isFlorisBoardEnabled: Boolean,
    isFlorisBoardSelected: Boolean,
    context: Context,
    navController: NavController,
    requestNotification: ManagedActivityResultLauncher<String, Boolean>,
    hasNotificationPermission: NotificationPermissionState,
    scope: CoroutineScope,
) {

    var hasConfirmedLayouts by rememberSaveable { mutableStateOf(false) }

    val stepState = rememberSaveable(saver = FlorisStepState.Saver) {
        val initStep = when {
            !isFlorisBoardEnabled -> Steps.EnableIme.id
            !isFlorisBoardSelected -> Steps.SelectIme.id
            hasNotificationPermission == NotificationPermissionState.NOT_SET && AndroidVersion.ATLEAST_API33_T -> Steps.SelectNotification.id
            !hasConfirmedLayouts -> Steps.ChooseLayouts.id
            else -> Steps.FinishUp.id
        }
        FlorisStepState.new(init = initStep)
    }

    content {
        LaunchedEffect(isFlorisBoardEnabled, isFlorisBoardSelected, hasNotificationPermission, hasConfirmedLayouts) {
            stepState.setCurrentAuto(
                when {
                    !isFlorisBoardEnabled -> Steps.EnableIme.id
                    !isFlorisBoardSelected -> Steps.SelectIme.id
                    hasNotificationPermission == NotificationPermissionState.NOT_SET && AndroidVersion.ATLEAST_API33_T -> Steps.SelectNotification.id
                    !hasConfirmedLayouts -> Steps.ChooseLayouts.id
                    else -> Steps.FinishUp.id
                }
            )
        }

        // Below block allows to return from the system IME enabler activity
        // as soon as it gets selected.
        LaunchedEffect(Unit) {
            while (true) {
                delay(200L)
                val isEnabled = InputMethodUtils.isFlorisboardEnabled(context)
                if (stepState.getCurrentAuto().value == Steps.EnableIme.id &&
                    stepState.getCurrentManual().value == -1 &&
                    !isFlorisBoardEnabled &&
                    !isFlorisBoardSelected &&
                    hasNotificationPermission == NotificationPermissionState.NOT_SET &&
                    isEnabled
                ) {
                    context.launchActivity(FlorisAppActivity::class) {
                        it.flags = (Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
                            or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    }
                }
            }
        }
        val stepItems = steps(
            context = context,
            navController = navController,
            requestNotification = requestNotification,
            scope = scope,
            onLayoutsConfirmed = { hasConfirmedLayouts = true },
        )
        val configuration = LocalConfiguration.current
        val density = LocalDensity.current
        val fontScale = density.fontScale
        val scrollState = rememberScrollState()
        var measuredHeroHeightPx by remember { mutableIntStateOf(0) }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val availableWidth = if (constraints.hasBoundedWidth) {
                maxWidth
            } else {
                configuration.screenWidthDp.coerceAtLeast(1).dp
            }
            val availableHeight = if (constraints.hasBoundedHeight) {
                maxHeight
            } else {
                configuration.screenHeightDp.coerceAtLeast(1).dp
            }
            val showIllustration = shouldShowWelcomeIllustration(
                availableWidthDp = availableWidth.value,
                availableHeightDp = availableHeight.value,
            )
            val measuredHeroHeight = with(density) { measuredHeroHeightPx.toDp() }
            val stepsHeight = stepsLayoutHeightDp(
                viewportDp = availableHeight.value,
                heroDp = measuredHeroHeight.value,
                stepCount = stepItems.size,
                fontScale = fontScale,
            ).dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .florisVerticalScroll(scrollState),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { size -> measuredHeroHeightPx = size.height }
                        .padding(horizontal = 16.dp),
                ) {
                    Spacer(modifier = Modifier.height(8.dp))
                    AksharHero(
                        subtitle = stringRes(R.string.akshar__welcome__tagline),
                    )
                    if (showIllustration) {
                        Spacer(modifier = Modifier.height(10.dp))
                        ThemedIllustration {
                            AksharKeyboardIllustration(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(WELCOME_ILLUSTRATION_HEIGHT_DP.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringRes(R.string.setup__intro_message),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Justify,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
                FlorisStepLayout(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(stepsHeight)
                        .padding(horizontal = 16.dp),
                    stepState = stepState,
                    header = { },
                    steps = stepItems,
                    footer = {
                        footer(context)
                    },
                )
            }
        }
    }
}

@Composable
private fun footer(context: Context) {
    Spacer(modifier = Modifier.height(16.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        val privacyPolicyUrl = stringRes(R.string.florisboard__privacy_policy_url)
        TextButton(onClick = { context.launchUrl(privacyPolicyUrl) }) {
            Text(text = stringRes(R.string.setup__footer__privacy_policy))
        }
        FlorisBulletSpacer()
        val repositoryUrl = stringRes(R.string.florisboard__repo_url)
        TextButton(onClick = { context.launchUrl(repositoryUrl) }) {
            Text(text = stringRes(R.string.setup__footer__repository))
        }
    }
}

@Composable
private fun PreferenceUiScope<FlorisPreferenceModel>.steps(
    context: Context,
    navController: NavController,
    requestNotification: ManagedActivityResultLauncher<String, Boolean>,
    scope: CoroutineScope,
    onLayoutsConfirmed: () -> Unit,
): List<FlorisStep> {

    return listOfNotNull(
        FlorisStep(
            id = Steps.EnableIme.id,
            title = stringRes(R.string.setup__enable_ime__title),
        ) {
            StepText(stringRes(R.string.setup__enable_ime__description))
            StepButton(label = stringRes(R.string.setup__enable_ime__open_settings_btn)) {
                InputMethodUtils.showImeEnablerActivity(context)
            }
        },
        FlorisStep(
            id = Steps.SelectIme.id,
            title = stringRes(R.string.setup__select_ime__title),
        ) {
            StepText(stringRes(R.string.setup__select_ime__description))
            StepButton(label = stringRes(R.string.setup__select_ime__switch_keyboard_btn)) {
                InputMethodUtils.showImePicker(context)
            }
        },
        if (AndroidVersion.ATLEAST_API33_T) {
            FlorisStep(
                id = Steps.SelectNotification.id,
                title = stringRes(R.string.setup__grant_notification_permission__title),
            ) {
                StepText(stringRes(R.string.setup__grant_notification_permission__description))
                StepButton(stringRes(R.string.setup__grant_notification_permission__btn)) {
                    requestNotification.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        } else null,
        FlorisStep(
            id = Steps.ChooseLayouts.id,
            title = stringRes(R.string.akshar__setup__choose_layouts__title),
        ) {
            StepText(stringRes(R.string.akshar__setup__choose_layouts__description))
            Spacer(modifier = Modifier.height(10.dp))
            AksharLayoutPresetChecklist(
                modifier = Modifier.fillMaxWidth(),
                compact = true,
                showEnabledToast = false,
            )
            StepButton(label = stringRes(R.string.akshar__setup__choose_layouts__continue_btn)) {
                onLayoutsConfirmed()
            }
        },
        FlorisStep(
            id = Steps.FinishUp.id,
            title = stringRes(R.string.setup__finish_up__title),
        ) {
            StepText(stringRes(R.string.setup__finish_up__description_p1))
            StepText(stringRes(R.string.setup__finish_up__description_p2))
            StepButton(label = stringRes(R.string.setup__finish_up__finish_btn)) {
                scope.launch { this@steps.prefs.internal.isImeSetUp.set(true) }
                navController.navigate(Routes.Settings.QuickGuide(fromSetup = true)) {
                    popUpTo(Routes.Setup.Screen) {
                        inclusive = true
                    }
                }
            }
            TextButton(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 4.dp),
                onClick = {
                    scope.launch { this@steps.prefs.internal.isImeSetUp.set(true) }
                    navController.navigate(Routes.Settings.Home) {
                        popUpTo(Routes.Setup.Screen) {
                            inclusive = true
                        }
                    }
                    navController.navigate(Routes.Settings.Localization)
                },
            ) {
                Text(text = stringRes(R.string.akshar__setup__choose_layouts_btn))
            }
        }
    )
}

private sealed class Steps(val id: Int) {
    data object EnableIme : Steps(id = 1)
    data object SelectIme : Steps(id = 2)
    data object SelectNotification : Steps(id = 3)
    data object ChooseLayouts : Steps(id = 4)
    data object FinishUp : Steps(id = 5)
}

private const val WELCOME_ILLUSTRATION_HEIGHT_DP = 120f
private const val WELCOME_ILLUSTRATION_MIN_WIDTH_DP = 340f
private const val WELCOME_ILLUSTRATION_MIN_HEIGHT_DP = 600f
internal const val WELCOME_STEP_HEADER_HEIGHT_DP = 56f
internal const val WELCOME_FOOTER_HEIGHT_DP = 64f
internal const val WELCOME_MIN_ACTIVE_STEP_HEIGHT_DP = 320f

internal fun shouldShowWelcomeIllustration(
    availableWidthDp: Float,
    availableHeightDp: Float,
): Boolean = availableWidthDp >= WELCOME_ILLUSTRATION_MIN_WIDTH_DP &&
    availableHeightDp >= WELCOME_ILLUSTRATION_MIN_HEIGHT_DP

internal fun stepsMinHeightDp(
    stepCount: Int,
    fontScale: Float,
): Float {
    val safeStepCount = stepCount.coerceAtLeast(1)
    val safeFontScale = fontScale.coerceAtLeast(1f)
    val stepHeadersDp = safeStepCount * WELCOME_STEP_HEADER_HEIGHT_DP * safeFontScale
    val footerDp = WELCOME_FOOTER_HEIGHT_DP * safeFontScale
    return stepHeadersDp + WELCOME_MIN_ACTIVE_STEP_HEIGHT_DP + footerDp
}

internal fun stepsLayoutHeightDp(
    viewportDp: Float,
    heroDp: Float,
    stepCount: Int,
    fontScale: Float,
): Float {
    val safeViewportDp = viewportDp.coerceAtLeast(0f)
    val safeHeroDp = heroDp.coerceAtLeast(0f)
    val remainingDp = (safeViewportDp - safeHeroDp).coerceAtLeast(0f)
    return maxOf(remainingDp, stepsMinHeightDp(stepCount = stepCount, fontScale = fontScale))
}
