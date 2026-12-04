package com.aibuilt.meera.core

import com.aibuilt.meera.model.Command
import com.aibuilt.meera.model.Figure
import com.aibuilt.meera.model.Look

object Core {

    val presets = listOf("african", "east_asian", "european", "latina", "south_asian", "southeast_asian")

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
        "sway" to Regex("\\b(sway|relax|chill)\\b", RegexOption.IGNORE_CASE),
        "think" to Regex("\\b(think|hmm)\\b", RegexOption.IGNORE_CASE)
    )

    private val controls = mapOf(
        "back" to Regex("\\b(go back|press back)\\b", RegexOption.IGNORE_CASE),
        "home" to Regex("\\b(go home|home screen)\\b", RegexOption.IGNORE_CASE),
        "recents" to Regex("\\b(recents|recent apps|app switcher)\\b", RegexOption.IGNORE_CASE),
        "lock" to Regex("\\b(lock (the )?(phone|screen))\\b", RegexOption.IGNORE_CASE),
        "screenshot" to Regex("\\b(screenshot|screen shot)\\b", RegexOption.IGNORE_CASE),
        "torch_on" to Regex("\\b(turn on (the )?(torch|flashlight)|torch on)\\b", RegexOption.IGNORE_CASE),
        "torch_off" to Regex("\\b(turn off (the )?(torch|flashlight)|torch off)\\b", RegexOption.IGNORE_CASE),
        "volume_up" to Regex("\\b(volume up|louder)\\b", RegexOption.IGNORE_CASE),
        "volume_down" to Regex("\\b(volume down|quieter)\\b", RegexOption.IGNORE_CASE),
        "play" to Regex("\\b(play|resume)( the)?( music| media)?\\b", RegexOption.IGNORE_CASE),
        "pause" to Regex("\\b(pause|stop the music)\\b", RegexOption.IGNORE_CASE),
        "next" to Regex("\\b(next (song|track))\\b", RegexOption.IGNORE_CASE),
        "wifi_on" to Regex("\\b(turn on (the )?wi-?fi|wi-?fi on)\\b", RegexOption.IGNORE_CASE),
        "wifi_off" to Regex("\\b(turn off (the )?wi-?fi|wi-?fi off)\\b", RegexOption.IGNORE_CASE),
        "bt_on" to Regex("\\b(turn on bluetooth|bluetooth on)\\b", RegexOption.IGNORE_CASE),
        "bt_off" to Regex("\\b(turn off bluetooth|bluetooth off)\\b", RegexOption.IGNORE_CASE),
        "data_on" to Regex("\\b(turn on (mobile )?data|data on)\\b", RegexOption.IGNORE_CASE),
        "data_off" to Regex("\\b(turn off (mobile )?data|data off)\\b", RegexOption.IGNORE_CASE),
        "dnd_on" to Regex("\\b(turn on (do not disturb|dnd))\\b", RegexOption.IGNORE_CASE),
        "dnd_off" to Regex("\\b(turn off (do not disturb|dnd))\\b", RegexOption.IGNORE_CASE),
        "bright_up" to Regex("\\b(brighter|brightness up)\\b", RegexOption.IGNORE_CASE),
        "bright_down" to Regex("\\b(dimmer|brightness down)\\b", RegexOption.IGNORE_CASE),
        "location" to Regex("\\b(location settings|turn on location)\\b", RegexOption.IGNORE_CASE),
        "rotate" to Regex("\\b(rotate|auto ?rotate)\\b", RegexOption.IGNORE_CASE),
        "hotspot_on" to Regex("\\b(turn on (the )?hotspot)\\b", RegexOption.IGNORE_CASE),
        "hotspot_off" to Regex("\\b(turn off (the )?hotspot)\\b", RegexOption.IGNORE_CASE),
        "settings" to Regex("\\b(open settings)\\b", RegexOption.IGNORE_CASE)
    )

    private val callRegex = Regex("\\b(call|ring|dial) ([\\w ]{2,30})", RegexOption.IGNORE_CASE)
    private val openRegex = Regex("\\b(open|launch|start) ([\\w ]{2,30})", RegexOption.IGNORE_CASE)
    private val smsRegex = Regex("\\b(text|message|sms) ([\\w ]{2,30})", RegexOption.IGNORE_CASE)
    private val youTubeRegex = Regex("\\b(play|youtube) (.{2,50})", RegexOption.IGNORE_CASE)
    private val mapRegex = Regex("\\b(navigate|directions|map) (to )?(.{2,60})", RegexOption.IGNORE_CASE)
    private val searchRegex = Regex("\\b(search|google|web search)( for)? (.{2,60})", RegexOption.IGNORE_CASE)
    private val alarmRegex = Regex("\\b(set (an )?alarm( for)?) (.{2,20})", RegexOption.IGNORE_CASE)
    private val timerRegex = Regex("\\b(set (a )?timer( for)?) (.{1,20})", RegexOption.IGNORE_CASE)
    private val modelRegex = Regex("\\b(change|switch|load) (her )?model to ([\\w ]{2,24})", RegexOption.IGNORE_CASE)

    /** Seduce is tested before undress, and dress before undress, so they never get muddled. */
    fun match(raw: String): Command? {
        val text = raw.trim()
        if (text.isEmpty()) return null

        if (seduce.containsMatchIn(text)) return Command.Undress(seduce = true)
        if (dress.containsMatchIn(text)) return Command.Dress
        if (undress.containsMatchIn(text)) return Command.Undress(seduce = false)

        modelRegex.find(text)?.let { hit ->
            val wanted = hit.groupValues[3].trim().lowercase().replace(' ', '_')
            if (presets.contains(wanted)) return Command.Model(wanted)
        }

        if (text.lowercase().contains("dark") || text.lowercase().contains("light")) {
            if (Regex("\\b(make it|look|too) (dark|light)\\b", RegexOption.IGNORE_CASE).containsMatchIn(text)) {
                return Command.NewLook(defaultLook(text.lowercase().contains("dark")))
            }
        }

        for ((name, regex) in motions) if (regex.containsMatchIn(text)) return Command.Motion(name)
        for ((name, regex) in controls) if (regex.containsMatchIn(text)) return Command.Control(name, null)

        youTubeRegex.find(text)?.let { return Command.Control("youtube", it.groupValues[2].trim()) }
        callRegex.find(text)?.let { return Command.Control("call", it.groupValues[2].trim()) }
        smsRegex.find(text)?.let { return Command.Control("sms", it.groupValues[2].trim()) }
        mapRegex.find(text)?.let { return Command.Control("maps", it.groupValues[3].trim()) }
        searchRegex.find(text)?.let { return Command.Control("search", it.groupValues[3].trim()) }
        alarmRegex.find(text)?.let { return Command.Control("alarm", it.groupValues[4].trim()) }
        timerRegex.find(text)?.let { return Command.Control("timer", it.groupValues[4].trim()) }
        openRegex.find(text)?.let { return Command.Control("open", it.groupValues[2].trim()) }

        return null
    }

    private fun defaultLook(dark: Boolean) = if (dark) {
        Look(skin = "#e8b79c", hair = "#221a16", top = "#4a3a63", bottom = "#241f33", eye = "#3a2a22")
    } else {
        Look()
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
            "think" -> "Hmm."
            else -> "Okay."
        }
        is Command.NewLook -> "Trying it on."
        is Command.NewFigure -> "Shaping up."
        is Command.Model -> "Changing."
        is Command.Control -> "On it."
    }

    fun wakePhrase(word: String): String = word.trim().lowercase().ifBlank { "meera" }

    fun stripWake(text: String, word: String): String? {
        val w = wakePhrase(word)
        val lower = text.lowercase().trim()
        val at = lower.indexOf(w)
        if (at != 0) return null
        return text.trim().substring(w.length).trim(' ', ',', '.', '!', '?', ':')
    }

    fun figureFrom(json: Map<String, Float>, base: Figure): Figure = base.copy(
        height = json["height"] ?: base.height,
        weight = json["weight"] ?: base.weight,
        curves = json["curves"] ?: base.curves,
        shoulders = json["shoulders"] ?: base.shoulders,
        bust = json["bust"] ?: base.bust,
        legs = json["legs"] ?: base.legs
    )
}
