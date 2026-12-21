package com.desktop11.cloud

object Config {

    // Put your original cloud Desktop 11 link here, for example:
    // "https://your-desktop.example.com"
    // Leave it empty to run the built-in Desktop 11 demo.
    val CLOUD_DESKTOP_URL: String = ""

    // Built-in Desktop 11 (offline demo / fallback)
    const val LOCAL_DESKTOP_URL: String = "file:///android_asset/desktop11.html"

    // If the cloud desktop cannot be reached, open the built-in desktop instead
    const val FALLBACK_TO_LOCAL_ON_ERROR: Boolean = true

    // Minimum time the splash screen stays visible (milliseconds)
    const val SPLASH_MIN_MS: Long = 1400L

    // Ask websites for the desktop version of their layout
    const val USE_DESKTOP_USER_AGENT: Boolean = false
    const val DESKTOP_USER_AGENT: String =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/124.0.0.0 Safari/537.36"
}
