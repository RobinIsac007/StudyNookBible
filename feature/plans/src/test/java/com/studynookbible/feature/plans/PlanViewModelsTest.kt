package com.studynookbible.feature.plans

import androidx.lifecycle.SavedStateHandle
import com.studynookbible.core.domain.plan.ChapterRef
import com.studynookbible.core.domain.plan.PlanStatus
import com.studynookbible.core.domain.plan.ReadingPlan
import com.studynookbible.feature.plans.details.PlanDetailsEffect
import com.studynookbible.feature.plans.details.PlanDetailsIntent
import com.studynookbible.feature.plans.details.PlanDetailsViewModel
import com.studynookbible.feature.plans.setup.PlanSetupEffect
import com.studynookbible.feature.plans.setup.PlanSetupIntent
import com.studynookbible.feature.plans.setup.PlanSetupViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class PlanViewModelsTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private val today = LocalDate.now()

    @Test fun `a template plan covers all its chapters in its number of days`() = runTest {
        val plans = FakePlans()
        val vm = PlanSetupViewModel(SavedStateHandle(mapOf("templateId" to "gospels30")), FakeBible(), plans)
        assertEquals(89, vm.state.value.chapterCount)
        vm.onIntent(PlanSetupIntent.Start("The Gospels in 30 days"))
        val effect = vm.effects.first() as PlanSetupEffect.Started
        val plan = plans.plans.value.single()
        assertEquals(effect.planId, plan.id)
        assertEquals(30, plan.days.size)
        assertEquals(89, plan.chapters.size)
        assertEquals(today, plan.startDate)
    }

    @Test fun `a custom plan uses the chosen books and length`() = runTest {
        val plans = FakePlans()
        val vm = PlanSetupViewModel(SavedStateHandle(mapOf("templateId" to "custom")), FakeBible(), plans)
        assertEquals(false, vm.state.value.canStart)
        vm.onIntent(PlanSetupIntent.ToggleBook("ROM"))
        vm.onIntent(PlanSetupIntent.ToggleBook("JHN"))
        vm.onIntent(PlanSetupIntent.SetDays(10))
        assertEquals(37, vm.state.value.chapterCount)
        vm.onIntent(PlanSetupIntent.Start("John & Romans"))
        val plan = plans.plans.value.single()
        assertEquals(10, plan.days.size)
        assertEquals(ChapterRef("JHN", 1), plan.chapters.first())
        assertEquals(ChapterRef("ROM", 16), plan.chapters.last())
    }

    private fun plan(start: LocalDate) = ReadingPlan(
        "p", "custom", "Plan", "engwebp", start,
        days = listOf(listOf(ChapterRef("MAT", 1), ChapterRef("MAT", 2)), listOf(ChapterRef("MAT", 3)), listOf(ChapterRef("MAT", 4))),
    )

    private fun details(plans: FakePlans, phase: FakePhase = FakePhase(), reminders: FakeReminders = FakeReminders()) =
        PlanDetailsViewModel(SavedStateHandle(mapOf("planId" to "p")), plans, FakeBible(), phase, reminders)

    @Test fun `ticking a day marks every chapter and moves today on`() = runTest {
        val plans = FakePlans(listOf(plan(today)))
        val vm = details(plans)
        vm.onIntent(PlanDetailsIntent.ToggleDay(0))
        assertEquals(setOf(ChapterRef("MAT", 1), ChapterRef("MAT", 2)), plans.plans.value.single().completed.keys)
        assertTrue(vm.state.value.card!!.isTodayDone)
        vm.onIntent(PlanDetailsIntent.ToggleDay(0))
        assertTrue(plans.plans.value.single().completed.isEmpty())
    }

    @Test fun `catching up after missed days puts the plan back on track`() = runTest {
        val plans = FakePlans(listOf(plan(today.minusDays(2))))
        val vm = details(plans)
        assertEquals(PlanStatus.Behind(2), vm.state.value.card!!.status)
        vm.onIntent(PlanDetailsIntent.ApplyCatchUp(com.studynookbible.core.domain.plan.CatchUp.ShiftSchedule))
        assertEquals(PlanStatus.OnTrack, vm.state.value.card!!.status)
        assertEquals(PlanDetailsEffect.Message(R.string.plan_caught_up), vm.effects.first())
    }

    @Test fun `setting a reminder saves and schedules it`() = runTest {
        val phase = FakePhase()
        val reminders = FakeReminders()
        val vm = details(FakePlans(listOf(plan(today))), phase, reminders)
        vm.onIntent(PlanDetailsIntent.SetReminder(6, 30))
        assertEquals(true, phase.reminder.value.enabled)
        assertEquals(6 to 30, reminders.scheduled.single().let { it.hour to it.minute })
    }

    @Test fun `deleting removes the plan and leaves the screen`() = runTest {
        val plans = FakePlans(listOf(plan(today)))
        val vm = details(plans)
        vm.onIntent(PlanDetailsIntent.Delete)
        assertTrue(plans.plans.value.isEmpty())
        assertEquals(PlanDetailsEffect.Deleted, vm.effects.first())
    }
}
