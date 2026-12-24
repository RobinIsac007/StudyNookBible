package com.studynookbible.feature

import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import com.studynookbible.core.designsystem.AppIcon
import com.studynookbible.core.designsystem.Icon
import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

internal enum class CatholicBibleEdition(
    val route: String,
    @StringRes val title: Int,
    val translation: String,
    val booksUrl: String
) {
    Tamil(
        "catholicBible/tamil",
        R.string.catholic_tamil,
        "Thiruviviliam",
        "https://bible.catholicgallery.org/ecu-tamil/"
    ),
    Malayalam(
        "catholicBible/malayalam",
        R.string.catholic_malayalam,
        "POC Bible",
        "https://www.pocbible.com/"
    );

    private val host = Uri.parse(booksUrl).host

    fun allows(uri: Uri): Boolean =
        uri.scheme == "https" && uri.host == host && (uri.port == -1 || uri.port == 443)
}

@Composable
internal fun CatholicBibleScreen(edition: CatholicBibleEdition, onExit: () -> Unit) {
    var webView by remember { mutableStateOf<WebView?>(null) }
    var currentPage by rememberSaveable(edition) { mutableStateOf(edition.booksUrl) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }

    val goBack = {
        val reader = webView
        if (reader != null && reader.canGoBack()) reader.goBack() else onExit()
    }
    BackHandler(onBack = goBack)

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = goBack) { Icon(AppIcon.ArrowBack, stringResource(R.string.back)) }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(edition.title), style = MaterialTheme.typography.titleMedium)
                    Text(edition.translation, style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick = { webView?.loadUrl(edition.booksUrl) }) {
                    Text(stringResource(R.string.catholic_books))
                }
            }
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())

            Box(Modifier.weight(1f).fillMaxWidth()) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context ->
                        WebView(context).apply {
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            settings.builtInZoomControls = true
                            settings.displayZoomControls = false
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView,
                                    request: WebResourceRequest
                                ): Boolean = !edition.allows(request.url)

                                override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                                    if (!edition.allows(Uri.parse(url))) {
                                        view.stopLoading()
                                        loading = false
                                        failed = true
                                        return
                                    }
                                    currentPage = url
                                    loading = true
                                    failed = false
                                }

                                override fun onPageFinished(view: WebView, url: String) {
                                    if (url == currentPage) loading = false
                                }

                                override fun onReceivedError(
                                    view: WebView, request: WebResourceRequest, error: WebResourceError
                                ) {
                                    if (request.isForMainFrame) {
                                        loading = false
                                        failed = true
                                    }
                                }

                                override fun onReceivedHttpError(
                                    view: WebView, request: WebResourceRequest, errorResponse: WebResourceResponse
                                ) {
                                    if (request.isForMainFrame) {
                                        loading = false
                                        failed = true
                                    }
                                }
                            }
                            webView = this
                            loadUrl(currentPage)
                        }
                    },
                    onReset = null,
                    onRelease = { view ->
                        webView = null
                        view.stopLoading()
                        view.destroy()
                    },
                    update = { it.visibility = if (failed) View.INVISIBLE else View.VISIBLE }
                )
                if (failed) {
                    Column(
                        Modifier.align(Alignment.Center).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(stringResource(R.string.catholic_failed), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.catholic_failed_line), textAlign = TextAlign.Center)
                        Button(onClick = { webView?.loadUrl(currentPage) }) { Text(stringResource(R.string.try_again)) }
                    }
                }
            }
        }
    }
}
