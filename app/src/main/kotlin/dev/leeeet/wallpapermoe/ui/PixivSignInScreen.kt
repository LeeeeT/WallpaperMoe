package dev.leeeet.wallpapermoe.ui

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Color
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import dev.leeeet.wallpapermoe.R
import dev.leeeet.wallpapermoe.source.Pixiv
import kotlinx.coroutines.launch

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PixivSignInScreen(model: MoeViewModel, back: () -> Unit) {
    val verifier = rememberSaveable { Pixiv.verifier() }
    val address = remember(verifier) { model.pixivLoginUrl(verifier) }
    val scope = rememberCoroutineScope()
    var web by remember { mutableStateOf<WebView?>(null) }
    var loading by remember { mutableStateOf(true) }
    var signingIn by remember { mutableStateOf(false) }
    var canGoBack by remember { mutableStateOf(false) }

    BackHandler(enabled = canGoBack && !signingIn) { web?.goBack() }
    Scaffold(
        containerColor = pageColor,
        snackbarHost = { SnackbarHost(LocalSnackbar.current) },
        topBar = {
            TopAppBar(
                colors = pageBarColors(),
                title = { Text(stringResource(R.string.pixiv_sign_in)) },
                navigationIcon = { IconAction(R.drawable.ic_close, stringResource(R.string.action_cancel), onClick = back) },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
            AndroidView(
                factory = { context ->
                    WebView(context).apply {
                        setBackgroundColor(Color.TRANSPARENT)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.userAgentString = settings.userAgentString.replace(WEBVIEW_VERSION, "")
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                val url = request.url
                                return when (url.scheme) {
                                    "https", "http" -> false
                                    "pixiv" -> {
                                        val code = url.getQueryParameter("code")
                                        if (code != null && !signingIn) {
                                            signingIn = true
                                            scope.launch {
                                                if (model.signInToPixiv(code, verifier)) {
                                                    back()
                                                } else {
                                                    signingIn = false
                                                    view.loadUrl(address)
                                                }
                                            }
                                        }
                                        true
                                    }
                                    else -> true
                                }
                            }

                            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                                loading = true
                            }

                            override fun onPageFinished(view: WebView, url: String?) {
                                loading = false
                            }

                            override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
                                canGoBack = view.canGoBack()
                            }
                        }
                        loadUrl(address)
                        web = this
                    }
                },
                onRelease = WebView::destroy,
                modifier = Modifier.fillMaxSize().alpha(if (signingIn) 0f else 1f),
            )
            if (signingIn) {
                LoadingIndicator(Modifier.align(Alignment.Center))
            } else if (loading) {
                LinearWavyProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter))
            }
        }
    }
}

private val WEBVIEW_VERSION = Regex("""Version/\d+\.\d+\s""")
