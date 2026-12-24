package com.studynookbible.feature.assistant.setup

import androidx.annotation.StringRes
import java.io.InputStream

internal enum class Work { Downloading, Importing, Removing }

internal data class SetupState(
    val installed: Boolean = false,
    val status: String = "",
    val work: Work? = null,
    val downloaded: Long = 0,
    val total: Long = 0,
    /** The outcome of the last action, with the error's own words when it failed. */
    @StringRes val notice: Int? = null,
    val detail: String = "",
) {
    val progress get() = if (total > 0) (downloaded.toFloat() / total).coerceIn(0f, 1f) else 0f
}

internal sealed interface SetupIntent {
    data object Download : SetupIntent
    data object Cancel : SetupIntent
    data class Import(val file: InputStream) : SetupIntent
    data object Remove : SetupIntent
}
