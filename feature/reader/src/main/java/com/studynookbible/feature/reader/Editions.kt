package com.studynookbible.feature.reader

import com.studynookbible.core.domain.Edition

/**
 * Which edition the reader opens in. [requested] comes with the link (a saved verse, a Catholic plan);
 * a passage opened without one stays in the reader's language, moving off a Catholic edition because
 * the link uses Protestant numbering.
 */
internal fun resolveEdition(requested: String?, opensPassage: Boolean, current: String?, available: List<Edition>): Edition {
    val now = Edition.of(current)?.takeIf { it in available } ?: Edition.Tamil
    val wanted = Edition.of(requested)?.takeIf { it in available }
    return when {
        wanted == Edition.DouayRheims && now == Edition.Thiruviviliam -> now
        wanted != null -> wanted
        opensPassage && now == Edition.DouayRheims -> Edition.English
        opensPassage && now == Edition.Thiruviviliam -> Edition.Tamil
        else -> now
    }
}
