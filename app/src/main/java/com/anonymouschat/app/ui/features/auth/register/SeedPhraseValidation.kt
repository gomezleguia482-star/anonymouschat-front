package com.anonymouschat.app.ui.features.auth.register
data class SeedPhraseValidation(
    val isLengthValid: Boolean,
    val hasUppercase: Boolean,
    val hasNumbers: Boolean,
    val hasNoSpaces: Boolean,
    val hasSymbols: Boolean,
    val isNotSimplePattern: Boolean,
    val hasNoLongRepetitiveRuns: Boolean
) {
    val isAllValid: Boolean
        get() = isLengthValid && hasUppercase && hasNumbers && hasNoSpaces &&
                hasSymbols && isNotSimplePattern && hasNoLongRepetitiveRuns
}

object SeedPhraseValidator {

    private const val MIN_LENGTH = 10
    private const val MAX_REPEAT_RUN = 3

    private val knownSequences = listOf(
        "0123456789", "1234567890", "9876543210",
        "abcdefghij", "abcdefghijklmnopqrstuvwxyz",
        "qwertyuiop", "qwerty", "asdfghjkl", "zxcvbnm"
    )

    fun validate(seedPhrase: String): SeedPhraseValidation {
        val lower = seedPhrase.lowercase()

        val isLengthValid = seedPhrase.length >= MIN_LENGTH
        val hasUppercase = seedPhrase.any { it.isUpperCase() }
        val hasNumbers = seedPhrase.any { it.isDigit() }
        val hasNoSpaces = !seedPhrase.contains(" ")
        val hasSymbols = seedPhrase.any { !it.isLetterOrDigit() }

        val isNotSimplePattern = knownSequences.none { lower.contains(it) }

        val hasNoLongRepetitiveRuns = run {
            var runLength = 1
            var maxRun = 1
            for (i in 1 until seedPhrase.length) {
                if (seedPhrase[i] == seedPhrase[i - 1]) {
                    runLength++
                    maxRun = maxOf(maxRun, runLength)
                } else {
                    runLength = 1
                }
            }
            maxRun <= MAX_REPEAT_RUN
        }

        return SeedPhraseValidation(
            isLengthValid = isLengthValid,
            hasUppercase = hasUppercase,
            hasNumbers = hasNumbers,
            hasNoSpaces = hasNoSpaces,
            hasSymbols = hasSymbols,
            isNotSimplePattern = isNotSimplePattern,
            hasNoLongRepetitiveRuns = hasNoLongRepetitiveRuns
        )
    }
}