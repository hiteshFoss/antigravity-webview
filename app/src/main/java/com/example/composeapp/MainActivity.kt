package com.example.composeapp

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.UiModeManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.webkit.JavaScriptReplyProxy
import androidx.webkit.ScriptHandler
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt

private const val DARK_BG_ARGB = 0xFF0E0F12.toInt()
private const val IDLE_TIMEOUT_MS = 2800L
private const val IDLE_OPACITY = 0.55f
private const val NOTIFICATION_CHANNEL_ID = "sandbox_alerts"
private const val EXTRA_TARGET_TAB = "extra_target_tab"
private const val MAX_NOTIF_TITLE_LEN = 100
private const val MAX_NOTIF_BODY_LEN = 240
private const val NOTIF_BRIDGE_NAME = "AgNotifPort"

private val DarkBgColor = Color(0xFF0E0F12)
private val PillSurfaceColor = Color(0xDE161920)
private val PillBorderColor = Color(0x38FFFFFF)
private val ActiveRingColor = Color(0xFF8AB4F8)
private val ALLOWED_PRIVILEGED_ORIGINS = setOf(
    "https://antigravity.google.com",
    "https://gemini.google.com"
)
private val NEXT_NOTIFICATION_ID = AtomicInteger(1000)

private enum class AppTab(
    val url: String,
    val label: String,
    val logoRes: Int
) {
    ANTIGRAVITY(
        url = "https://antigravity.google.com",
        label = "Antigravity",
        logoRes = R.drawable.logo_antigravity
    ),
    GEMINI(
        url = "https://gemini.google.com",
        label = "Gemini",
        logoRes = R.drawable.logo_gemini
    )
}

@Stable
private class TabState {
    var progress by mutableIntStateOf(0)
    var isLoading by mutableStateOf(true)
    var canGoBack by mutableStateOf(false)
}

@Stable
private class PillPosition {
    var x by mutableFloatStateOf(0f)
    var y by mutableFloatStateOf(0f)
    var maxLeftPx by mutableFloatStateOf(0f)
    var maxUpPx by mutableFloatStateOf(0f)
    var maxDownPx by mutableFloatStateOf(0f)

    fun clamp() {
        x = x.coerceIn(-maxLeftPx, 0f)
        y = y.coerceIn(-maxUpPx, maxDownPx)
    }

    fun asIntOffset(): IntOffset = IntOffset(
        x.coerceIn(-maxLeftPx, 0f).roundToInt(),
        y.coerceIn(-maxUpPx, maxDownPx).roundToInt()
    )
}

private val SandboxDarkColors = darkColorScheme(
    primary = Color(0xFF8AB4F8),
    onPrimary = Color(0xFF062E6F),
    background = DarkBgColor,
    onBackground = Color(0xFFE6E8EC),
    surface = Color(0xFF16181D),
    onSurface = Color(0xFFE6E8EC),
    surfaceVariant = Color(0xFF22252D),
    onSurfaceVariant = Color(0xFFA8B0BD)
)

