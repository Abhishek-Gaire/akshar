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

package dev.patrickgold.florisboard.ime.window

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.window.core.layout.WindowSizeClass
import androidx.window.core.layout.computeWindowSizeClass
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * User-facing keyboard layout mode mapped directly onto [ImeWindowConfig] (single source of truth).
 */
enum class AksharWindowLayoutMode {
    STANDARD,
    ONE_HANDED_LEFT,
    ONE_HANDED_RIGHT,
    FLOATING,
}

/**
 * Single-source-of-truth helpers bridging Settings UI controls (Keyboard Height, Keyboard Width,
 * One-Handed / Floating mode, and Reset to Default) directly with [ImeWindowConfigByType]
 * (`prefs.keyboard.windowConfig`).
 *
 * Every read and write operates strictly on [ImeWindowConfigByType] and [ImeWindowConstraints],
 * keeping Settings sliders two-way synchronized with the live interactive Resize mode without
 * introducing any parallel or conflicting preference keys.
 */
object AksharWindowConfigHelper {
    const val DEFAULT_HEIGHT_PERCENT: Int = 100
    const val HEIGHT_STEP_PERCENT: Int = 5
    const val MAX_SLIDER_HEIGHT_PERCENT: Int = 145

    const val DEFAULT_WIDTH_PERCENT: Int = 100
    const val WIDTH_STEP_PERCENT: Int = 5

    private const val TABLET_SMALLEST_WIDTH_DP: Int = 600

    /**
     * Resolves the `(portraitType, landscapeType)` pair for the current device class.
     */
    fun formFactorPairForDevice(smallestScreenWidthDp: Int): Pair<ImeFormFactor.Type, ImeFormFactor.Type> {
        return if (smallestScreenWidthDp >= TABLET_SMALLEST_WIDTH_DP) {
            ImeFormFactor.Type.TABLET_PORTRAIT to ImeFormFactor.Type.TABLET_LANDSCAPE
        } else {
            ImeFormFactor.Type.PHONE_PORTRAIT to ImeFormFactor.Type.PHONE_LANDSCAPE
        }
    }

    /**
     * Constructs deterministic baseline [ImeInsets.Root] matching [ImeWindowConstraints.BaselineScreens]
     * for [type]. Height constraints in [ImeWindowConstraints] derive from [ImeWindowConstraints.BaselineScreens],
     * so these bounds match runtime IME height limits across phones and tablets.
     */
    fun baselineRootInsets(type: ImeFormFactor.Type): ImeInsets.Root {
        val size = ImeWindowConstraints.BaselineScreens.getValue(type)
        val boundsDp = DpRect(0.dp, 0.dp, size.width, size.height)
        val sizeClass = WindowSizeClass.BREAKPOINTS_V2.computeWindowSizeClass(
            widthDp = size.width.value,
            heightDp = size.height.value,
        )
        return ImeInsets.Root(
            boundsDp = boundsDp,
            boundsPx = IntRect(0, 0, size.width.value.roundToInt(), size.height.value.roundToInt()),
            formFactor = ImeFormFactor(sizeClass, type),
        )
    }

    /**
     * Returns the safe, 5%-aligned slider range `(minPercent..maxPercent)` for [type] and [config].
     * Every tick inside this range round-trips losslessly through [ImeWindowProps.Fixed.constrained]
     * and [ImeWindowProps.Floating.constrained].
     */
    fun heightPercentRange(
        type: ImeFormFactor.Type,
        config: ImeWindowConfig = ImeWindowConfig.Default,
    ): IntRange {
        val constraints = activeConstraints(type, config)
        val defHeight = constraints.defKeyboardHeight
        if (defHeight <= 0.dp) {
            return DEFAULT_HEIGHT_PERCENT..DEFAULT_HEIGHT_PERCENT
        }
        val minRatio = (constraints.minKeyboardHeight / defHeight) * 100f
        val maxRatio = (constraints.maxKeyboardHeight / defHeight) * 100f
        val minPct = (ceil(minRatio / HEIGHT_STEP_PERCENT) * HEIGHT_STEP_PERCENT)
            .toInt()
            .coerceIn(50, DEFAULT_HEIGHT_PERCENT)
        val maxPct = (floor(maxRatio / HEIGHT_STEP_PERCENT) * HEIGHT_STEP_PERCENT)
            .toInt()
            .coerceIn(DEFAULT_HEIGHT_PERCENT, MAX_SLIDER_HEIGHT_PERCENT)
        return minPct..maxPct
    }

