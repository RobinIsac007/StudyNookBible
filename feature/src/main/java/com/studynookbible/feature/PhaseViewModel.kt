package com.studynookbible.feature

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studynookbible.core.domain.*
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

data class PhaseState(
    val profile: ProfileData = ProfileData(),
    val daily: DailyPassage? = null, val dailyTextTamil: String = "", val dailyTextEnglish: String = "", val dailyTextMalayalam: String = "",
)

@HiltViewModel
class PhaseViewModel @Inject constructor(private val data: PhaseRepository, private val bible: BibleRepository, private val personal: PersonalRepository) : ViewModel() {
    private val _state = MutableStateFlow(PhaseState())
    val state: StateFlow<PhaseState> = _state.asStateFlow()

    init {
        viewModelScope.launch { _state.update { it.copy(profile=data.profile()) }; loadDaily(); while(true){ delay(15*60*1000L); if(_state.value.daily?.dayKey!=LocalDate.now().toString()) loadDaily() } }
    }

    private suspend fun loadDaily() {
        val ref = com.studynookbible.core.domain.DailyVerse.on(LocalDate.now()); val pick = Triple(ref.bookId, ref.chapter, ref.verse ?: 1)
        val d = DailyPassage(LocalDate.now().toString(),"tamtcv",pick.first,pick.second,pick.third,"Daily reading")
        val tamil = bible.verse("tamtcv",pick.first,pick.second,pick.third)?.text.orEmpty()
        val english = bible.verse("engwebp",pick.first,pick.second,pick.third)?.text.orEmpty()
        val malayalam = bible.verse("mal1910",pick.first,pick.second,pick.third)?.text.orEmpty()
        _state.update { it.copy(daily=d,dailyTextTamil=tamil,dailyTextEnglish=english,dailyTextMalayalam=malayalam) }
    }

    fun bookmarkDaily(daily: DailyPassage) { personal.toggleBookmark(daily.translationId,daily.bookId,daily.chapter,daily.verse) }
    fun saveProfile(value: ProfileData) { viewModelScope.launch { data.saveProfile(value); _state.update { it.copy(profile=value) } } }
}
