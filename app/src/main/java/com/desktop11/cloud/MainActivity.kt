package com.desktop11.cloud

import android.annotation.SuppressLint
import android.content.Intent
import android.os.*
import android.view.View
import android.view.WindowManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {
    private lateinit var web: WebView
    private val ui = Handler(Looper.getMainLooper())
    private var opened = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_main)
        web = findViewById(R.id.webView)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.webViewClient = WebViewClient()

        val service = Intent(this, DesktopService::class.java)
        findViewById<Button>(R.id.btnOn).setOnClickListener {
            opened = false
            ContextCompat.startForegroundService(this, service)
        }
        findViewById<Button>(R.id.btnOff).setOnClickListener {
            stopService(service)
            thread { DesktopService.killLinux() }
        }
        findViewById<Button>(R.id.btnOpen).setOnClickListener { show(DesktopService.PAGE) }
        findViewById<Button>(R.id.btnDemo).setOnClickListener {
            show("file:///android_asset/desktop11.html")
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (web.visibility == View.VISIBLE) {
                    web.loadUrl("about:blank")
                    web.visibility = View.GONE
                } else moveTaskToBack(true)
            }
        })
        tick()
    }

    private fun show(url: String) {
        web.visibility = View.VISIBLE
        web.loadUrl(url)
    }

    private fun tick() {
        val on = DesktopService.running
        val busy = DesktopService.busy
        findViewById<TextView>(R.id.statusText).text = DesktopService.status
        findViewById<View>(R.id.btnOn).visibility = if (!on && !busy) View.VISIBLE else View.GONE
        findViewById<View>(R.id.btnOpen).visibility = if (on) View.VISIBLE else View.GONE
        findViewById<View>(R.id.btnOff).visibility = if (on || busy) View.VISIBLE else View.GONE
        if (on && !opened) {
            opened = true
            show(DesktopService.PAGE)
        }
        ui.postDelayed({ tick() }, 700)
    }

    override fun onDestroy() {
        ui.removeCallbacksAndMessages(null)
        web.destroy()
        super.onDestroy()
    }
}
