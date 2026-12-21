package com.desktop11.cloud

object Config {

    // true  = the app starts/stops the desktop server inside Termux (ON / OFF buttons)
    // false = just open DESKTOP_URL (use this for a remote server, then set DESKTOP_URL)
    const val USE_TERMUX_SERVER: Boolean = true

    // Desktop page (noVNC served by the desktop running in Termux on this phone)
    const val DESKTOP_URL: String =
        "http://127.0.0.1:6080/vnc.html?autoconnect=true&resize=scale"

    // Termux integration (do not change unless you moved the scripts)
    const val TERMUX_PACKAGE: String = "com.termux"
    const val TERMUX_PERMISSION: String = "com.termux.permission.RUN_COMMAND"
    const val TERMUX_HOME: String = "/data/data/com.termux/files/home"
    const val START_SCRIPT: String = "$TERMUX_HOME/desktop11-start.sh"
    const val STOP_SCRIPT: String = "$TERMUX_HOME/desktop11-stop.sh"

    // How long to wait for the desktop to come up after pressing ON (seconds)
    const val START_TIMEOUT_SEC: Int = 120

    // Built-in Desktop 11 demo
    const val LOCAL_DESKTOP_URL: String = "file:///android_asset/desktop11.html"

    // Ask websites for the desktop version of their layout
    const val USE_DESKTOP_USER_AGENT: Boolean = false
    const val DESKTOP_USER_AGENT: String =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/124.0.0.0 Safari/537.36"
}
