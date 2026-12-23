package com.desktop11.cloud

import android.content.Context
import android.system.Os
import java.io.File

/** Copied into the desktop on every start, so updates arrive without reinstalling it. */
object Extras {
    fun install(context: Context, rootfs: File) {
        File(rootfs, "usr/share/novnc/pad.html").outputStream().use { out ->
            context.assets.open("pad.html").use { it.copyTo(out) }
        }
        tool(rootfs, "backup", "Backup My Files",
            "mkdir -p /root/Phone/OrbitBackup && cp -r /root/MyFiles/. /root/Phone/OrbitBackup/")
        tool(rootfs, "restore", "Restore My Files",
            "cp -rn /root/Phone/OrbitBackup/. /root/MyFiles/")
    }

    private fun tool(rootfs: File, id: String, name: String, command: String) {
        val script = File(rootfs, "usr/local/bin/orbit-$id")
        script.writeText("#!/bin/bash\nif $command; then echo Done; else echo Failed; fi\nread -p 'Press Enter to close'\n")
        Os.chmod(script.path, 493)
        val dir = File(rootfs, "root/Desktop").apply { mkdirs() }
        val icon = File(dir, "orbit-$id.desktop")
        icon.writeText("[Desktop Entry]\nType=Application\nName=$name\nExec=orbit-$id\nIcon=drive-harddisk\nTerminal=true\n")
        Os.chmod(icon.path, 493)
    }
}
