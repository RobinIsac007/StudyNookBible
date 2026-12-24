package com.studynookbible.core.data

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.studynookbible.core.domain.Language
import com.studynookbible.core.domain.ReadAloud
import com.studynookbible.core.domain.ReadAloudEvent
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** [ReadAloud] with Android's text-to-speech engine. Each phrase is an utterance named "verse.phrase" (see [Phrasing]). */
class AndroidReadAloud @Inject constructor(@ApplicationContext private val context: Context) : ReadAloud {

    override fun speak(language: Language, verses: List<Pair<Int, String>>, rate: Float): Flow<ReadAloudEvent> = callbackFlow {
        var tts: TextToSpeech? = null
        tts = TextToSpeech(context) { status ->
            val engine = tts ?: return@TextToSpeech
            val locale = language.locale()
            val available = status == TextToSpeech.SUCCESS && engine.setLanguage(locale) >= TextToSpeech.LANG_AVAILABLE
            if (!available) {
                trySend(ReadAloudEvent.VoiceMissing)
                close()
                return@TextToSpeech
            }
            engine.bestVoice(locale)?.let(engine::setVoice)
            // Scripture is read a little slower than the engine's conversational pace; "1×" means this pace.
            engine.setSpeechRate(rate * READING_PACE)
            val phrased = verses.map { (number, text) -> number to Phrasing.phrases(text) }
            val last = phrased.last().let { (number, phrases) -> "$number.${phrases.lastIndex}" }
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String) {
                    if (utteranceId.startsWith(PAUSE)) return
                    val (verse, phrase) = utteranceId.split('.')
                    if (phrase == "0") trySend(ReadAloudEvent.Speaking(verse.toInt()))
                }
                override fun onDone(utteranceId: String) {
                    if (utteranceId == last) { trySend(ReadAloudEvent.Finished); close() }
                }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String) { close() }
            })
            phrased.forEachIndexed { v, (number, phrases) ->
                phrases.forEachIndexed { i, (phrase, pause) ->
                    val id = "$number.$i"
                    engine.speak(phrase, if (v == 0 && i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, id)
                    if (id != last) engine.playSilentUtterance(pause, TextToSpeech.QUEUE_ADD, PAUSE + id)
                }
            }
        }
        awaitClose {
            tts?.stop()
            tts?.shutdown()
        }
    }

    /**
     * The engine's default voice is often not its most natural one. This picks the highest-quality voice for the
     * language that works offline and is already on the phone, preferring the Indian variant (ta-IN, ml-IN).
     */
    private fun TextToSpeech.bestVoice(locale: Locale): Voice? = voices.orEmpty()
        .filter { it.locale.language == locale.language && !it.isNetworkConnectionRequired && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features }
        .maxWithOrNull(compareBy<Voice> { it.quality }.thenBy { it.locale.country == "IN" }.thenByDescending { it.latency })

    private companion object {
        const val READING_PACE = 0.9f
        const val PAUSE = "pause:"
    }

    private fun Language.locale(): Locale = when (this) {
        Language.Tamil -> Locale.forLanguageTag("ta-IN")
        Language.Malayalam -> Locale.forLanguageTag("ml-IN")
        Language.English -> Locale.ENGLISH
    }
}