    /**
     * Reads the current keyboard height percentage (relative to default `100%`) for [type]
     * directly from [windowConfigByType]. Reflects changes made via either Settings or live Resize mode.
     */
    fun readHeightPercent(
        windowConfigByType: ImeWindowConfigByType,
        type: ImeFormFactor.Type,
    ): Int {
        val config = windowConfigByType[type] ?: ImeWindowConfig.Default
        val constraints = activeConstraints(type, config)
        val defHeight = constraints.defKeyboardHeight
        if (defHeight <= 0.dp) return DEFAULT_HEIGHT_PERCENT

        val currentHeight: Dp = when (config.mode) {
            ImeWindowMode.FIXED -> {
                config.fixedProps[config.fixedMode]?.keyboardHeight ?: defHeight
            }
            ImeWindowMode.FLOATING -> {
                config.floatingProps[config.floatingMode]?.keyboardHeight ?: defHeight
            }
        }
        val range = heightPercentRange(type, config)
        val rawPercent = ((currentHeight / defHeight) * 100f).roundToInt()
        return rawPercent.coerceIn(range.first, range.last)
    }

    /**
     * Returns a new [ImeWindowConfigByType] with ONLY the keyboard height of [type] updated to
     * [percent]% of default, preserving window mode, one-handed/floating position, padding, and
     * all other form factors.
     */
    fun withHeightPercent(
        windowConfigByType: ImeWindowConfigByType,
        type: ImeFormFactor.Type,
        percent: Int,
    ): ImeWindowConfigByType {
        val config = windowConfigByType[type] ?: ImeWindowConfig.Default
        val range = heightPercentRange(type, config)
        val clampedPercent = percent.coerceIn(range.first, range.last)
        val rootInsets = baselineRootInsets(type)

        val updatedConfig = when (config.mode) {
            ImeWindowMode.FIXED -> {
                val constraints = ImeWindowConstraints.of(rootInsets, config.fixedMode)
                val targetHeight = (constraints.defKeyboardHeight * (clampedPercent / 100f))
                    .coerceIn(constraints.minKeyboardHeight, constraints.maxKeyboardHeight)
                val baseProps = config.fixedProps[config.fixedMode] ?: constraints.defaultProps
                val newProps = baseProps.copy(keyboardHeight = targetHeight).constrained(constraints)
                config.copy(fixedProps = config.fixedProps.plus(config.fixedMode to newProps))
            }
            ImeWindowMode.FLOATING -> {
                val constraints = ImeWindowConstraints.of(rootInsets, config.floatingMode)
                val targetHeight = (constraints.defKeyboardHeight * (clampedPercent / 100f))
                    .coerceIn(constraints.minKeyboardHeight, constraints.maxKeyboardHeight)
                val baseProps = config.floatingProps[config.floatingMode] ?: constraints.defaultProps
                val newProps = baseProps.copy(keyboardHeight = targetHeight).constrained(constraints)
                config.copy(floatingProps = config.floatingProps.plus(config.floatingMode to newProps))
            }
        }
        return windowConfigByType.plus(type to updatedConfig)
    }

    /**
     * Resets ONLY keyboard height back to `100%` (default) for both [portraitType] and [landscapeType],
     * preserving window mode, width, one-handed alignment, floating offsets, and other form factors.
     */
    fun resetHeight(
        windowConfigByType: ImeWindowConfigByType,
        portraitType: ImeFormFactor.Type,
        landscapeType: ImeFormFactor.Type,
    ): ImeWindowConfigByType {
        val afterPortrait = withHeightPercent(windowConfigByType, portraitType, DEFAULT_HEIGHT_PERCENT)
        return withHeightPercent(afterPortrait, landscapeType, DEFAULT_HEIGHT_PERCENT)
    }

    /**
     * Returns the safe 5%-aligned keyboard width slider range (percentage of baseline screen width)
     * for [type] and [config].
     */
    fun widthPercentRange(
        type: ImeFormFactor.Type,
        config: ImeWindowConfig = ImeWindowConfig.Default,
    ): IntRange {
        val constraints = activeConstraints(type, config)
        val screenWidth = constraints.rootBounds.width
        if (screenWidth <= 0.dp) {
            return DEFAULT_WIDTH_PERCENT..DEFAULT_WIDTH_PERCENT
        }
        val minRatio = (constraints.minKeyboardWidth / screenWidth) * 100f
        val maxRatio = (constraints.maxKeyboardWidth / screenWidth) * 100f
        val minPct = (ceil(minRatio / WIDTH_STEP_PERCENT) * WIDTH_STEP_PERCENT)
            .toInt()
            .coerceIn(40, 100)
        val maxPct = (floor(maxRatio / WIDTH_STEP_PERCENT) * WIDTH_STEP_PERCENT)
            .toInt()
            .coerceIn(minPct, 100)
        return minPct..maxPct
    }

