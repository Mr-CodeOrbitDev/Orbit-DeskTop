package com.desktop11.cloud

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private enum class State { CHECKING, OFF, STARTING, ON, STOPPING }
    private enum class Mode { NONE, CLOUD, DEMO }

    private lateinit var root: FrameLayout
    private lateinit var web: WebView
    private lateinit var panel: View
    private lateinit var statusText: TextView
    private lateinit var hintText: TextView
    private lateinit var progress: ProgressBar
    private lateinit var btnOn: Button
    private lateinit var btnOpen: Button
    private lateinit var btnOff: Button
    private lateinit var btnDemo: Button

    private val ui = Handler(Looper.getMainLooper())
    private val io: ExecutorService = Executors.newSingleThreadExecutor()

    private var state = State.CHECKING
    private var mode = Mode.NONE
    private var token = 0
    private var lastBack = 0L

    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var pendingWebPermission: PermissionRequest? = null

    private val filePicker =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
            fileCallback?.onReceiveValue(
                WebChromeClient.FileChooserParams.parseResult(res.resultCode, res.data)
            )
            fileCallback = null
        }

    private val webPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            val req = pendingWebPermission
            pendingWebPermission = null
            if (req != null) {
                val allowed = req.resources.filter { r ->
                    when (r) {
                        PermissionRequest.RESOURCE_AUDIO_CAPTURE ->
                            has(android.Manifest.permission.RECORD_AUDIO)
                        PermissionRequest.RESOURCE_VIDEO_CAPTURE ->
                            has(android.Manifest.permission.CAMERA)
                        else -> true
                    }
                }
                if (allowed.isEmpty()) req.deny() else req.grant(allowed.toTypedArray())
            }
        }

    private val termuxPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                launchStart()
            } else {
                setState(State.OFF)
                showHint(getString(R.string.err_permission))
            }
        }

    // ------------------------------------------------------------------ lifecycle

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val lp = window.attributes
            lp.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            window.attributes = lp
        }

        setContentView(R.layout.activity_main)
        root = findViewById(R.id.root)
        web = findViewById(R.id.webView)
        panel = findViewById(R.id.panel)
        statusText = findViewById(R.id.statusText)
        hintText = findViewById(R.id.hintText)
        progress = findViewById(R.id.progress)
        btnOn = findViewById(R.id.btnOn)
        btnOpen = findViewById(R.id.btnOpen)
        btnOff = findViewById(R.id.btnOff)
        btnDemo = findViewById(R.id.btnDemo)

        hideSystemBars()
        setupWebView()

        btnOn.setOnClickListener { turnOn() }
        btnOpen.setOnClickListener { openDesktop() }
        btnOff.setOnClickListener { turnOff() }
        btnDemo.setOnClickListener { openDemo() }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                handleBack()
            }
        })

        refreshState()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    override fun onResume() {
        super.onResume()
        web.onResume()
        hideSystemBars()
    }

    override fun onPause() {
        web.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        token++
        ui.removeCallbacksAndMessages(null)
        io.shutdownNow()
        root.removeView(web)
        web.destroy()
        super.onDestroy()
    }

    // ------------------------------------------------------------------ server control

    /** Re-checks whether the desktop server is running and updates the panel. */
    private fun refreshState() {
        if (!Config.USE_TERMUX_SERVER) {
            setState(State.ON)
            return
        }
        setState(State.CHECKING)
        val t = ++token
        io.execute {
            val up = probe()
            ui.post { if (t == token) setState(if (up) State.ON else State.OFF) }
        }
    }

    private fun turnOn() {
        hintText.visibility = View.GONE
        if (!isTermuxInstalled()) {
            setState(State.OFF)
            showHint(getString(R.string.err_no_termux))
            return
        }
        if (!has(Config.TERMUX_PERMISSION)) {
            termuxPermissionLauncher.launch(Config.TERMUX_PERMISSION)
            return
        }
        launchStart()
    }

    private fun launchStart() {
        hintText.visibility = View.GONE
        val t = ++token
        setState(State.STARTING)

        if (!runTermux(Config.START_SCRIPT)) {
            setState(State.OFF)
            showHint(getString(R.string.err_failed))
            return
        }

        val began = SystemClock.elapsedRealtime()
        io.execute {
            while (t == token) {
                val sec = ((SystemClock.elapsedRealtime() - began) / 1000).toInt()
                if (probe()) {
                    ui.post {
                        if (t == token) {
                            setState(State.ON)
                            openDesktop()
                        }
                    }
                    return@execute
                }
                if (sec >= Config.START_TIMEOUT_SEC) {
                    ui.post {
                        if (t == token) {
                            setState(State.OFF)
                            showHint(getString(R.string.err_timeout))
                        }
                    }
                    return@execute
                }
                ui.post {
                    if (t == token) statusText.text = getString(R.string.status_starting, sec)
                }
                try {
                    Thread.sleep(1000)
                } catch (_: InterruptedException) {
                    return@execute
                }
            }
        }
    }

    private fun turnOff() {
        hintText.visibility = View.GONE
        val t = ++token
        setState(State.STOPPING)
        web.loadUrl("about:blank")
        mode = Mode.NONE
        runTermux(Config.STOP_SCRIPT)

        io.execute {
            var n = 0
            while (t == token && n < 10 && probe()) {
                try {
                    Thread.sleep(1000)
                } catch (_: InterruptedException) {
                    return@execute
                }
                n++
            }
            val up = probe()
            ui.post { if (t == token) setState(if (up) State.ON else State.OFF) }
        }
    }

    /** Runs a script inside Termux in the background (no terminal window). */
    private fun runTermux(script: String): Boolean {
        val intent = Intent().apply {
            setClassName(Config.TERMUX_PACKAGE, "com.termux.app.RunCommandService")
            action = "com.termux.RUN_COMMAND"
            putExtra("com.termux.RUN_COMMAND_PATH", script)
            putExtra("com.termux.RUN_COMMAND_WORKDIR", Config.TERMUX_HOME)
            putExtra("com.termux.RUN_COMMAND_BACKGROUND", true)
        }
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent)
            } else {
                startService(intent)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun probe(): Boolean {
        return try {
            val c = URL(Config.DESKTOP_URL).openConnection() as HttpURLConnection
            c.connectTimeout = 1200
            c.readTimeout = 1500
            c.requestMethod = "GET"
            val code = c.responseCode
            c.disconnect()
            code in 200..399
        } catch (_: Exception) {
            false
        }
    }

    private fun isTermuxInstalled(): Boolean {
        return try {
            packageManager.getPackageInfo(Config.TERMUX_PACKAGE, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    // ------------------------------------------------------------------ panel UI

    private fun setState(s: State) {
        state = s
        val auto = Config.USE_TERMUX_SERVER
        val busy = s == State.CHECKING || s == State.STARTING || s == State.STOPPING

        progress.visibility = if (busy) View.VISIBLE else View.GONE
        btnOn.visibility = if (auto && s == State.OFF) View.VISIBLE else View.GONE
        btnOpen.visibility = if (s == State.ON) View.VISIBLE else View.GONE
        btnOff.visibility = if (auto && (s == State.ON || s == State.STARTING)) View.VISIBLE else View.GONE
        btnOff.setText(if (s == State.STARTING) R.string.btn_cancel else R.string.btn_off)
        btnDemo.visibility = if (busy) View.GONE else View.VISIBLE

        statusText.text = when (s) {
            State.CHECKING -> getString(R.string.status_checking)
            State.OFF -> getString(R.string.status_off)
            State.STARTING -> getString(R.string.status_starting, 0)
            State.ON -> getString(if (auto) R.string.status_on else R.string.status_ready)
            State.STOPPING -> getString(R.string.status_stopping)
        }
    }

    private fun showHint(text: String) {
        hintText.text = text
        hintText.visibility = View.VISIBLE
    }

    private fun openDesktop() {
        mode = Mode.CLOUD
        panel.visibility = View.GONE
        web.visibility = View.VISIBLE
        web.loadUrl(Config.DESKTOP_URL)
    }

    private fun openDemo() {
        mode = Mode.DEMO
        panel.visibility = View.GONE
        web.visibility = View.VISIBLE
        web.loadUrl(Config.LOCAL_DESKTOP_URL)
    }

    private fun showPanel() {
        mode = Mode.NONE
        web.loadUrl("about:blank")
        web.visibility = View.INVISIBLE
        panel.visibility = View.VISIBLE
        hintText.visibility = View.GONE
        refreshState()
    }

    // ------------------------------------------------------------------ web view

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        with(web.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = false
            allowContentAccess = true
            useWideViewPort = true
            loadWithOverviewMode = true
            setSupportZoom(false)
            builtInZoomControls = false
            displayZoomControls = false
            javaScriptCanOpenWindowsAutomatically = true
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            cacheMode = WebSettings.LOAD_DEFAULT
            if (Config.USE_DESKTOP_USER_AGENT) userAgentString = Config.DESKTOP_USER_AGENT
        }
        web.setBackgroundColor(Color.BLACK)
        web.overScrollMode = View.OVER_SCROLL_NEVER

        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(web, true)
        }

        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest
            ): Boolean {
                val u = request.url
                return when (u.scheme) {
                    null, "http", "https", "file", "about", "blob", "data" -> false
                    else -> {
                        try {
                            startActivity(Intent(Intent.ACTION_VIEW, u))
                        } catch (_: Exception) {
                        }
                        true
                    }
                }
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError
            ) {
                if (request.isForMainFrame && mode == Mode.CLOUD) {
                    toast(getString(R.string.toast_unreachable))
                    ui.post { showPanel() }
                }
            }

            override fun onRenderProcessGone(
                view: WebView,
                detail: RenderProcessGoneDetail
            ): Boolean {
                recreate()
                return true
            }
        }

        web.webChromeClient = object : WebChromeClient() {

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                fileCallback?.onReceiveValue(null)
                fileCallback = filePathCallback
                return try {
                    filePicker.launch(fileChooserParams?.createIntent())
                    true
                } catch (_: Exception) {
                    fileCallback = null
                    false
                }
            }

            override fun onPermissionRequest(request: PermissionRequest) {
                runOnUiThread {
                    val need = mutableListOf<String>()
                    if (request.resources.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE) &&
                        !has(android.Manifest.permission.RECORD_AUDIO)
                    ) need += android.Manifest.permission.RECORD_AUDIO
                    if (request.resources.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE) &&
                        !has(android.Manifest.permission.CAMERA)
                    ) need += android.Manifest.permission.CAMERA

                    if (need.isEmpty()) {
                        request.grant(request.resources)
                    } else {
                        pendingWebPermission = request
                        webPermissionLauncher.launch(need.toTypedArray())
                    }
                }
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (customView != null || view == null) {
                    callback?.onCustomViewHidden()
                    return
                }
                customView = view
                customViewCallback = callback
                root.addView(
                    view,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                )
                web.visibility = View.INVISIBLE
            }

            override fun onHideCustomView() {
                exitCustomView()
            }
        }

        web.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            try {
                val name = URLUtil.guessFileName(url, contentDisposition, mimeType)
                val req = DownloadManager.Request(Uri.parse(url)).apply {
                    setMimeType(mimeType)
                    CookieManager.getInstance().getCookie(url)?.let { addRequestHeader("cookie", it) }
                    addRequestHeader("User-Agent", userAgent)
                    setTitle(name)
                    setNotificationVisibility(
                        DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                    )
                    setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
                }
                (getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(req)
                toast(getString(R.string.toast_downloading, name))
            } catch (_: Exception) {
                toast(getString(R.string.toast_download_failed))
            }
        }
    }

    private fun exitCustomView() {
        customView?.let { root.removeView(it) }
        customView = null
        customViewCallback?.onCustomViewHidden()
        customViewCallback = null
        if (mode != Mode.NONE) web.visibility = View.VISIBLE
    }

    // ------------------------------------------------------------------ misc

    private fun handleBack() {
        when {
            customView != null -> exitCustomView()
            mode != Mode.NONE -> showPanel()
            else -> {
                val now = System.currentTimeMillis()
                if (now - lastBack < 2000) {
                    finish()
                } else {
                    lastBack = now
                    toast(getString(R.string.toast_exit))
                }
            }
        }
    }

    private fun hideSystemBars() {
        val c = WindowInsetsControllerCompat(window, window.decorView)
        c.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        c.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun has(permission: String) =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
