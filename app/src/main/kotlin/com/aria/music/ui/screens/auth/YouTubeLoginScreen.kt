package com.aria.music.ui.screens.auth

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Build
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.datastore.preferences.core.edit
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.aria.music.R
import com.aria.music.constants.AccountChannelHandleKey
import com.aria.music.constants.AccountEmailKey
import com.aria.music.constants.AccountNameKey
import com.aria.music.constants.AccountPhotoUrlKey
import com.aria.music.constants.AuthUserKey
import com.aria.music.constants.DataSyncIdKey
import com.aria.music.constants.InnerTubeCookieKey
import com.aria.music.constants.PageIdKey
import com.aria.music.constants.VisitorDataKey
import com.aria.music.data.preferences.dataStore
import com.music.innertube.YouTube
import com.music.innertube.models.AccountInfo
import com.music.innertube.utils.extractBrandPageId
import com.music.innertube.utils.hasYouTubeAuthCookie
import com.music.innertube.utils.normalizeDataSyncId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import timber.log.Timber

// YouTube Music WebView login & cookie extraction ported directly from
// Mochy-Music (https://github.com/realidkroo/Mochy-Music, GPL-3.0).

private const val LOGIN_URL = "https://accounts.google.com/ServiceLogin?continue=https%3A%2F%2Fmusic.youtube.com"

private val YOUTUBE_SESSION_ORIGINS = listOf(
    "https://music.youtube.com",
    "https://www.youtube.com",
    "https://youtube.com",
    "https://accounts.google.com",
    "https://google.com",
)

internal fun isYouTubeMusicOrigin(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val uri = runCatching { java.net.URI(url) }.getOrNull() ?: return false
    val scheme = uri.scheme?.lowercase() ?: return false
    val host = uri.host?.lowercase() ?: return false
    val port = if (uri.port > 0) uri.port else 443
    return scheme == "https" && host == "music.youtube.com" && port == 443
}

/** reads the session ids youtube music keeps in its page config */
private const val READ_CONFIG_JS = """
(function() {
  try {
    var get = function(k) {
      if (window.ytcfg && ytcfg.get) { var v = ytcfg.get(k); if (v !== undefined && v !== null) return String(v); }
      if (window.yt && yt.config_ && yt.config_[k] !== undefined && yt.config_[k] !== null) return String(yt.config_[k]);
      return null;
    };
    return {
      visitorData: get('VISITOR_DATA'),
      dataSyncId: get('DATASYNC_ID'),
      delegatedSessionId: get('DELEGATED_SESSION_ID'),
      sessionIndex: get('SESSION_INDEX')
    };
  } catch (e) { return null; }
})();
"""

internal fun clearWebSession(origins: List<String>) {
    val cm = CookieManager.getInstance()
    origins.forEach { origin ->
        val raw = cm.getCookie(origin).orEmpty()
        raw.split(";").forEach { part ->
            val name = part.substringBefore("=").trim()
            if (name.isNotEmpty()) {
                cm.setCookie(origin, "$name=; Max-Age=0; path=/; Secure")
            }
        }
    }
    cm.flush()
}

private fun WebView.disableForcedDarkening() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(settings, false)
        }
    }
}

private fun WebView.hideAppIdentity() {
    if (WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST)) {
        runCatching {
            WebSettingsCompat.setRequestedWithHeaderOriginAllowList(settings, emptySet())
        }
    }
}

/** Full Material 3 Expressive screen wrapping Mochy's YouTubeLoginWebContent. */
@Composable
fun YouTubeLoginScreen(
    onSignedIn: (AccountInfo?) -> Unit,
    onBack: () -> Unit,
) {
    var currentUrl by remember { mutableStateOf(LOGIN_URL) }
    var loading by remember { mutableStateOf(true) }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = stringResource(R.string.yt_login_title),
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = runCatching { java.net.URI(currentUrl).host }.getOrNull() ?: "accounts.google.com",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(end = 16.dp),
                        )
                    },
                )
                if (loading) {
                    LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        },
    ) { padding ->
        YouTubeLoginWebContent(
            onSignedIn = onSignedIn,
            onExit = onBack,
            onUrlChange = { currentUrl = it },
            onLoadingChange = { loading = it },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        )
    }
}