// Injected once at true document_start on allowed Google origins via WebViewCompat.addDocumentStartJavaScript.
// Uses adoptedStyleSheets when supported, omits animation-iteration-count:1 so loading spinners still run,
// debounces visualViewport resize events, and bridges window.Notification over WebMessagePort.
private const val DOCUMENT_START_JS = """
(function() {
  if (window.__agRuntimeInstalled) return;
  window.__agRuntimeInstalled = true;

  var REDUCED_CSS =
    '*,*::before,*::after{' +
      'animation-duration:0.001ms!important;' +
      'transition-duration:0.001ms!important;' +
      'scroll-behavior:auto!important;' +
    '}';

  function installReducedMotionCss() {
    try {
      if (document.adoptedStyleSheets && typeof CSSStyleSheet === 'function') {
        var sheet = new CSSStyleSheet();
        sheet.replaceSync(REDUCED_CSS);
        document.adoptedStyleSheets = document.adoptedStyleSheets.concat([sheet]);
        return;
      }
    } catch (_) {}
    try {
      if (document.head && !document.getElementById('__ag_reduced_motion')) {
        var st = document.createElement('style');
        st.id = '__ag_reduced_motion';
        st.textContent = REDUCED_CSS;
        document.head.appendChild(st);
      }
    } catch (_) {}
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', installReducedMotionCss, { once: true });
  } else {
    installReducedMotionCss();
  }

  try {
    var origMatchMedia = window.matchMedia && window.matchMedia.bind(window);
    if (origMatchMedia) {
      window.matchMedia = function(query) {
        var res = origMatchMedia(query);
        var q = String(query || '').replace(/\s+/g, '').toLowerCase();
        var isSimpleReduce = q === '(prefers-reduced-motion:reduce)' || q === 'prefers-reduced-motion:reduce';
        var isSimpleNoPref = q === '(prefers-reduced-motion:no-preference)' || q === 'prefers-reduced-motion:no-preference';
        if (!isSimpleReduce && !isSimpleNoPref) return res;
        var overrideVal = isSimpleReduce;
        try {
          return new Proxy(res, {
            get: function(target, prop) {
              if (prop === 'matches') return overrideVal;
              var val = Reflect.get(target, prop);
              return typeof val === 'function' ? val.bind(target) : val;
            }
          });
        } catch (_) {
          return res;
        }
      };
    }
  } catch (_) {}

  var port = window.$NOTIF_BRIDGE_NAME;
  if (port && window === window.top) {
    var currentPerm = 'default';
    var pendingResolvers = [];

    port.onmessage = function(ev) {
      var msg = String(ev && ev.data || '');
      if (msg.indexOf('perm:') === 0) {
        currentPerm = msg.slice(5);
        while (pendingResolvers.length > 0) {
          try { pendingResolvers.shift()(currentPerm); } catch (_) {}
        }
      }
    };
    try { port.postMessage(JSON.stringify({ type: 'sync' })); } catch (_) {}

    var SandboxedNotification = function(title, options) {
      var opts = options || {};
      this.title = String(title || '');
      this.body = opts.body ? String(opts.body) : '';
      this.tag = opts.tag ? String(opts.tag) : '';
      try {
        port.postMessage(JSON.stringify({
          type: 'notify',
          title: this.title,
          body: this.body,
          tag: this.tag
        }));
      } catch (_) {}
    };
    Object.defineProperty(SandboxedNotification, 'permission', {
      get: function() { return currentPerm; }
    });
    SandboxedNotification.requestPermission = function(cb) {
      return new Promise(function(resolve) {
        if (currentPerm === 'granted') {
          if (cb) try { cb(currentPerm); } catch (_) {}
          resolve(currentPerm);
          return;
        }
        pendingResolvers.push(function(res) {
          if (cb) try { cb(res); } catch (_) {}
          resolve(res);
        });
        try { port.postMessage(JSON.stringify({ type: 'request' })); }
        catch (_) { resolve(currentPerm); }
      });
    };
    SandboxedNotification.prototype.close = function() {};
    window.Notification = SandboxedNotification;
  }

  var nudgeTimer = null;
  function nudgeActive(delayMs) {
    if (nudgeTimer) clearTimeout(nudgeTimer);
    nudgeTimer = setTimeout(function() {
      var el = document.activeElement;
      if (!el || el === document.body || el === document.documentElement) return;
      if (el.tagName === 'INPUT' || el.tagName === 'TEXTAREA' || el.isContentEditable) {
        requestAnimationFrame(function() {
          try { el.scrollIntoView({ block: 'nearest', inline: 'nearest' }); } catch (_) {}
        });
      }
    }, delayMs);
  }
  window.addEventListener('focusin', function() { nudgeActive(180); }, true);
  if (window.visualViewport) {
    window.visualViewport.addEventListener('resize', function() { nudgeActive(80); });
  }
})();
"""

class MainActivity : ComponentActivity() {
    private var requestedTabState by mutableStateOf<AppTab?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ensureNotificationChannel(this)
        handleTargetTabIntent(intent)

        // Force app-wide dark mode so WebView always sends prefers-color-scheme: dark.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(UiModeManager::class.java)
                ?.setApplicationNightMode(UiModeManager.MODE_NIGHT_YES)
        }

        val darkBar = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = darkBar, navigationBarStyle = darkBar)

        setContent {
            MaterialTheme(colorScheme = SandboxDarkColors) {
                SandboxedMultiApp(
                    requestedTab = requestedTabState,
                    onConsumeRequestedTab = { requestedTabState = null }
                )
            }
        }
    }

    override fun onPause() {
        super.onPause()
        // Persist sandboxed Google auth cookies promptly before the OS suspends the process.
        CookieManager.getInstance().flush()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleTargetTabIntent(intent)
    }

    private fun handleTargetTabIntent(intent: Intent?) {
        val raw = intent?.getStringExtra(EXTRA_TARGET_TAB) ?: return
        requestedTabState = runCatching { AppTab.valueOf(raw) }.getOrNull()
    }
}

