package com.studynookbible.core.designsystem

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** From this width (tablets, unfolded phones, landscape) the tabs sit in a rail at the side. */
val RailWidth = 600.dp

/** The widest a column of text should be, so lines stay easy to follow. */
val ReadableWidth = 680.dp

/** Fills the width up to [max], centred: on a phone nothing changes, on a tablet lines stay readable. */
fun Modifier.readableWidth(max: Dp = ReadableWidth): Modifier =
    fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = max).fillMaxWidth()
