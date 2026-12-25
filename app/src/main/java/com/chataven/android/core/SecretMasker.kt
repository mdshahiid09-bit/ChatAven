package com.chataven.android.core

object SecretMasker {
    private val patterns = listOf(
        Regex("\\b(ghp|gho|ghu|ghs|github_pat)_[A-Za-z0-9_]{12,}\\b") to "$1_***MASKED***",
        Regex("\\bAIza[0-9A-Za-z\\-_]{20,}\\b") to "AIza***MASKED***",
        Regex("\\bya29\\.[0-9A-Za-z\\-_]{16,}\\b") to "ya29.***MASKED***",
        Regex("(?i)(Bearer\\s+)[A-Za-z0-9\\-._~+/]+=*") to "$1***MASKED***",
        Regex("4/0[A-Za-z0-9\\-_]{16,}") to "4/0***MASKED***"
    )

    fun mask(raw: String): String {
        var result = raw
        for ((regex, replacement) in patterns) {
            result = regex.replace(result, replacement)
        }
        return result
    }
}
