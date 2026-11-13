package com.studynookbible.feature

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource

internal enum class BibleIcon(val drawable: Int) {
    ArrowBack(R.drawable.ic_cartoon_arrowback),
    ArrowForward(R.drawable.ic_cartoon_arrowforward),
    AccountCircle(R.drawable.ic_cartoon_accountcircle),
    Bookmark(R.drawable.ic_cartoon_bookmark),
    BookmarkBorder(R.drawable.ic_cartoon_bookmarkborder),
    Bookmarks(R.drawable.ic_cartoon_bookmarks),
    CheckCircle(R.drawable.ic_cartoon_checkcircle),
    CheckCircleOutline(R.drawable.ic_cartoon_checkcircleoutline),
    ContentCopy(R.drawable.ic_cartoon_contentcopy),
    DateRange(R.drawable.ic_cartoon_daterange),
    Description(R.drawable.ic_cartoon_description),
    FormatColorFill(R.drawable.ic_cartoon_formatcolorfill),
    Home(R.drawable.ic_cartoon_home),
    MenuBook(R.drawable.ic_cartoon_menubook),
    QuestionAnswer(R.drawable.ic_cartoon_questionanswer),
    Search(R.drawable.ic_cartoon_search),
    Settings(R.drawable.ic_cartoon_settings),
    Share(R.drawable.ic_cartoon_share),
    Tune(R.drawable.ic_cartoon_tune),
    Translate(R.drawable.ic_cartoon_translate),
    VerticalSplit(R.drawable.ic_cartoon_verticalsplit),
    ViewColumn(R.drawable.ic_cartoon_viewcolumn);
}

internal object Icons {
    internal object Default {
        val AccountCircle = BibleIcon.AccountCircle
        val Bookmark = BibleIcon.Bookmark
        val BookmarkBorder = BibleIcon.BookmarkBorder
        val Bookmarks = BibleIcon.Bookmarks
        val CheckCircle = BibleIcon.CheckCircle
        val CheckCircleOutline = BibleIcon.CheckCircleOutline
        val ContentCopy = BibleIcon.ContentCopy
        val DateRange = BibleIcon.DateRange
        val Description = BibleIcon.Description
        val FormatColorFill = BibleIcon.FormatColorFill
        val Home = BibleIcon.Home
        val MenuBook = BibleIcon.MenuBook
        val QuestionAnswer = BibleIcon.QuestionAnswer
        val Search = BibleIcon.Search
        val Settings = BibleIcon.Settings
        val Share = BibleIcon.Share
        val Tune = BibleIcon.Tune
        val Translate = BibleIcon.Translate
        val VerticalSplit = BibleIcon.VerticalSplit
        val ViewColumn = BibleIcon.ViewColumn
    }
    internal object AutoMirrored {
        internal object Filled {
            val ArrowBack = BibleIcon.ArrowBack
            val ArrowForward = BibleIcon.ArrowForward
        }
    }
}

@Composable
internal fun Icon(
    image: BibleIcon,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color? = null
) {
    androidx.compose.material3.Icon(
        painter = painterResource(image.drawable),
        contentDescription = contentDescription,
        modifier = modifier,
        tint = Color.Unspecified
    )
}
