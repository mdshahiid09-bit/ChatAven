package com.chataven.android

import com.chataven.android.core.SecretMasker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecretMaskerTest {

    @Test
    fun masksGitHubPersonalAccessTokens() {
        val raw = "Using token ghp_1234567890abcdefghijklmnopQRSTUVWX99 for clone"
        val masked = SecretMasker.mask(raw)
        assertFalse(masked.contains("ghp_1234567890"))
        assertTrue(masked.contains("REDACTED"))
    }

    @Test
    fun masksFineGrainedGitHubPatAndBearer() {
        val raw = "Authorization: Bearer supersecret_token_value_12345 and github_pat_11AAAABBBBCCCCDDDDEEEEFFFF"
        val masked = SecretMasker.mask(raw)
        assertFalse(masked.contains("supersecret_token_value_12345"))
        assertFalse(masked.contains("github_pat_11AAAABBBB"))
    }

    @Test
    fun preservesNormalLogMessages() {
        val safe = "Cloud build #42 queued on main branch"
        assertEquals(safe, SecretMasker.mask(safe))
    }
}
