package app.findingphone.ring

import android.os.Handler
import android.os.Looper

class HandlerTimeout : Timeout {
    private val handler = Handler(Looper.getMainLooper())

    override fun after(ms: Long, block: () -> Unit): () -> Unit {
        val task = Runnable { block() }
        handler.postDelayed(task, ms)
        return { handler.removeCallbacks(task) }
    }
}
