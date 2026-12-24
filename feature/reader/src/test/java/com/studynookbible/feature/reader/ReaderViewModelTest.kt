package com.studynookbible.feature.reader

import com.studynookbible.core.domain.CrossReference
import com.studynookbible.core.domain.verseRanges
import com.studynookbible.core.domain.Edition
import androidx.lifecycle.SavedStateHandle
import com.studynookbible.core.domain.DOUAY_RHEIMS_ID
import com.studynookbible.core.domain.ReadingPosition
import com.studynookbible.core.domain.plan.ChapterRef
import com.studynookbible.core.domain.plan.ReadingPlan
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReaderViewModelTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private val personal = FakePersonal(ReadingPosition("mal1910", "JHN", 2, 3, 0))
    private val history = FakeHistory()
    private val plans = FakePlans()
    private val voice = FakeReadAloud()

    private fun reader(vararg args: Pair<String, Any?>) =
        ReaderViewModel(SavedStateHandle(mapOf(*args)), FakeBible(), personal, history, plans, voice) { book, chapter, verse ->
            if (book == "JHN" && chapter == 2 && verse == 1) listOf(CrossReference("JHN", 3, 2, 3, 3), CrossReference("JHN", 9, 1, 9, 1)) else emptyList()
        }

    @Test fun `continues at the saved place and edition`() {
        val s = reader().state.value
        assertEquals(Edition.Malayalam, s.edition)
        assertEquals(ChapterRef("JHN", 2), s.current)
        assertEquals(ScrollTarget(1, 3), s.target)
        assertEquals("mal1910 JHN 2:1", s.pages.getValue(1).first().text)
        assertEquals(setOf(0, 1, 2), s.pages.keys)
        assertEquals(1, history.history.size)
    }

    @Test fun `a passage link opens at its verse and a Catholic link without Catholic text stays put`() {
        val s = reader("bookId" to "ROM", "chapter" to 1, "verse" to 2, "edition" to DOUAY_RHEIMS_ID).state.value
        assertEquals(Edition.Malayalam, s.edition)
        assertEquals(ChapterRef("ROM", 1), s.current)
        assertEquals(ScrollTarget(3, 2), s.target)
    }

    @Test fun `swiping saves the new place and finishing it marks plans`() = runTest {
        val plan = ReadingPlan("p", "t", "Plan", "engwebp", LocalDate.now(), listOf(listOf(ChapterRef("JHN", 3), ChapterRef("ROM", 1))), emptyMap(), null)
        plans.plans.value = listOf(plan)
        val vm = reader()
        vm.onIntent(ReaderIntent.PageSettled(2))
        assertEquals(ReadingPosition("mal1910", "JHN", 3, 1, 0), personal.position.value)
        assertEquals(1 to 2, vm.state.value.planStep!!.let { it.position to it.count })
        vm.onIntent(ReaderIntent.ChapterEndReached)
        assertTrue(ChapterRef("JHN", 3) in plans.plans.value.single().completed)
        vm.onIntent(ReaderIntent.PlanDone)
        assertEquals(ChapterRef("ROM", 1), vm.state.value.current)
    }

    @Test fun `highlighting and copying act on the selected verses`() = runTest {
        val vm = reader()
        vm.onIntent(ReaderIntent.ToggleVerse(1))
        vm.onIntent(ReaderIntent.ToggleVerse(2))
        vm.onIntent(ReaderIntent.Highlight(HighlightColors[0]))
        assertEquals(emptySet<Int>(), vm.state.value.selection)
        assertEquals(HighlightColors[0], vm.state.value.marks.getValue("JHN:2").getValue(2).highlight)

        vm.onIntent(ReaderIntent.ToggleVerse(3))
        vm.onIntent(ReaderIntent.ToggleVerse(1))
        vm.onIntent(ReaderIntent.Copy)
        val copy = vm.effects.first() as ReaderEffect.Copy
        assertEquals("1 mal1910 JHN 2:1 3 mal1910 JHN 2:3\n— യോഹന്നാൻ 2:1, 3 (Sathyavedapusthakam · 1910)", copy.text)
    }

    @Test fun `related passages of the first selected verse open in the reader`() {
        val vm = reader()
        vm.onIntent(ReaderIntent.ToggleVerse(1))
        vm.onIntent(ReaderIntent.ShowRelated)
        val related = vm.state.value.related!!
        val john = vm.state.value.bookName("JHN")
        assertEquals("$john 2:1", related.title)
        assertEquals(listOf("$john 3:2–3", "$john 9:1"), related.passages.map { it.label })
        assertEquals("mal1910 JHN 3:2", related.passages.first().text)
        vm.onIntent(ReaderIntent.OpenRelated(related.passages.first()))
        assertNull(vm.state.value.related)
        assertEquals(ChapterRef("JHN", 3), vm.state.value.current)
    }

    @Test fun `a note marks its verse and Note opens the first selected verse`() = runTest {
        history.notes.value = listOf(com.studynookbible.core.domain.UserNote("n", "mal1910", "JHN", 2, 3, "", "text", "", 0))
        val vm = reader()
        assertTrue(vm.state.value.marks.getValue(ChapterRef("JHN", 2).key).getValue(3).noted)
        vm.onIntent(ReaderIntent.ToggleVerse(2))
        vm.onIntent(ReaderIntent.ToggleVerse(1))
        vm.onIntent(ReaderIntent.Note)
        assertEquals(ReaderEffect.Note("mal1910", "JHN", 2, 1), vm.effects.first())
        assertTrue(vm.state.value.selection.isEmpty())
    }

    @Test fun `reading aloud starts at the selected verse, follows it and goes on to the next chapter`() {
        val vm = reader()
        vm.onIntent(ReaderIntent.ToggleVerse(2))
        vm.onIntent(ReaderIntent.Listen)
        // JHN 2 from verse 2, then JHN 3 from verse 1 (the fake stops after the second chapter).
        assertEquals(listOf(listOf(2, 3) to 1f, listOf(1, 2, 3) to 1f), voice.asked)
        assertEquals(ChapterRef("JHN", 3), vm.state.value.current)
        assertEquals(Listening(verse = 3), vm.state.value.listening)
        vm.onIntent(ReaderIntent.NextListenRate)
        assertEquals(listOf(3) to 1.25f, voice.asked.last())
        vm.onIntent(ReaderIntent.StopListening)
        assertEquals(null, vm.state.value.listening)
    }

    @Test fun `share opens a card for the selection, and text sharing sends the quote`() = runTest {
        val vm = reader()
        vm.onIntent(ReaderIntent.ToggleVerse(3))
        vm.onIntent(ReaderIntent.ToggleVerse(1))
        vm.onIntent(ReaderIntent.Share)
        val card = vm.state.value.card!!
        assertEquals("${vm.state.value.bookName("JHN")} 2:1, 3", card.reference)
        assertTrue(card.text.startsWith("1 "))
        assertTrue(vm.state.value.selection.isEmpty())
        vm.onIntent(ReaderIntent.ShareText)
        assertEquals(ReaderEffect.Share(card.quote), vm.effects.first())
        assertEquals(null, vm.state.value.card)
    }

    @Test fun `explain asks about the selected verses`() = runTest {
        val vm = reader()
        vm.onIntent(ReaderIntent.ToggleVerse(3))
        vm.onIntent(ReaderIntent.ToggleVerse(2))
        vm.onIntent(ReaderIntent.Explain)
        assertEquals(ReaderEffect.Explain(vm.state.value.edition.id, "JHN", 2, listOf(2, 3)), vm.effects.first())
        assertTrue(vm.state.value.selection.isEmpty())
    }

    @Test fun `footnotes reach their verse and open one at a time`() {
        val vm = reader()
        val line = vm.state.value.pages.getValue(vm.state.value.page).first { it.number == 2 }
        assertEquals(listOf(com.studynookbible.core.domain.Footnote(4, "or, a note")), line.footnotes)
        val note = OpenFootnote(2, 'a', "or, a note")
        vm.onIntent(ReaderIntent.ShowFootnote(note))
        assertEquals(note, vm.state.value.footnote)
        vm.onIntent(ReaderIntent.CloseFootnote)
        assertEquals(null, vm.state.value.footnote)
    }

    @Test fun `a missing voice stops and says so`() = runTest {
        voice.voiceMissing = true
        val vm = reader()
        vm.onIntent(ReaderIntent.Listen)
        assertEquals(ReaderEffect.VoiceMissing, vm.effects.first())
        assertEquals(null, vm.state.value.listening)
    }

    @Test fun `parallel editions add their verse under each verse`() {
        val vm = reader()
        vm.onIntent(ReaderIntent.ToggleParallel(Edition.English))
        assertEquals(listOf("engwebp JHN 2:1"), vm.state.value.pages.getValue(1).first().parallel)
        vm.onIntent(ReaderIntent.SetEdition(Edition.English))
        assertEquals(emptyList<Edition>(), vm.state.value.parallel)
        assertEquals(ChapterRef("JHN", 2), vm.state.value.current)
    }

    @Test fun `edition choice and verse ranges`() {
        val all = Edition.entries
        assertEquals(Edition.English, resolveEdition(null, opensPassage = true, current = DOUAY_RHEIMS_ID, available = all))
        assertEquals(Edition.Thiruviviliam, resolveEdition(DOUAY_RHEIMS_ID, opensPassage = true, current = "tam-thiruviviliam", available = all))
        assertEquals(Edition.DouayRheims, resolveEdition(null, opensPassage = false, current = DOUAY_RHEIMS_ID, available = all))
        assertEquals("1–3, 5, 7–8", verseRanges(listOf(8, 1, 2, 3, 5, 7)))
    }
}
