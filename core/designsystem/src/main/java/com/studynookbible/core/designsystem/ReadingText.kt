package com.studynookbible.core.designsystem

import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/** Line height for Scripture text from the user's size and spacing preferences. */
fun readingLineHeight(fontSize: Int, lineSpacing: Int): TextUnit = (fontSize + lineSpacing + 6).sp