    /**
     * Reads the current keyboard width as a percentage of baseline screen width for [type].
     */
    fun readWidthPercent(
        windowConfigByType: ImeWindowConfigByType,
        type: ImeFormFactor.Type,
    ): Int {
        val config = windowConfigByType[type] ?: ImeWindowConfig.Default
        val constraints = activeConstraints(type, config)
        val screenWidth = constraints.rootBounds.width
        if (screenWidth <= 0.dp) return DEFAULT_WIDTH_PERCENT

        val widthDp: Dp = when (config.mode) {
            ImeWindowMode.FIXED -> {
                val fixedConstraints = constraints as ImeWindowConstraints.Fixed
                val props = config.fixedProps[config.fixedMode] ?: fixedConstraints.defaultProps
                props.keyboardWidth(fixedConstraints)
            }
            ImeWindowMode.FLOATING -> {
                val floatingConstraints = constraints as ImeWindowConstraints.Floating
                val props = config.floatingProps[config.floatingMode] ?: floatingConstraints.defaultProps
                props.keyboardWidth(floatingConstraints)
            }
        }
        val range = widthPercentRange(type, config)
        return ((widthDp / screenWidth) * 100f).roundToInt().coerceIn(range.first, range.last)
    }

    /**
     * Updates keyboard width for [type] as a percentage of baseline screen width, preserving
     * left/right docking in One-Handed mode and centering in Standard mode.
     */
    fun withWidthPercent(
        windowConfigByType: ImeWindowConfigByType,
        type: ImeFormFactor.Type,
        percent: Int,
    ): ImeWindowConfigByType {
        val config = windowConfigByType[type] ?: ImeWindowConfig.Default
        val range = widthPercentRange(type, config)
        val clampedPercent = percent.coerceIn(range.first, range.last)
        val rootInsets = baselineRootInsets(type)

        val updatedConfig = when (config.mode) {
            ImeWindowMode.FIXED -> {
                val constraints = ImeWindowConstraints.of(rootInsets, config.fixedMode)
                val screenWidth = constraints.rootBounds.width
                val targetWidth = (screenWidth * (clampedPercent / 100f))
                    .coerceIn(constraints.minKeyboardWidth, constraints.maxKeyboardWidth)
                val totalPadding = (screenWidth - targetWidth)
                    .coerceIn(constraints.minPaddingHorizontal, constraints.maxPaddingHorizontal)
                val baseProps = config.fixedProps[config.fixedMode] ?: constraints.defaultProps
                val (padLeft, padRight) = when {
                    config.fixedMode == ImeWindowMode.Fixed.COMPACT -> {
                        if (baseProps.paddingLeft >= baseProps.paddingRight) {
                            totalPadding to 0.dp
                        } else {
                            0.dp to totalPadding
                        }
                    }
                    else -> {
                        val half = totalPadding / 2f
                        half to (totalPadding - half)
                    }
                }
                val newProps = baseProps.copy(
                    paddingLeft = padLeft,
                    paddingRight = padRight,
                ).constrained(constraints)
                config.copy(fixedProps = config.fixedProps.plus(config.fixedMode to newProps))
            }
            ImeWindowMode.FLOATING -> {
                val constraints = ImeWindowConstraints.of(rootInsets, config.floatingMode)
                val screenWidth = constraints.rootBounds.width
                val targetWidth = (screenWidth * (clampedPercent / 100f))
                    .coerceIn(constraints.minKeyboardWidth, constraints.maxKeyboardWidth)
                val baseProps = config.floatingProps[config.floatingMode] ?: constraints.defaultProps
                val newProps = baseProps.copy(keyboardWidth = targetWidth).constrained(constraints)
                config.copy(floatingProps = config.floatingProps.plus(config.floatingMode to newProps))
            }
        }
        return windowConfigByType.plus(type to updatedConfig)
    }

    /**
     * Reads the active [AksharWindowLayoutMode] for [type] directly from [windowConfigByType].
     */
    fun readLayoutMode(
        windowConfigByType: ImeWindowConfigByType,
        type: ImeFormFactor.Type,
    ): AksharWindowLayoutMode {
        val config = windowConfigByType[type] ?: ImeWindowConfig.Default
        return when (config.mode) {
            ImeWindowMode.FLOATING -> AksharWindowLayoutMode.FLOATING
            ImeWindowMode.FIXED -> when (config.fixedMode) {
                ImeWindowMode.Fixed.COMPACT -> {
                    val constraints = ImeWindowConstraints.of(baselineRootInsets(type), ImeWindowMode.Fixed.COMPACT)
                    val props = config.fixedProps[ImeWindowMode.Fixed.COMPACT] ?: constraints.defaultProps
                    if (props.paddingLeft >= props.paddingRight) {
                        AksharWindowLayoutMode.ONE_HANDED_RIGHT
                    } else {
                        AksharWindowLayoutMode.ONE_HANDED_LEFT
                    }
                }
                else -> AksharWindowLayoutMode.STANDARD
            }
        }
    }

