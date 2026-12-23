package com.desktop11.cloud

import android.app.*
import android.content.Intent
import android.os.*
import android.system.Os
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import java.io.*
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPInputStream
import kotlin.concurrent.thread

class DesktopService : Service() {
    companion object {
        const val PAGE = "http://127.0.0.1:6080/pad.html"
        @Volatile var status = "Powered off"
        @Volatile var busy = false
        @Volatile var running = false

        fun probe(): Boolean = try {
            val c = URL(PAGE).openConnection() as HttpURLConnection
            c.connectTimeout = 800
            c.readTimeout = 1500
            val ok = c.responseCode == 200
            c.disconnect()
            ok
        } catch (_: Exception) { false }

        /** Kills every other process of this app (proot and all Linux programs). */
        fun killLinux() {
            File("/proc").list()?.mapNotNull { it.toIntOrNull() }?.forEach { pid ->
                try {
                    if (pid != android.os.Process.myPid() &&
                        Os.stat("/proc/$pid").st_uid == android.os.Process.myUid()
                    ) android.os.Process.killProcess(pid)
                } catch (_: Exception) { }
            }
        }
    }

    private var wake: PowerManager.WakeLock? = null
    @Volatile private var cancelled = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(1, notification())
        if (!busy && !running) {
            busy = true
            cancelled = false
            wake = (getSystemService(POWER_SERVICE) as PowerManager)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "desktop11:run")
                .apply { acquire() }
            thread { boot() }
        }
        return START_NOT_STICKY
    }

    private fun notification(): Notification {
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel("d", "Desktop", NotificationManager.IMPORTANCE_LOW))
        }
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, "d").setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Orbit 11 is running").setContentIntent(open).build()
    }

    private fun boot() {
        val log = File(filesDir, "desktop.log")
        try {
            val rootfs = File(filesDir, "rootfs")
            val marker = File(filesDir, "installed-5")
            if (!marker.exists()) {
                install(rootfs)
                marker.writeText("ok")
            }
            if (cancelled) return
            status = "Starting desktop…"
            killLinux()
            val proc = launch(rootfs, log)
            var seconds = 0
            while (!cancelled && !probe()) {
                if (!proc.isAlive || seconds++ > 120) throw IOException("Desktop did not start")
                Thread.sleep(1000)
            }
            if (cancelled) return
            running = true
            busy = false
            status = "Powered on"
            thread { Audio.play { running && !cancelled } }
            proc.waitFor()
            if (!cancelled) throw IOException("Desktop stopped unexpectedly")
        } catch (e: Exception) {
            if (!cancelled) {
                val tail = if (log.exists()) log.readLines().takeLast(8).joinToString("\n") else ""
                status = "Error: ${e.message}\n$tail"
                stopSelf()
            }
        } finally {
            busy = false
            running = false
        }
    }

    private fun launch(rootfs: File, log: File): java.lang.Process {
        val native = applicationInfo.nativeLibraryDir
        val lib = File(filesDir, "lib").apply { mkdirs() }
        val talloc = File(lib, "libtalloc.so.2")
        talloc.delete() // the native folder changes after every update
        Os.symlink("$native/libtalloc.so", talloc.path)
        val tmp = File(filesDir, "proot-tmp").apply { mkdirs() }
        File(rootfs, "tmp").mkdirs()
        Extras.install(this, rootfs)
        File(rootfs, "etc/resolv.conf").apply { delete(); writeText("nameserver 8.8.8.8\n") }
        File(rootfs, "etc/hosts").apply { delete(); writeText("127.0.0.1 localhost\n") }

        // portrait size that matches this phone's screen shape
        val m = resources.displayMetrics
        val w = minOf(m.widthPixels, m.heightPixels)
        val h = maxOf(m.widthPixels, m.heightPixels)
        val geometry = "1080x675"

        // kept outside the system, so reinstalling it does not erase them
        val mine = File(filesDir, "myfiles").apply { mkdirs() }
        File(rootfs, "root/MyFiles").mkdirs()
        val extra = mutableListOf("-b", "${mine.path}:/root/MyFiles")
        val phone = android.os.Environment.getExternalStorageDirectory()
        if (phone.canRead()) {
            File(rootfs, "root/Phone").mkdirs()
            extra += listOf("-b", "${phone.path}:/root/Phone")
        }

        val cmd = listOf(
            "$native/libproot.so", "-0", "--link2symlink", "--sysvipc", "--kill-on-exit",
            "-r", rootfs.path, "-b", "/dev", "-b", "/proc", "-b", "/sys",
            "-b", "/dev/urandom:/dev/random", "-b", "${rootfs.path}/tmp:/dev/shm", *extra.toTypedArray(), "-w", "/root",
            "/usr/bin/env", "-i", "HOME=/root", "USER=root", "LANG=C.UTF-8", "TERM=xterm",
            "PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin",
            "GEOMETRY=$geometry", "/bin/bash", "/root/start.sh")
        return ProcessBuilder(cmd).redirectErrorStream(true).redirectOutput(log).apply {
            environment()["LD_LIBRARY_PATH"] = "${lib.path}:$native"
            environment()["PROOT_LOADER"] = "$native/libprootloader.so"
            environment()["PROOT_TMP_DIR"] = tmp.path
        }.start()
    }

    private fun install(rootfs: File) {
        ProcessBuilder("/system/bin/rm", "-rf", rootfs.path).start().waitFor()
        rootfs.mkdirs()
        val total = assets.openFd("rootfs.bin").use { it.length }
        var read = 0L
        val counting = object : FilterInputStream(assets.open("rootfs.bin")) {
            override fun read(b: ByteArray, off: Int, len: Int): Int =
                super.read(b, off, len).also { if (it > 0) read += it }
        }
        TarArchiveInputStream(GZIPInputStream(BufferedInputStream(counting, 1 shl 16), 1 shl 16)).use { tar ->
            while (!cancelled) {
                val e = tar.nextEntry ?: break
                if (e.name.split('/').contains("..")) continue
                status = "Installing (first time only): ${read * 100 / total}%"
                val f = File(rootfs, e.name)
                f.parentFile?.mkdirs()
                when {
                    e.isDirectory -> { f.mkdirs(); Os.chmod(f.path, e.mode or 448) }
                    e.isSymbolicLink -> { f.delete(); Os.symlink(e.linkName, f.path) }
                    e.isLink -> {
                        File(rootfs, e.linkName).copyTo(f, true)
                        Os.chmod(f.path, e.mode or 384)
                    }
                    e.isFile -> {
                        f.outputStream().use { tar.copyTo(it) }
                        Os.chmod(f.path, e.mode or 384)
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        cancelled = true
        killLinux()
        if (wake?.isHeld == true) wake?.release()
        if (!status.startsWith("Error")) status = "Powered off"
        super.onDestroy()
    }
}
