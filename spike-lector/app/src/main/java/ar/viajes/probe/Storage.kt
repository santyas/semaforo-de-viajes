package ar.viajes.probe

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Storage {
    private const val MAX_LOG_BYTES = 3L * 1024 * 1024
    private val ts = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    fun capturesDir(ctx: Context): File = File(ctx.filesDir, "captures").apply { mkdirs() }

    fun eventsFile(ctx: Context): File = File(capturesDir(ctx), "events.log")

    @Synchronized
    fun appendEvent(ctx: Context, line: String) {
        val f = eventsFile(ctx)
        if (f.length() > MAX_LOG_BYTES) {
            f.renameTo(File(f.parentFile, "events.old.log"))
        }
        f.appendText("${ts.format(Date())} $line\n")
    }
}
