package com.aibuilt.meera.model

import kotlinx.serialization.Serializable

@Serializable
data class Message(
    val role: String,
    val text: String,
    val at: Long = System.currentTimeMillis()
)

@Serializable
data class Look(
    val skin: String = "#f0c4ab",
    val hair: String = "#3a2a25",
    val top: String = "#b9c8f0",
    val bottom: String = "#3d4a6b",
    val eye: String = "#4a3a2a"
)

@Serializable
data class Figure(
    val height: Float = 0.5f,
    val weight: Float = 0.5f,
    val curves: Float = 0.5f,
    val shoulders: Float = 0.5f,
    val bust: Float = 0.5f,
    val legs: Float = 0.5f
)

@Serializable
data class Outfit(
    val name: String = "",
    val top: String = "#b9c8f0",
    val bottom: String = "#3d4a6b"
)

sealed class Command {
    data class Undress(val seduce: Boolean) : Command()
    data object Dress : Command()
    data class Motion(val name: String) : Command()
    data class Control(val what: String, val arg: String?) : Command()
    data class NewLook(val look: Look) : Command()
    data class NewFigure(val figure: Figure) : Command()
    data class Model(val file: String) : Command()
}

sealed class Action {
    data class Undress(val seduce: Boolean) : Action()
    data object Dress : Action()
    data class Motion(val name: String) : Action()
    data class LookChanged(val look: Look) : Action()
    data class FigureChanged(val figure: Figure) : Action()
    data class OutfitChanged(val outfit: Outfit) : Action()
    data class Speak(val text: String) : Action()
}

data class LlmReply(val text: String, val action: Action?)
