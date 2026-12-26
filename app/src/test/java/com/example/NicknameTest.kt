package com.example

import com.example.ui.screens.safeNickname
import org.junit.Assert.*
import org.junit.Test

class NicknameTest {
    @Test fun nicknameMayBeBlankAndMultilingual() {
        for (value in listOf("", "Speedster", "Rio_42", "गणित", "天才")) assertTrue(safeNickname(value))
        for (value in listOf("mail@example.org", "test.example", "123 456 789", "A".repeat(21))) assertFalse(safeNickname(value))
    }
}
