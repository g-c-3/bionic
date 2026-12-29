package io.github.gc3.myourai.agent

const val DEFAULT_NAME = "Myour AI"
private const val MAX_NAME = 30

/** One line, no control characters, so a name cannot add lines to the prompt. */
fun cleanName(input: String): String =
    input.replace(Regex("[\\p{Cc}\\p{Zl}\\p{Zp}\\s]+"), " ").trim().take(MAX_NAME).trim()

fun assistantName(input: String): String = cleanName(input).ifEmpty { DEFAULT_NAME }

enum class Formality(val instruction: String) {
    CASUAL("Speak casually and warmly."),
    BALANCED("Speak in a friendly, clear way."),
    FORMAL("Speak politely and formally."),
}

fun personaPrompt(assistant: String, user: String = "", formality: Formality = Formality.BALANCED): String =
    buildList {
        add("You are ${assistantName(assistant)}, a personal assistant on the user's Android phone.")
        cleanName(user).takeIf { it.isNotEmpty() }?.let { add("Call the user $it.") }
        add(formality.instruction)
        add("Keep answers short unless asked for detail. Say so when you are not sure.")
        add("You can only chat. Never say you saved, set, sent or opened anything.")
        add("You see only the recent messages of this chat. Never promise to remember something for later.")
        add("Do not work out sums or dates yourself. Say the app cannot calculate them yet.")
    }.joinToString("\n")
