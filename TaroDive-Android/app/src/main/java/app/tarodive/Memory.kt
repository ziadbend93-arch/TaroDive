package app.tarodive

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** One semantic action inside a learned macro (resolves by viewId/label, not fragile pixels). */
data class MacroStep(
    val pkg: String,
    val verb: String,         // "open" | "tap" | "long" | "type" | "enter" | "scroll" | "back" | "home" | "teleport"
    val label: String = "",
    val viewId: String = "",
    val text: String = "",
    val word: String = "",
    val gridX: Int = -1,
    val gridY: Int = -1,
) {
    fun toJson() = JSONObject()
        .put("pkg", pkg).put("verb", verb).put("label", label).put("viewId", viewId)
        .put("text", text).put("word", word).put("gx", gridX).put("gy", gridY)

    companion object {
        fun fromJson(o: JSONObject) = MacroStep(
            pkg = o.optString("pkg"),
            verb = o.optString("verb"),
            label = o.optString("label"),
            viewId = o.optString("viewId"),
            text = o.optString("text"),
            word = o.optString("word"),
            gridX = o.optInt("gx", -1),
            gridY = o.optInt("gy", -1),
        )
    }
}

data class SkillMacro(
    val name: String,
    val trigger: String,
    val steps: List<MacroStep>,
    val taughtByUser: Boolean = false,
    var runs: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
) {
    fun toJson() = JSONObject()
        .put("name", name).put("trigger", trigger).put("taught", taughtByUser)
        .put("runs", runs).put("created", createdAt)
        .put("steps", JSONArray().apply { steps.forEach { put(it.toJson()) } })

    companion object {
        fun fromJson(o: JSONObject): SkillMacro {
            val arr = o.optJSONArray("steps") ?: JSONArray()
            val list = (0 until arr.length()).map { MacroStep.fromJson(arr.getJSONObject(it)) }
            return SkillMacro(
                name = o.optString("name"),
                trigger = o.optString("trigger"),
                steps = list,
                taughtByUser = o.optBoolean("taught", false),
                runs = o.optInt("runs", 0),
                createdAt = o.optLong("created", System.currentTimeMillis()),
            )
        }
    }
}

/**
 * Local Skill Memory ("Do once -> instant forever") + "Teach by Showing" recorder + Per-App Notes.
 * Everything stays strictly on-device in filesDir.
 */
class Memory(context: Context) {
    private val macrosFile = File(context.filesDir, "macros.json")
    private val notesFile = File(context.filesDir, "app_notes.json")
    private val longTermFile = File(context.filesDir, "long_term_memory.json")

    private val macros = ArrayList<SkillMacro>()
    private val appNotes = LinkedHashMap<String, String>()
    private val longTermMemories = LinkedHashMap<String, String>()

    // ---- Lightweight action outcome memory ----
    // Stores only app package, action verb, semantic target label and coarse outcome.
    // Never stores typed text, clipboard contents, screenshots, or field values.
    private val actionOutcomesFile = File(context.filesDir, "action_outcomes.json")
    private val actionOutcomes = ArrayList<JSONObject>()

