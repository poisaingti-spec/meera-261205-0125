package com.aibuilt.meera.core

import com.aibuilt.meera.model.Command

object Core {

    private val seduce = Regex("\\bseduc(e|es|ed|ing|tion|tive)\\b", RegexOption.IGNORE_CASE)

    private val undress = Regex(
        "\\b(undress|strip|strip off|take off (your|ur) clothes|take (your|ur) clothes off|get undressed|naked)\\b",
        RegexOption.IGNORE_CASE
    )

    private val dress = Regex(
        "\\b(dress|dress me|get dressed|put (your|ur) clothes (back )?on|clothed|cover up)\\b",
        RegexOption.IGNORE_CASE
    )

    private val motions = mapOf(
        "wave" to Regex("\\b(wave|say hi|hello hand)\\b", RegexOption.IGNORE_CASE),
        "spin" to Regex("\\b(spin|turn around|twirl)\\b", RegexOption.IGNORE_CASE),
        "dance" to Regex("\\b(dance|dancing|boogie)\\b", RegexOption.IGNORE_CASE),
        "kiss" to Regex("\\b(kiss|blow a kiss)\\b", RegexOption.IGNORE_CASE),
        "bow" to Regex("\\b(bow|curtsy)\\b", RegexOption.IGNORE_CASE),
        "greet" to Regex("\\b(greet|nod)\\b", RegexOption.IGNORE_CASE),
        "sway" to Regex("\\b(sway|relax|chill)\\b", RegexOption.IGNORE_CASE)
    )

    private val controls = mapOf(
        "back" to Regex("\\b(go back|press back)\\b", RegexOption.IGNORE_CASE),
        "home" to Regex("\\b(go home|home screen)\\b", RegexOption.IGNORE_CASE),
        "recents" to Regex("\\b(recents|recent apps|app switcher)\\b", RegexOption.IGNORE_CASE),
        "torch_on" to Regex("\\b(turn on (the )?(torch|flashlight)|torch on)\\b", RegexOption.IGNORE_CASE),
        "torch_off" to Regex("\\b(turn off (the )?(torch|flashlight)|torch off)\\b", RegexOption.IGNORE_CASE),
        "volume_up" to Regex("\\b(volume up|louder)\\b", RegexOption.IGNORE_CASE),
        "volume_down" to Regex("\\b(volume down|quieter)\\b", RegexOption.IGNORE_CASE)
    )

    private val callRegex = Regex("\\b(call|ring|dial) ([\\w ]{2,30})", RegexOption.IGNORE_CASE)
    private val openRegex = Regex("\\b(open|launch|start) ([\\w ]{2,30})", RegexOption.IGNORE_CASE)
    private val smsRegex = Regex("\\b(text|message|sms) ([\\w ]{2,30})", RegexOption.IGNORE_CASE)

    /** Seduce is tested before undress, so "undress me slowly" and "seduce me" are told apart. */
    fun match(raw: String): Command? {
        val text = raw.trim()
        if (text.isEmpty()) return null

        if (seduce.containsMatchIn(text)) return Command.Undress(seduce = true)
        if (undress.containsMatchIn(text)) return Command.Undress(seduce = false)
        if (dress.containsMatchIn(text)) return Command.Dress

        for ((name, regex) in motions) if (regex.containsMatchIn(text)) return Command.Motion(name)
        for ((name, regex) in controls) if (regex.containsMatchIn(text)) return Command.Control(name, null)

        callRegex.find(text)?.let { return Command.Control("call", it.groupValues[2].trim()) }
        smsRegex.find(text)?.let { return Command.Control("sms", it.groupValues[2].trim()) }
        openRegex.find(text)?.let { return Command.Control("open", it.groupValues[2].trim()) }

        return null
    }

    val greetings = listOf(
        "Hi. I'm here.",
        "Hello you. Come closer.",
        "Hey. I was waiting.",
        "Hi. Ready when you are."
    )

    fun noKeyReply(): String =
        "I can hear you without a key — try \"undress\", \"seduce me\", \"dress\", \"wave\" or \"dance\". " +
            "Add an AI key in settings for full conversation."

    fun spokenFor(command: Command, name: String): String = when (command) {
        is Command.Undress -> if (command.seduce) "Mmm. Slowly, then." else "One piece at a time."
        Command.Dress -> "Getting dressed again."
        is Command.Motion -> when (command.name) {
            "wave" -> "Hi there."
            "dance" -> "Watch me."
            "kiss" -> "For you."
            "spin" -> "Twirl."
            "bow" -> "At your service."
            else -> "Okay."
        }
        is Command.Control -> "On it."
    }

    fun wakePhrase(word: String): String = word.trim().lowercase().ifBlank { "meera" }

    fun stripWake(text: String, word: String): String? {
        val w = wakePhrase(word)
        val lower = text.lowercase()
        val at = lower.indexOf(w)
        if (at != 0) return null
        return text.substring(w.length).trim(' ', ',', '.', '!', '?', ':')
    }
}
