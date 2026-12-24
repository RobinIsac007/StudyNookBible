package com.studynookbible.core.domain

import java.io.InputStream
import kotlinx.coroutines.flow.Flow

/** The on-device language model behind Ask the Bible. */
interface ExplanationEngine {
    fun isModelInstalled(): Boolean
    fun modelStatus(): String
    suspend fun importAndVerify(source: InputStream): String
    suspend fun downloadRecommendedModel(onProgress: (Long, Long) -> Unit): String
    suspend fun removeModel()
    /** Streams the reply to [prompt]: each item is the whole reply so far. The model stays loaded for the next prompt; cancelling stops it. */
    fun generate(prompt: String): Flow<String>
    /** Frees the loaded model; the next prompt loads it again. */
    fun release()
}