@Composable
private fun SandboxedMultiApp(
    requestedTab: AppTab?,
    onConsumeRequestedTab: () -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val density = LocalDensity.current
    val hostView = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    var activeTab by remember { mutableStateOf(AppTab.ANTIGRAVITY) }
    var isPillExpanded by remember { mutableStateOf(false) }
    val pillPosition = remember { PillPosition() }
    val interactionChannel = remember { kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.CONFLATED) }

    // Per-tab WebView and isolated @Stable state (Gemini loads lazily on first switch).
    val webViews = remember { mutableStateMapOf<AppTab, WebView>() }
    val tabStates = remember {
        mapOf(
            AppTab.ANTIGRAVITY to TabState(),
            AppTab.GEMINI to TabState()
        )
    }
    val scriptHandlers = remember { mutableListOf<ScriptHandler>() }
    val replyProxies = remember { mutableMapOf<AppTab, JavaScriptReplyProxy>() }

    var popupWebView by remember { mutableStateOf<WebView?>(null) }
    var popupHost by remember { mutableStateOf("External window") }
    var popupIsHttps by remember { mutableStateOf(false) }
    var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }

    fun currentNotificationPermissionString(): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = appContext.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            return if (granted) "granted" else "default"
        }
        return "granted"
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val state = if (granted) "granted" else "denied"
        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
            replyProxies.values.forEach { proxy ->
                runCatching { proxy.postMessage("perm:$state") }
            }
        }
    }

    // Request Android 13+ notification permission once on startup if not yet granted.
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            appContext.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val fileChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
        pendingFileCallback?.onReceiveValue(uris)
        pendingFileCallback = null
    }

    fun tickHaptic() {
        hostView.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    fun notifyInteraction() {
        interactionChannel.trySend(Unit)
    }

    fun closePopup() {
        val current = popupWebView
        popupWebView = null
        popupHost = "External window"
        popupIsHttps = false
        current?.let(::detachAndDestroyWebView)
    }

    fun requestAppNotificationPermission() {
        mainHandler.post {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
                    replyProxies.values.forEach { proxy ->
                        runCatching { proxy.postMessage("perm:granted") }
                    }
                }
            }
        }
    }

    fun createWebViewForTab(tab: AppTab): WebView {
        val state = tabStates.getValue(tab)
        lateinit var webView: WebView
        webView = WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            configureSandboxedWebView(this)

            // Origin-scoped document_start script and WebMessagePort bridge (immune to cross-origin iframes).
            if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                scriptHandlers += WebViewCompat.addDocumentStartJavaScript(
                    this,
                    DOCUMENT_START_JS,
                    ALLOWED_PRIVILEGED_ORIGINS
                )
            }
            if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
                WebViewCompat.addWebMessageListener(
                    this,
                    NOTIF_BRIDGE_NAME,
                    ALLOWED_PRIVILEGED_ORIGINS
                ) { _, message, sourceOrigin, isMainFrame, replyProxy ->
                    if (!isMainFrame || sourceOrigin.toString() !in ALLOWED_PRIVILEGED_ORIGINS) return@addWebMessageListener
                    replyProxies[tab] = replyProxy
                    val payload = runCatching { JSONObject(message.data ?: "{}") }.getOrNull() ?: return@addWebMessageListener
                    when (payload.optString("type")) {
                        "sync" -> runCatching {
                            replyProxy.postMessage("perm:${currentNotificationPermissionString()}")
                        }
                        "request" -> requestAppNotificationPermission()
                        "notify" -> postSandboxedNotification(
                            context = appContext,
                            tab = tab,
                            title = payload.optString("title"),
                            body = payload.optString("body"),
                            tag = payload.optString("tag")
                        )
                    }
                }
            }

            webViewClient = createSandboxedWebViewClient(
                onUrlUpdated = { _ -> state.canGoBack = this.canGoBack() },
                onLoadingChanged = { loading ->
                    state.isLoading = loading
                    state.canGoBack = this.canGoBack()
                },
                onRendererCrashed = {
                    // Recover cleanly from Chromium renderer OOM kills instead of crashing the app.
                    webViews.remove(tab)
                    replyProxies.remove(tab)
                    detachAndDestroyWebView(webView)
                    if (activeTab == tab) {
                        val recreated = createWebViewForTab(tab)
                        webViews[tab] = recreated
                    }
                }
            )
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    state.progress = newProgress
                }

                override fun onShowFileChooser(
                    webView: WebView?,
                    filePathCallback: ValueCallback<Array<Uri>>?,
                    fileChooserParams: FileChooserParams?
                ): Boolean {
                    pendingFileCallback?.onReceiveValue(null)
                    pendingFileCallback = filePathCallback
                    val intent = fileChooserParams?.createIntent()
                        ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            type = "*/*"
                        }
                    return try {
                        fileChooserLauncher.launch(intent)
                        true
                    } catch (_: Exception) {
                        pendingFileCallback = null
                        false
                    }
                }

                override fun onCreateWindow(
                    view: WebView?,
                    isDialog: Boolean,
                    isUserGesture: Boolean,
                    resultMsg: Message?
                ): Boolean {
                    if (!isUserGesture) return false
                    val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false

                    val child = WebView(context).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        configureSandboxedWebView(this)
                        webViewClient = createSandboxedWebViewClient(
                            onUrlUpdated = { url ->
                                val parsed = Uri.parse(url)
                                val host = parsed.host?.takeIf { it.isNotBlank() }
                                popupIsHttps = SandboxPolicy.isValidHttpsUrl(url) && host != null
                                popupHost = host ?: "External window"
                            },
                            onLoadingChanged = {},
                            onRendererCrashed = { closePopup() }
                        )
                        webChromeClient = object : WebChromeClient() {
                            override fun onCloseWindow(window: WebView?) {
                                closePopup()
                            }
                        }
                    }
                    closePopup()
                    popupHost = "External window"
                    popupIsHttps = false
                    transport.webView = child
                    resultMsg.sendToTarget()
                    popupWebView = child
                    return true
                }

                override fun onCloseWindow(window: WebView?) {
                    if (window === popupWebView) {
                        closePopup()
                    }
                }
            }
            loadUrl(tab.url)
        }
        state.isLoading = true
        return webView
    }

    fun getOrCreateWebView(tab: AppTab): WebView {
        webViews[tab]?.let { return it }
        return createWebViewForTab(tab).also { webViews[tab] = it }
    }

    // Forward Activity pause/resume to WebViews so background JS timers stop when the app leaves foreground.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    webViews.values.forEach { it.onPause() }
                    popupWebView?.onPause()
                }
                Lifecycle.Event.ON_RESUME -> {
                    webViews.values.forEach { it.onResume() }
                    popupWebView?.onResume()
                }
                Lifecycle.Event.ON_STOP -> CookieManager.getInstance().flush()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Create Antigravity immediately; Gemini stays lazy until switched to (or opened via notification).
    DisposableEffect(Unit) {
        getOrCreateWebView(AppTab.ANTIGRAVITY)
        onDispose {
            pendingFileCallback?.onReceiveValue(null)
            pendingFileCallback = null
            closePopup()
            if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                scriptHandlers.forEach { runCatching { it.remove() } }
            }
            scriptHandlers.clear()
            replyProxies.clear()
            webViews.values.forEach(::detachAndDestroyWebView)
            webViews.clear()
        }
    }

    fun switchTo(target: AppTab) {
        isPillExpanded = false
        notifyInteraction()
        if (target == activeTab) return
        tickHaptic()
        getOrCreateWebView(target)
        activeTab = target
    }

    // Route notification taps straight to the originating tab inside this app.
    LaunchedEffect(requestedTab) {
        if (requestedTab != null) {
            isPillExpanded = false
            notifyInteraction()
            getOrCreateWebView(requestedTab)
            activeTab = requestedTab
            onConsumeRequestedTab()
        }
    }

    TabBackHandler(
        isPillExpanded = isPillExpanded,
        activeTabState = tabStates.getValue(activeTab),
        onCollapsePill = {
            isPillExpanded = false
            notifyInteraction()
        },
        onWebViewBack = { webViews[activeTab]?.goBack() }
    )

    // Regular Box + onSizeChanged avoids SubcomposeLayout recompositions during IME animations.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBgColor)
            .statusBarsPadding()
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            .onSizeChanged { size ->
                val pillMarginX = with(density) { 68.dp.toPx() }
                val pillTopBound = with(density) { 280.dp.toPx() }
                val pillBottomSlack = with(density) { 100.dp.toPx() }
                pillPosition.maxLeftPx = (size.width - pillMarginX).coerceAtLeast(0f)
                pillPosition.maxUpPx = (size.height - pillTopBound).coerceAtLeast(0f)
                pillPosition.maxDownPx = pillBottomSlack.coerceAtMost((size.height * 0.35f).coerceAtLeast(0f))
                pillPosition.clamp()
            }
    ) {
        // Instant zero-overhead tab switching via View.VISIBLE / View.GONE (keeps sessions & scroll alive).
        webViews.forEach { (tab, webView) ->
            key(tab) {
                val targetVisibility = if (tab == activeTab) View.VISIBLE else View.GONE
                AndroidView(
                    factory = { webView },
                    update = { view ->
                        if (view.visibility != targetVisibility) {
                            view.visibility = targetVisibility
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Isolated progress bar leaf reads TabState inside its own scope + draw lambda.
        TopProgressBar(tabState = tabStates.getValue(activeTab))

        // Transparent dismiss layer when the switcher pill is expanded.
        if (isPillExpanded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(interactionSource = null, indication = null) {
                        isPillExpanded = false
                        notifyInteraction()
                    }
            )
        }

        // Isolated IME-aware + idle-aware leaf so keyboard frames and idle timer never recompose WebViews.
        KeyboardAwareSwitcher(
            activeTab = activeTab,
            expanded = isPillExpanded,
            pillPosition = pillPosition,
            interactionChannel = interactionChannel,
            onKeyboardOpened = { isPillExpanded = false },
            onTapCollapsed = {
                tickHaptic()
                notifyInteraction()
                isPillExpanded = true
            },
            onSelectTab = { selected ->
                if (selected == activeTab) {
                    tickHaptic()
                    isPillExpanded = false
                    notifyInteraction()
                } else {
                    switchTo(selected)
                }
            }
        )
    }

    val activePopup = popupWebView
    if (activePopup != null) {
        key(activePopup) {
            Dialog(
                onDismissRequest = { closePopup() },
                properties = DialogProperties(
                    usePlatformDefaultWidth = false,
                    decorFitsSystemWindows = false
                )
            ) {
                BackHandler {
                    if (activePopup.canGoBack()) {
                        activePopup.goBack()
                    } else {
                        closePopup()
                    }
                }
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(12.dp),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (popupIsHttps) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_lock),
                                    contentDescription = "HTTPS verified",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                text = popupHost,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { closePopup() }) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_close),
                                    contentDescription = "Close popup"
                                )
                            }
                        }
                        HorizontalDivider(thickness = 0.5.dp)
                        AndroidView(
                            factory = { activePopup },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TabBackHandler(
    isPillExpanded: Boolean,
    activeTabState: TabState,
    onCollapsePill: () -> Unit,
    onWebViewBack: () -> Unit
) {
    BackHandler(enabled = isPillExpanded || activeTabState.canGoBack) {
        if (isPillExpanded) {
            onCollapsePill()
        } else if (activeTabState.canGoBack) {
            onWebViewBack()
        }
    }
}

@Composable
private fun BoxScope.TopProgressBar(tabState: TabState) {
    val showBar by remember(tabState) {
        derivedStateOf { tabState.isLoading && tabState.progress in 1..99 }
    }
    if (showBar) {
        LinearProgressIndicator(
            progress = { tabState.progress / 100f },
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .align(Alignment.TopCenter)
        )
    }
}

@Composable
private fun BoxScope.KeyboardAwareSwitcher(
    activeTab: AppTab,
    expanded: Boolean,
    pillPosition: PillPosition,
    interactionChannel: kotlinx.coroutines.channels.Channel<Unit>,
    onKeyboardOpened: () -> Unit,
    onTapCollapsed: () -> Unit,
    onSelectTab: (AppTab) -> Unit
) {
    val density = LocalDensity.current
    val ime = WindowInsets.ime
    val isKeyboardOpen by remember(ime, density) {
        derivedStateOf { ime.getBottom(density) > 0 }
    }
    var isDragging by remember { mutableStateOf(false) }
    var isIdle by remember { mutableStateOf(false) }

    // Ensure expanded dismiss overlay clears immediately when the keyboard appears.
    LaunchedEffect(isKeyboardOpen) {
        if (isKeyboardOpen && expanded) {
            onKeyboardOpened()
        }
    }

    // Idle timer lives inside this leaf so idle state ticks never recompose the WebView container.
    LaunchedEffect(expanded, isDragging, isKeyboardOpen) {
        if (expanded || isDragging || isKeyboardOpen) {
            isIdle = false
        } else {
            while (true) {
                isIdle = false
                delay(IDLE_TIMEOUT_MS)
                if (interactionChannel.tryReceive().isSuccess) {
                    continue
                }
                isIdle = true
                interactionChannel.receive()
            }
        }
    }

    if (isKeyboardOpen) return

    val dragModifier = remember(pillPosition) {
        Modifier.pointerInput(Unit) {
            detectDragGestures(
                onDragStart = {
                    isDragging = true
                    interactionChannel.trySend(Unit)
                },
                onDragEnd = {
                    isDragging = false
                    interactionChannel.trySend(Unit)
                },
                onDragCancel = {
                    isDragging = false
                    interactionChannel.trySend(Unit)
                },
                onDrag = { change, dragAmount ->
                    change.consume()
                    pillPosition.x = (pillPosition.x + dragAmount.x).coerceIn(-pillPosition.maxLeftPx, 0f)
                    pillPosition.y = (pillPosition.y + dragAmount.y).coerceIn(-pillPosition.maxUpPx, pillPosition.maxDownPx)
                }
            )
        }
    }

    SwitcherPill(
        activeTab = activeTab,
        expanded = expanded,
        idle = isIdle,
        onTapCollapsed = onTapCollapsed,
        onSelectTab = onSelectTab,
        onCollapse = {
            if (expanded) {
                onSelectTab(activeTab)
            }
        },
        dragModifier = dragModifier,
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(end = 10.dp, bottom = 118.dp)
            .offset { pillPosition.asIntOffset() }
    )
}

@Composable
private fun SwitcherPill(
    activeTab: AppTab,
    expanded: Boolean,
    idle: Boolean,
    onTapCollapsed: () -> Unit,
    onSelectTab: (AppTab) -> Unit,
    onCollapse: () -> Unit,
    dragModifier: Modifier,
    modifier: Modifier = Modifier
) {
    // Fixed 3-slot vertical frame (0,2 top / 0,1 middle / 0,0 bottom = 48x144dp).
    // Only the visible pill/target inside attaches touch/drag so empty slots pass touches through.
    Box(modifier = modifier.size(width = 48.dp, height = 144.dp)) {
        if (!expanded) {
            // Collapsed state always occupies middle slot (0,1).
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(44.dp)
                    .clip(CircleShape)
                    .then(dragModifier)
                    .clickable(interactionSource = null, indication = null) { onTapCollapsed() }
            ) {
                if (idle) {
                    Image(
                        painter = painterResource(id = R.drawable.idle_circle),
                        contentDescription = "Switch app (${activeTab.label})",
                        alpha = IDLE_OPACITY,
                        modifier = Modifier.size(24.dp)
                    )
                } else {
                    Surface(
                        shape = CircleShape,
                        color = PillSurfaceColor,
                        border = BorderStroke(1.dp, PillBorderColor),
                        shadowElevation = 4.dp,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Image(
                                painter = painterResource(id = activeTab.logoRes),
                                contentDescription = "Switch app (${activeTab.label})",
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        } else {
            // Antigravity active -> BottomCenter puts Antigravity at (0,1) & Gemini at (0,0).
            // Gemini active      -> TopCenter puts Antigravity at (0,2) & Gemini at (0,1).
            val capsuleAlign = if (activeTab == AppTab.ANTIGRAVITY) {
                Alignment.BottomCenter
            } else {
                Alignment.TopCenter
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = PillSurfaceColor,
                border = BorderStroke(1.dp, PillBorderColor),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(capsuleAlign)
                    .width(48.dp)
                    .then(dragModifier)
                    .clickable(interactionSource = null, indication = null) { onCollapse() }
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                ) {
                    AppTab.entries.forEach { tab ->
                        val isSelected = tab == activeTab
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) Color(0x288AB4F8) else Color.Transparent
                                )
                                .then(
                                    if (isSelected) {
                                        Modifier.border(1.2.dp, ActiveRingColor, CircleShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable(interactionSource = null, indication = null) { onSelectTab(tab) }
                        ) {
                            Image(
                                painter = painterResource(id = tab.logoRes),
                                contentDescription = tab.label,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun postSandboxedNotification(
    context: Context,
    tab: AppTab,
    title: String?,
    body: String?,
    tag: String?
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) {
        return
    }

    ensureNotificationChannel(context)
    val launchIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(EXTRA_TARGET_TAB, tab.name)
    }
    val pendingIntent = PendingIntent.getActivity(
        context,
        tab.ordinal,
        launchIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val safeTitle = title?.trim()?.takeIf { it.isNotEmpty() }?.take(MAX_NOTIF_TITLE_LEN) ?: tab.label
    val safeBody = body?.trim()?.takeIf { it.isNotEmpty() }?.take(MAX_NOTIF_BODY_LEN)
        ?: "New update in ${tab.label}"
    val notifId = if (!tag.isNullOrBlank()) tag.hashCode() else NEXT_NOTIFICATION_ID.getAndIncrement()

    val notification = Notification.Builder(context, NOTIFICATION_CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle(safeTitle)
        .setContentText(safeBody)
        .setAutoCancel(true)
        .setContentIntent(pendingIntent)
        .build()

    context.getSystemService(NotificationManager::class.java)?.notify(notifId, notification)
}

private fun ensureNotificationChannel(context: Context) {
    val manager = context.getSystemService(NotificationManager::class.java) ?: return
    if (manager.getNotificationChannel(NOTIFICATION_CHANNEL_ID) == null) {
        val channel = NotificationChannel(
            NOTIFICATION_CHANNEL_ID,
            "Chat Alerts",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Notifications from Antigravity and Gemini"
        }
        manager.createNotificationChannel(channel)
    }
}

private fun detachAndDestroyWebView(webView: WebView) {
    (webView.parent as? ViewGroup)?.removeView(webView)
    webView.stopLoading()
    webView.webChromeClient = null
    if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
        runCatching { WebViewCompat.removeWebMessageListener(webView, NOTIF_BRIDGE_NAME) }
    }
    webView.removeAllViews()
    webView.destroy()
}

@SuppressLint("SetJavaScriptEnabled")
@Suppress("DEPRECATION")
private fun configureSandboxedWebView(webView: WebView) {
    webView.isFocusable = true
    webView.isFocusableInTouchMode = true
    webView.setBackgroundColor(DARK_BG_ARGB)

    CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)

    webView.settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        setSupportMultipleWindows(true)
        javaScriptCanOpenWindowsAutomatically = false
        loadWithOverviewMode = true
        useWideViewPort = true
        builtInZoomControls = true
        displayZoomControls = false
        allowFileAccess = false
        allowContentAccess = false
        setGeolocationEnabled(false)
        mediaPlaybackRequiresUserGesture = true
        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        safeBrowsingEnabled = true
        cacheMode = WebSettings.LOAD_DEFAULT

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
                WebSettingsCompat.setAlgorithmicDarkeningAllowed(this, true)
            } else {
                isAlgorithmicDarkeningAllowed = true
            }
        } else if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK)) {
            WebSettingsCompat.setForceDark(this, WebSettingsCompat.FORCE_DARK_ON)
        }

        userAgentString = SandboxPolicy.sanitizeUserAgent(userAgentString)
    }
}

private fun createSandboxedWebViewClient(
    onUrlUpdated: (String) -> Unit,
    onLoadingChanged: (Boolean) -> Unit,
    onRendererCrashed: () -> Unit
): WebViewClient {
    return object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
            val uri = request?.url ?: return true
            val urlString = uri.toString()

            // Keep all HTTPS navigation (including Workspace SSO bounces) inside this sandboxed WebView;
            // privileged script/notification bridges remain strictly origin-locked to Antigravity & Gemini.
            if (SandboxPolicy.isValidHttpsUrl(urlString)) {
                return false
            }

            // If a page tries an intent:// handoff (e.g., to Chrome/GMS), keep any valid HTTPS fallback inside WebView.
            val fallback = SandboxPolicy.extractHttpsFallback(urlString)
            if (fallback != null) {
                view?.loadUrl(fallback)
            }

            // Block external app/browser/account handoffs.
            return true
        }

        override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
            if (url != null) onUrlUpdated(url)
        }

        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            if (url != null) onUrlUpdated(url)
            onLoadingChanged(true)
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            if (url != null) onUrlUpdated(url)
            onLoadingChanged(false)
        }

        override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
            onRendererCrashed()
            return true
        }
    }
}
