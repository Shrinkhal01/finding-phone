package app.findingphone.link

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Keeps the newest lines within a size limit. Pure, so it can be tested. */
class LogBuffer(private val maxChars: Int) {
    private val lines = ArrayDeque<String>()
    private var size = 0

    fun add(line: String) {
        lines.addLast(line)
        size += line.length + 1
        while (size > maxChars && lines.size > 1) size -= lines.removeFirst().length + 1
    }

    fun text(): String = lines.joinToString("\n")
    fun clear() { lines.clear(); size = 0 }
    fun load(text: String) { clear(); text.lineSequence().filter { it.isNotEmpty() }.forEach(::add) }
}

/**
 * A small local log of Bluetooth events for the person to read or copy, since USB debugging is off.
 * Holds times and event names only: never keys, tags, addresses or names.
 */
object BleLog {
    private val buffer = LogBuffer(maxChars = 12_000)
    private var file: File? = null
    private val time = SimpleDateFormat("MM-dd HH:mm:ss", Locale.US)

    @Synchronized
    fun init(context: Context) {
        if (file != null) return
        val f = File(context.createDeviceProtectedStorageContext().filesDir, "bluetooth.log")
        file = f
        runCatching { if (f.exists()) buffer.load(f.readText()) }
    }

    @Synchronized
    fun add(message: String) {
        buffer.add("${time.format(Date())} $message")
        save()
    }

    @Synchronized fun text(): String = buffer.text().ifEmpty { "Nothing logged yet." }

    @Synchronized
    fun clear() {
        buffer.clear()
        save()
    }

    private fun save() {
        val f = file ?: return
        runCatching { f.writeText(buffer.text()) }
    }
}
