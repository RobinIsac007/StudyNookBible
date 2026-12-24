package com.studynookbible

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studynookbible.core.domain.AppTheme
import com.studynookbible.core.domain.PersonalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** App-wide state that is not owned by any feature: the theme chosen in Settings and whether first-run setup is done. Null until loaded. */
@HiltViewModel
class MainViewModel @Inject constructor(personal: PersonalRepository) : ViewModel() {
    val theme: StateFlow<AppTheme?> = personal.preferences()
        .map { it.theme }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val onboarded: StateFlow<Boolean?> = personal.isOnboarded()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
}