    /**
     * Applies [layoutMode] to [type] inside [windowConfigByType] using [ImeWindowConfig] as the
     * single source of truth.
     */
    fun withLayoutMode(
        windowConfigByType: ImeWindowConfigByType,
        type: ImeFormFactor.Type,
        layoutMode: AksharWindowLayoutMode,
    ): ImeWindowConfigByType {
        val config = windowConfigByType[type] ?: ImeWindowConfig.Default
        val rootInsets = baselineRootInsets(type)
        val updatedConfig = when (layoutMode) {
            AksharWindowLayoutMode.STANDARD -> config.copy(
                mode = ImeWindowMode.FIXED,
                fixedMode = ImeWindowMode.Fixed.NORMAL,
            )
            AksharWindowLayoutMode.ONE_HANDED_LEFT -> {
                val constraints = ImeWindowConstraints.of(rootInsets, ImeWindowMode.Fixed.COMPACT)
                val props = config.fixedProps[ImeWindowMode.Fixed.COMPACT] ?: constraints.defaultProps
                val totalPad = (props.paddingLeft + props.paddingRight)
                    .coerceIn(constraints.minPaddingHorizontal, constraints.maxPaddingHorizontal)
                val leftProps = props.copy(
                    paddingLeft = 0.dp,
                    paddingRight = totalPad,
                ).constrained(constraints)
                config.copy(
                    mode = ImeWindowMode.FIXED,
                    fixedMode = ImeWindowMode.Fixed.COMPACT,
                    fixedProps = config.fixedProps.plus(ImeWindowMode.Fixed.COMPACT to leftProps),
                )
            }
            AksharWindowLayoutMode.ONE_HANDED_RIGHT -> {
                val constraints = ImeWindowConstraints.of(rootInsets, ImeWindowMode.Fixed.COMPACT)
                val props = config.fixedProps[ImeWindowMode.Fixed.COMPACT] ?: constraints.defaultProps
                val totalPad = (props.paddingLeft + props.paddingRight)
                    .coerceIn(constraints.minPaddingHorizontal, constraints.maxPaddingHorizontal)
                val rightProps = props.copy(
                    paddingLeft = totalPad,
                    paddingRight = 0.dp,
                ).constrained(constraints)
                config.copy(
                    mode = ImeWindowMode.FIXED,
                    fixedMode = ImeWindowMode.Fixed.COMPACT,
                    fixedProps = config.fixedProps.plus(ImeWindowMode.Fixed.COMPACT to rightProps),
                )
            }
            AksharWindowLayoutMode.FLOATING -> config.copy(
                mode = ImeWindowMode.FLOATING,
                floatingMode = ImeWindowMode.Floating.NORMAL,
            )
        }
        return windowConfigByType.plus(type to updatedConfig)
    }

    /**
     * Resets all window size, width, padding, and mode customizations for [portraitType] and
     * [landscapeType] back to [ImeWindowConfig.Default].
     */
    fun resetWindowLayout(
        windowConfigByType: ImeWindowConfigByType,
        portraitType: ImeFormFactor.Type,
        landscapeType: ImeFormFactor.Type,
    ): ImeWindowConfigByType {
        return windowConfigByType.minus(portraitType).minus(landscapeType)
    }

    /**
     * Returns `true` when either [portraitType] or [landscapeType] has a non-default height, width,
     * padding, or layout mode configured.
     */
    fun hasCustomWindowConfig(
        windowConfigByType: ImeWindowConfigByType,
        portraitType: ImeFormFactor.Type,
        landscapeType: ImeFormFactor.Type,
    ): Boolean {
        val portrait = windowConfigByType[portraitType]
        val landscape = windowConfigByType[landscapeType]
        return (portrait != null && portrait != ImeWindowConfig.Default) ||
            (landscape != null && landscape != ImeWindowConfig.Default)
    }

    private fun activeConstraints(
        type: ImeFormFactor.Type,
        config: ImeWindowConfig,
    ): ImeWindowConstraints {
        val rootInsets = baselineRootInsets(type)
        return when (config.mode) {
            ImeWindowMode.FIXED -> ImeWindowConstraints.of(rootInsets, config.fixedMode)
            ImeWindowMode.FLOATING -> ImeWindowConstraints.of(rootInsets, config.floatingMode)
        }
    }
}
