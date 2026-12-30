package app.tarodive

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.service.voice.VoiceInteractionService
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService

/**
 * Android Default Digital Assistant (`RoleManager.ROLE_ASSISTANT`).
 * Hold Power button or swipe up from screen corner in ANY app to summon TaroDive immediately!
 */
class TaroDiveVoiceInteractionService : VoiceInteractionService() {
    override fun onReady() {
        super.onReady()
        L.i("TaroDive", "Default Assistant service ready")
    }
}

class TaroDiveAssistSessionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: Bundle?): VoiceInteractionSession = TaroDiveAssistSession(this)
}

class TaroDiveAssistSession(context: Context) : VoiceInteractionSession(context) {
    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        val svc = AgentService.instance
        if (svc != null) {
            svc.startSession(listenNow = true)
        } else {
            context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        hide()
    }
}
