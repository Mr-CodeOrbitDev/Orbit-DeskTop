package com.desktop11.cloud

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.os.*
import android.text.InputType
import android.util.Base64
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.*
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import android.content.ClipData
import android.content.ClipboardManager
import android.content.pm.ActivityInfo
import android.webkit.JavascriptInterface
import androidx.core.content.ContextCompat
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {
    private lateinit var web: WebView
    private lateinit var boot: LinearLayout
    private lateinit var bootText: TextView
    private val ui = Handler(Looper.getMainLooper())
    private var asked = false
    private var shuttingDown = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_main)
        web = findViewById(R.id.webView)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.webViewClient = WebViewClient()
        web.addJavascriptInterface(Clip(), "Android")
        makeBootScreen()
        requestPermissions(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE,
            Manifest.permission.READ_EXTERNAL_STORAGE), 1)

        val demo = resources.getIdentifier("btnDemo", "id", packageName)
        if (demo != 0) findViewById<View>(demo).visibility = View.GONE

        val service = Intent(this, DesktopService::class.java)
        findViewById<Button>(R.id.btnOn).setOnClickListener {
            asked = false
            ContextCompat.startForegroundService(this, service)
        }
        findViewById<Button>(R.id.btnOff).setOnClickListener {
            shuttingDown = true
            stopService(service)
            thread { DesktopService.killLinux() }
            ui.postDelayed({ shuttingDown = false }, 2000)
        }
        findViewById<Button>(R.id.btnOpen).setOnClickListener { signIn() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (web.visibility == View.VISIBLE) {
                    web.loadUrl("about:blank")
                    web.visibility = View.GONE
                    requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                } else moveTaskToBack(true)
            }
        })
        tick()
    }

    private fun makeBootScreen() {
        boot = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.BLACK)
            isClickable = true
            visibility = View.GONE
        }
        val size = (120 * resources.displayMetrics.density).toInt()
        boot.addView(ImageView(this).apply { setImageResource(R.drawable.ic_launcher_foreground) }, size, size)
        boot.addView(ProgressBar(this).apply {
            indeterminateTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
        }, size / 3, size / 3)
        bootText = TextView(this).apply {
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(32, 48, 32, 0)
        }
        boot.addView(bootText)
        addContentView(boot, ViewGroup.LayoutParams(-1, -1))
    }

    private fun hash(password: String, salt: ByteArray): String {
        val spec = PBEKeySpec(password.toCharArray(), salt, 60000, 256)
        val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return Base64.encodeToString(key, Base64.NO_WRAP)
    }

    /** Lets the desktop page use the phone's clipboard. */
    inner class Clip {
        private val board get() = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        @JavascriptInterface
        fun read(): String = board.primaryClip?.getItemAt(0)?.coerceToText(this@MainActivity)?.toString() ?: ""
        @JavascriptInterface
        fun write(text: String) = board.setPrimaryClip(ClipData.newPlainText("desktop", text))
    }

    private fun signIn() {
        val saved = getSharedPreferences("login", MODE_PRIVATE).getString("hash", null)
        val ready = BiometricManager.from(this).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS
        if (saved == null || !ready) return password()
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = open()
                override fun onAuthenticationError(code: Int, message: CharSequence) {
                    if (code == BiometricPrompt.ERROR_NEGATIVE_BUTTON) password()
                }
            })
        prompt.authenticate(BiometricPrompt.PromptInfo.Builder()
            .setTitle("Sign in").setNegativeButtonText("Use password")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK).build())
    }

    private fun password() {
        val prefs = getSharedPreferences("login", MODE_PRIVATE)
        val saved = prefs.getString("hash", null)
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            hint = "Password"
        }
        AlertDialog.Builder(this)
            .setTitle(if (saved == null) "Create a password (4+ characters)" else "Sign in")
            .setView(input)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("OK") { _, _ ->
                val text = input.text.toString()
                if (saved == null) {
                    if (text.length < 4) toast("Password is too short")
                    else {
                        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
                        prefs.edit().putString("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
                            .putString("hash", hash(text, salt)).apply()
                        open()
                    }
                } else {
                    val salt = Base64.decode(prefs.getString("salt", ""), Base64.NO_WRAP)
                    if (hash(text, salt) == saved) open() else toast("Wrong password")
                }
            }.show()
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    private fun open() {
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_USER
        web.visibility = View.VISIBLE
        web.loadUrl(DesktopService.PAGE)
    }

    private fun tick() {
        val on = DesktopService.running
        val busy = DesktopService.busy
        findViewById<TextView>(R.id.statusText).text = DesktopService.status
        findViewById<View>(R.id.btnOn).visibility = if (!on && !busy) View.VISIBLE else View.GONE
        findViewById<View>(R.id.btnOpen).visibility = if (on) View.VISIBLE else View.GONE
        findViewById<View>(R.id.btnOff).visibility = if (on || busy) View.VISIBLE else View.GONE
        boot.visibility = if (busy || shuttingDown) View.VISIBLE else View.GONE
        bootText.text = if (shuttingDown) "Shutting down…" else DesktopService.status
        if (!on && web.visibility == View.VISIBLE) {
            web.visibility = View.GONE
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        if (on && !asked) {
            asked = true
            signIn()
        }
        ui.postDelayed({ tick() }, 700)
    }

    override fun onDestroy() {
        ui.removeCallbacksAndMessages(null)
        web.destroy()
        super.onDestroy()
    }
}