/** google sign-in in a webview without chrome, once signed in on music.youtube.com it saves the session where the app reads it */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeLoginWebContent(
    onSignedIn: (AccountInfo?) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
    onUrlChange: (String) -> Unit = {},
    onLoadingChange: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnSignedIn by rememberUpdatedState(onSignedIn)
    val currentOnUrlChange by rememberUpdatedState(onUrlChange)
    val currentOnLoadingChange by rememberUpdatedState(onLoadingChange)
    var webView by remember { mutableStateOf<WebView?>(null) }
    var saving by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }

    fun finishLogin(
        view: WebView,
        url: String,
    ) {
        if (saving || finished) return
        val cm = CookieManager.getInstance()
        cm.flush()
        val cookie = cm.getCookie(url) ?: return
        if (!hasYouTubeAuthCookie(cookie)) return
        saving = true
        view.evaluateJavascript(READ_CONFIG_JS) { raw ->
            val config = runCatching { JSONObject(raw) }.getOrNull()
            val visitorData = config?.optString("visitorData")?.trim()?.takeIf { it.isNotBlank() && it != "null" }
            val rawDataSyncId = config?.optString("dataSyncId")?.trim()?.takeIf { it.isNotBlank() && it != "null" }
            val explicitPageId = config?.optString("delegatedSessionId")?.trim()?.takeIf { it.isNotBlank() && it != "null" }
            val authUser = config?.optString("sessionIndex")?.trim()?.takeIf { it.isNotBlank() && it.all(Char::isDigit) }
            val pageId = extractBrandPageId(explicitPageId, rawDataSyncId)
            val normalizedDataSyncId = pageId ?: normalizeDataSyncId(rawDataSyncId)
            scope.launch(Dispatchers.IO) {
                try {
                    // account details need the new session, the app would set these from prefs anyway
                    YouTube.cookie = cookie
                    visitorData?.let { YouTube.visitorData = it }
                    YouTube.dataSyncId = normalizedDataSyncId
                    YouTube.authUser = authUser
                    YouTube.pageId = pageId
                    val info = YouTube.accountInfo().getOrNull()
                        ?: run {
                            delay(600)
                            YouTube.accountInfo().getOrNull()
                        }
                    context.dataStore.edit { settings ->
                        settings[InnerTubeCookieKey] = cookie
                        visitorData?.let { settings[VisitorDataKey] = it }
                        if (rawDataSyncId != null) settings[DataSyncIdKey] = rawDataSyncId else settings.remove(DataSyncIdKey)
                        if (authUser != null) settings[AuthUserKey] = authUser else settings.remove(AuthUserKey)
                        if (pageId != null) settings[PageIdKey] = pageId else settings.remove(PageIdKey)
                        settings[AccountNameKey] = info?.name.orEmpty()
                        settings[AccountEmailKey] = info?.email.orEmpty()
                        settings[AccountChannelHandleKey] = info?.channelHandle.orEmpty()
                        settings[AccountPhotoUrlKey] = info?.thumbnailUrl.orEmpty()
                    }
                    withContext(Dispatchers.Main) {
                        // Session cookies are now stored in DataStore; purge live Google cookies from global WebView storage
                        clearWebSession(YOUTUBE_SESSION_ORIGINS)
                        finished = true
                        currentOnSignedIn(info)
                    }
                } catch (e: Exception) {
                    Timber.e(e, "Saving YouTube login failed")
                    withContext(Dispatchers.Main) {
                        saving = false
                        Toast.makeText(context, context.getString(R.string.yt_login_failed), Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    BackHandler {
        val view = webView
        if (view != null && view.canGoBack() && !saving) view.goBack() else onExit()
    }

    DisposableEffect(Unit) {
        onDispose {
            webView?.apply {
                stopLoading()
                destroy()
            }
            webView = null
        }
    }

    Box(modifier = modifier) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = android.view.ViewGroup.LayoutParams(
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    @Suppress("DEPRECATION")
                    settings.allowFileAccessFromFileURLs = false
                    @Suppress("DEPRECATION")
                    settings.allowUniversalAccessFromFileURLs = false
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    settings.setSupportZoom(true)
                    settings.builtInZoomControls = true
                    settings.displayZoomControls = false
                    // google refuses sign-in from pages that announce themselves as an embedded webview
                    settings.userAgentString = settings.userAgentString.replace("; wv", "")
                    disableForcedDarkening()
                    hideAppIdentity()
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView,
                            request: WebResourceRequest,
                        ): Boolean {
                            val scheme = request.url?.scheme?.lowercase()
                            return scheme != "https" && request.url?.toString() != "about:blank"
                        }

                        override fun onPageStarted(
                            view: WebView,
                            url: String?,
                            favicon: Bitmap?,
                        ) {
                            currentOnLoadingChange(true)
                            url?.let(currentOnUrlChange)
                        }

                        override fun onPageFinished(
                            view: WebView,
                            url: String?,
                        ) {
                            currentOnLoadingChange(false)
                            url?.let(currentOnUrlChange)
                            if (url != null && isYouTubeMusicOrigin(url)) finishLogin(view, url)
                        }
                    }
                    loadUrl(LOGIN_URL)
                    webView = this
                }
            },
        )
        if (saving) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.6f)),
            ) {
                LoadingIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
