package com.example.ui.screens

// A nickname is optional. Keep multilingual names, reject obvious contact details.
internal fun safeNickname(value: String): Boolean =
    value.length <= 20 && value.none { it in "@.:/\\" || it.isISOControl() } &&
        value.count { it.isDigit() } < 7