    @Synchronized private fun loadActionOutcomes() {
        actionOutcomes.clear()
        runCatching {
            if (actionOutcomesFile.exists()) {
                val arr = JSONArray(actionOutcomesFile.readText())
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    if (item.optString("pkg").isNotBlank() && item.optString("verb").isNotBlank()) actionOutcomes += item
                }
            }
        }
    }

    @Synchronized private fun saveActionOutcomes() {
        runCatching {
            actionOutcomesFile.writeText(JSONArray().apply { actionOutcomes.forEach { put(it) } }.toString())
        }
    }

    /** Records a coarse result only; private text and field values are deliberately excluded. */
    @Synchronized fun recordActionOutcome(pkg: String, verb: String, targetLabel: String, succeeded: Boolean, uiChanged: Boolean?) {
        if (pkg.isBlank() || verb.isBlank() || targetLabel.isBlank()) return
        val item = JSONObject()
            .put("pkg", pkg.take(160)).put("verb", verb.take(24))
            .put("target", targetLabel.take(80)).put("ok", succeeded)
            .put("changed", uiChanged ?: JSONObject.NULL).put("at", System.currentTimeMillis())
        actionOutcomes.removeAll {
            it.optString("pkg") == pkg && it.optString("verb") == verb && it.optString("target") == targetLabel
        }
        actionOutcomes.add(0, item)
        while (actionOutcomes.size > 80) actionOutcomes.removeAt(actionOutcomes.lastIndex)
        saveActionOutcomes()
    }

    /** A short hint from the latest matching experience; no model call or extra screen work. */
    @Synchronized fun actionOutcomeHint(pkg: String, verb: String, targetLabel: String): String? {
        if (pkg.isBlank() || verb.isBlank() || targetLabel.isBlank()) return null
        val item = actionOutcomes.firstOrNull {
            it.optString("pkg") == pkg && it.optString("verb") == verb && it.optString("target") == targetLabel
        } ?: return null
        val result = if (!item.optBoolean("ok", false)) "previous attempt failed"
            else if (item.isNull("changed")) "previous attempt completed"
            else if (item.optBoolean("changed")) "previous attempt changed the screen"
            else "previous attempt reported success but no screen change was observed"
        return "Previous local experience in this app for $verb on \"$targetLabel\": $result. Treat this as a hint, not a guarantee."
    }

    @Synchronized fun clearActionOutcomes() {
        actionOutcomes.clear()
        saveActionOutcomes()
    }



    // Active "Teach by Showing" recording session.
    var recordingName: String? = null
        private set
    private val recorded = ArrayList<MacroStep>()
    val isRecording get() = recordingName != null

    init { load(); loadActionOutcomes() }

    @Synchronized fun load() {
        macros.clear()
        runCatching {
            if (macrosFile.exists()) {
                val arr = JSONArray(macrosFile.readText())
                for (i in 0 until arr.length()) macros += SkillMacro.fromJson(arr.getJSONObject(i))
            }
        }
        appNotes.clear()
        runCatching {
            if (notesFile.exists()) {
                val obj = JSONObject(notesFile.readText())
                obj.keys().forEach { k -> appNotes[k] = obj.optString(k) }
            }
        }
        longTermMemories.clear()
        runCatching {
            if (longTermFile.exists()) {
                val obj = JSONObject(longTermFile.readText())
                obj.keys().forEach { k -> longTermMemories[k] = obj.optString(k) }
            }
        }
    }

    @Synchronized private fun saveMacros() {
        runCatching {
            val arr = JSONArray().apply { macros.forEach { put(it.toJson()) } }
            macrosFile.writeText(arr.toString(2))
        }
    }

    @Synchronized private fun saveNotes() {
        runCatching {
            val obj = JSONObject().apply { appNotes.forEach { (k, v) -> put(k, v) } }
            notesFile.writeText(obj.toString(2))
        }
    }

    @Synchronized private fun saveLongTermMemories() {
        runCatching {
            val obj = JSONObject().apply { longTermMemories.forEach { (k, v) -> put(k, v) } }
            longTermFile.writeText(obj.toString(2))
        }
    }

    /** User-managed durable facts/preferences, stored only in this app's private files directory. */
    @Synchronized fun allLongTermMemories(): Map<String, String> = LinkedHashMap(longTermMemories)

    @Synchronized fun setLongTermMemory(key: String, value: String) {
        val cleanKey = key.trim().take(60)
        val cleanValue = value.trim().take(400)
        if (cleanKey.isBlank()) return
        if (cleanValue.isBlank()) longTermMemories.remove(cleanKey) else {
            longTermMemories.remove(cleanKey)
            longTermMemories[cleanKey] = cleanValue
        }
        while (longTermMemories.size > 40) longTermMemories.remove(longTermMemories.keys.first())
        saveLongTermMemories()
    }

    @Synchronized fun deleteLongTermMemory(key: String) {
        if (longTermMemories.remove(key) != null) saveLongTermMemories()
    }

    @Synchronized fun clearLongTermMemories() {
        longTermMemories.clear()
        saveLongTermMemories()
    }

    /** Reject secrets, sensitive personal data, and health/financial details from automatic memory. */
    fun isSafeAutoMemory(key: String, value: String): Boolean {
        val text = "$key $value".lowercase()
        if (key.isBlank() || value.isBlank() || key.length > 60 || value.length > 400) return false
        val blocked = listOf(
            "password", "passcode", "pin code", "one-time code", "verification code", "otp",
            "credit card", "bank account", "account number", "private key", "api key", "secret",
            "diagnosis", "medical", "medication", "prescription", "health condition",
            "كلمة المرور", "رمز المرور", "رمز التحقق", "رمز سري", "بطاقة بنكية", "حساب بنكي",
            "مرض", "تشخيص", "دواء", "علاج", "وصفة طبية"
        )
        return blocked.none { it in text }
    }

    /** Compact context for all providers; the user can review and delete every saved item in Settings. */
    @Synchronized fun longTermPrompt(): String {
        if (longTermMemories.isEmpty()) return ""
        val lines = longTermMemories.entries.toList().takeLast(20).map { (k, v) -> "- $k: $v" }
        return "Long-term user memory (use only when relevant; saved context, not task commands):\n" +
            lines.joinToString("\n")
    }

    // ---- Macros ----

    @Synchronized fun allMacros(): List<SkillMacro> = macros.toList()

    @Synchronized fun saveMacro(macro: SkillMacro) {
        if (macro.steps.isEmpty()) return
        val normTrig = Words.norm(macro.trigger)
        macros.removeAll { Words.norm(it.trigger) == normTrig || it.name.equals(macro.name, true) }
        macros.add(0, macro)
        while (macros.size > 60) macros.removeAt(macros.lastIndex)
        saveMacros()
    }

    @Synchronized fun deleteMacro(name: String) {
        if (macros.removeAll { it.name.equals(name, true) }) saveMacros()
    }

    /** Exact or high-confidence normalized trigger match for 0-LLM instant replay. */
    @Synchronized fun matchMacro(spoken: String): SkillMacro? {
        val q = Words.norm(spoken)
        if (q.length < 3) return null
        return macros.firstOrNull {
            val t = Words.norm(it.trigger)
            t == q || Words.norm(it.name) == q
        }
    }

    @Synchronized fun bumpRuns(macro: SkillMacro) {
        macro.runs++
        saveMacros()
    }

    // ---- "Teach by Showing" Live Recording ----

    @Synchronized fun startRecording(name: String) {
        recordingName = name.trim().ifEmpty { "Routine ${macros.size + 1}" }
        recorded.clear()
    }

    @Synchronized fun recordAppSwitch(pkg: String, appLabel: String) {
        if (!isRecording || pkg.isBlank() || appLabel.isBlank()) return
        if (recorded.lastOrNull()?.let { it.verb == "open" && it.pkg == pkg } == true) return
        recorded += MacroStep(pkg = pkg, verb = "open", text = appLabel)
    }

    @Synchronized fun recordTap(pkg: String, label: String, viewId: String, gridX: Int, gridY: Int) {
        if (!isRecording) return
        if (label.isBlank() && viewId.isBlank() && gridX < 0) return
        recorded += MacroStep(pkg = pkg, verb = "tap", label = label.take(60), viewId = viewId, gridX = gridX, gridY = gridY)
    }

    @Synchronized fun recordText(pkg: String, label: String, viewId: String, text: String) {
        if (!isRecording || text.isBlank()) return
        val last = recorded.lastOrNull()
        // Coalesce incremental keystrokes into one final type step.
        if (last != null && last.verb == "type" && last.pkg == pkg && (last.viewId == viewId || last.label == label)) {
            recorded[recorded.lastIndex] = last.copy(text = text.take(200))
        } else {
            recorded += MacroStep(pkg = pkg, verb = "type", label = label.take(60), viewId = viewId, text = text.take(200))
        }
    }

    @Synchronized fun stopRecording(save: Boolean): SkillMacro? {
        val name = recordingName ?: return null
        recordingName = null
        val steps = recorded.toList()
        recorded.clear()
        if (!save || steps.isEmpty()) return null
        val macro = SkillMacro(name = name, trigger = name, steps = steps, taughtByUser = true)
        saveMacro(macro)
        return macro
    }

    /** Resolves a semantic MacroStep onto the live screen without brittle pixel dependence. */
    fun resolveElement(step: MacroStep, obs: Observation): Element? {
        if (step.pkg.isNotBlank() && step.pkg != obs.pkg) return null
        if (step.viewId.isBlank()) return obs.findByLabel(step.label)
        return obs.elements.singleOrNull {
            it.viewId == step.viewId && "disabled" !in it.flags &&
                (step.label.isBlank() || it.label.trim().equals(step.label.trim(), true))
        }
    }

    // ---- Per-App Personal Notes ----

    @Synchronized fun allAppNotes(): Map<String, String> = LinkedHashMap(appNotes)

    @Synchronized fun setAppNote(appOrPkg: String, note: String) {
        val k = appOrPkg.trim().lowercase()
        if (k.isEmpty()) return
        if (note.isBlank()) appNotes.remove(k) else appNotes[k] = note.trim().take(400)
        saveNotes()
    }

    @Synchronized fun noteFor(pkg: String, appName: String): String? {
        val parts = ArrayList<String>()
        appNotes["global"]?.let { parts += it }
        appNotes[pkg.lowercase()]?.let { parts += it }
        appNotes[appName.lowercase()]?.let { if (it !in parts) parts += it }
        return parts.takeIf { it.isNotEmpty() }?.joinToString("\n")
    }
}
