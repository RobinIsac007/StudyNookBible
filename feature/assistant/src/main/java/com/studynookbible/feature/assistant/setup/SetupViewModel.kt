package com.studynookbible.feature.assistant.setup

import androidx.lifecycle.viewModelScope
import com.studynookbible.core.domain.ExplanationEngine
import com.studynookbible.core.ui.MviViewModel
import com.studynookbible.feature.assistant.R
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Installs, replaces or removes the offline model. */
@HiltViewModel
internal class SetupViewModel @Inject constructor(private val engine: ExplanationEngine) :
    MviViewModel<SetupState, SetupIntent, Nothing>(SetupState()) {
    private var job: Job? = null

    init { refresh() }

    override fun onIntent(intent: SetupIntent) {
        when (intent) {
            SetupIntent.Download -> run(Work.Downloading, R.string.setup_installed, R.string.setup_download_failed) {
                engine.downloadRecommendedModel { done, total -> setState { copy(downloaded = done, total = total) } }
            }
            is SetupIntent.Import -> run(Work.Importing, R.string.setup_installed, R.string.setup_import_failed) {
                engine.importAndVerify(intent.file)
            }
            SetupIntent.Remove -> run(Work.Removing, R.string.setup_removed, R.string.setup_remove_failed) { engine.removeModel() }
            SetupIntent.Cancel -> {
                job?.cancel()
                setState { copy(work = null, downloaded = 0, total = 0, notice = R.string.setup_cancelled, detail = "") }
            }
        }
    }

    private fun run(work: Work, done: Int, failed: Int, action: suspend () -> Any) {
        if (state.value.work != null) return
        setState { copy(work = work, notice = null, detail = "", downloaded = 0, total = 0) }
        job = viewModelScope.launch {
            try {
                action()
                setState { copy(work = null, notice = done) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                setState { copy(work = null, notice = failed, detail = error.message.orEmpty()) }
            }
            refresh()
        }
    }

    private fun refresh() = setState { copy(installed = engine.isModelInstalled(), status = engine.modelStatus()) }
}
