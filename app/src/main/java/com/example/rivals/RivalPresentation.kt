package com.example.rivals

internal typealias StateMap = Map<String, Any?>
internal typealias Send = (String, StateMap) -> Unit
internal fun StateMap.text(name: String) = this[name] as? String ?: ""
internal fun StateMap.number(name: String) = (this[name] as? Number)?.toInt() ?: 0
internal fun StateMap.people() = (get("friends") as? List<*>)?.filterIsInstance<Map<*, *>>().orEmpty()
internal val modes = linkedMapOf("Mixed" to "Mixed", "+" to "Addition", "−" to "Subtraction", "×" to "Multiplication", "÷" to "Division")
internal fun StateMap.rules() = "${modes[text("mode")] ?: "Mixed"}  ·  ${text("level")}  ·  60s"

internal fun StateMap.friendCodeProblem(code: String): String = when {
    code.isEmpty() -> ""
    code == text("code") -> "That’s your code. Enter your friend’s instead."
    people().any { it["code"] == code } -> "Check Friends for this player or a pending request."
    code.length == 6 && code.startsWith("0") -> "Check your friend’s code. It can’t start with zero."
    else -> ""
}

internal fun StateMap.canRequest(code: String) =
    code.length == 6 && code.all { it in '0'..'9' } && friendCodeProblem(code).isEmpty()

// The server gives +2 for a correct answer and -1 for a mistake.
// Adding the number attempted cancels the mistakes, leaving three per correct answer.
internal fun StateMap.correctCount(): Int {
    val attempts = number("index").coerceAtLeast(0)
    return ((number("score") + attempts) / 3).coerceIn(0, attempts)
}
