package app.tarodive

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast

/** Handles quick actions on assistant reply notifications. */
class ReplyActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_COPY_REPLY) return
        val text = intent.getStringExtra(EXTRA_TEXT)?.takeIf { it.isNotBlank() } ?: return
        context.getSystemService(ClipboardManager::class.java)
            ?.setPrimaryClip(ClipData.newPlainText("TaroDive", text))
        Toast.makeText(context, "Reply copied", Toast.LENGTH_SHORT).show()
    }

    companion object {
        const val ACTION_COPY_REPLY = "app.tarodive.COPY_REPLY"
        const val EXTRA_TEXT = "reply_text"
    }
}
