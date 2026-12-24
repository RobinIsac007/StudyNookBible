package com.studynookbible.feature.onboarding

import com.studynookbible.core.domain.AppTheme
import com.studynookbible.core.domain.Edition

internal enum class Step { Bible, Comfort, Habit }

internal data class OnboardingState(
    val step: Step = Step.Bible,
    val editions: List<Edition> = emptyList(),
    val edition: Edition = Edition.Tamil,
    /** John 3:16 in [edition], to try the text size on. */
    val sample: String = "",
    val sampleReference: String = "",
    val theme: AppTheme = AppTheme.System,
    val fontSize: Int = 20,
    val lineSpacing: Int = 8,
    val remind: Boolean = true,
    val hour: Int = 7,
    val minute: Int = 0,
)

internal sealed interface OnboardingIntent {
    data class SelectEdition(val edition: Edition) : OnboardingIntent
    data class SelectTheme(val theme: AppTheme) : OnboardingIntent
    data class ChangeFontSize(val size: Int) : OnboardingIntent
    data class SetRemind(val on: Boolean) : OnboardingIntent
    data class SetTime(val hour: Int, val minute: Int) : OnboardingIntent
    data object Next : OnboardingIntent
    data object Back : OnboardingIntent
    /** [remind] is false when the phone refused notifications. */
    data class Finish(val openPlans: Boolean, val remind: Boolean) : OnboardingIntent
}

internal sealed interface OnboardingEffect {
    data class Done(val openPlans: Boolean) : OnboardingEffect
}
