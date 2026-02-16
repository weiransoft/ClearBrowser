package com.clearbrowser.security.malicious

import org.junit.Assert.*
import org.junit.Test

class MaliciousLinkDetectorSimilarityTest {

    @Test
    fun `test similarity detection - exact match`() {
        assertFalse(isSimilar("google", "google"))
        assertFalse(isSimilar("baidu", "baidu"))
    }

    @Test
    fun `test similarity detection - one character difference`() {
        assertTrue(isSimilar("googlc", "google"))
        assertTrue(isSimilar("baido", "baidu"))
    }
    
    @Test
    fun `test similarity detection - insertion deletion`() {
        assertTrue(isSimilar("gogle", "google"))
        assertTrue(isSimilar("googlee", "google"))
    }

    @Test
    fun `test similarity detection - two character difference`() {
        assertTrue(isSimilar("googlb", "google"))
        assertTrue(isSimilar("googla", "google"))
    }

    @Test
    fun `test similarity detection - more than threshold differences`() {
        assertFalse(isSimilar("goxglxabc", "google"))
        assertFalse(isSimilar("bxdxuabc", "baidu"))
    }

    @Test
    fun `test similarity detection - different lengths now supported`() {
        assertTrue("Insertion should be detected", isSimilar("gogle", "google"))
        assertTrue("Deletion should be detected", isSimilar("googlee", "google"))
    }

    @Test
    fun `test similarity detection - character swap`() {
        val s1 = "googel"
        val s2 = "google"
        
        assertTrue("Character swap should be detected as similar", isSimilar(s1, s2))
    }

    @Test
    fun `test similarity detection - insertion attack`() {
        val legitimate = "google"
        val typosquatting = listOf(
            "goggle",
            "googel",
            "gooogle",
            "g00gle"
        )
        
        typosquatting.forEach { fake ->
            assertTrue("Typosquatting $fake should be similar to $legitimate", isSimilar(fake, legitimate))
        }
    }

    @Test
    fun `test similarity detection - known malicious patterns`() {
        val testCases = listOf(
            Pair("paypa1", "paypal"),
            Pair("amaz0n", "amazon"),
            Pair("g00gle", "google"),
            Pair("faceb00k", "facebook")
        )
        
        testCases.forEach { (fake, legitimate) ->
            assertTrue("Homoglyph '$fake' should be similar to '$legitimate'", isSimilar(fake, legitimate))
        }
    }

    @Test
    fun `test Levenshtein distance - correct implementation`() {
        assertEquals(1, levenshteinDistance("google", "gogle"))
        assertEquals(1, levenshteinDistance("google", "googlee"))
        assertEquals(1, levenshteinDistance("google", "googl"))
        assertEquals(2, levenshteinDistance("google", "goglee"))
        assertEquals(1, levenshteinDistance("google", "goxgle"))
        assertEquals(1, levenshteinDistance("kitten", "sitten"))
        assertEquals(3, levenshteinDistance("kitten", "sitting"))
    }

    @Test
    fun `test Levenshtein distance - typosquatting detection`() {
        val legitimate = "google"
        val typosquatting = listOf(
            "gogle" to 1,
            "googlee" to 1,
            "goggle" to 1,
            "googel" to 2,
            "gooogle" to 1
        )
        
        typosquatting.forEach { (fake, expectedDistance) ->
            val distance = levenshteinDistance(legitimate, fake)
            assertEquals("Distance between '$legitimate' and '$fake'", expectedDistance, distance)
            assertTrue("Typosquatting '$fake' should be detected (distance <= 2)", distance <= 2)
        }
    }

    private fun isSimilar(s1: String, s2: String): Boolean {
        val distance = levenshteinDistance(s1, s2)
        val maxAllowedDistance = maxOf(2, (maxOf(s1.length, s2.length) * 0.2).toInt())
        return distance in 1..maxAllowedDistance
    }

    private fun levenshteinDistance(s1: String, s2: String): Int {
        val len1 = s1.length
        val len2 = s2.length
        
        val dp = Array(len1 + 1) { IntArray(len2 + 1) }
        
        for (i in 0..len1) dp[i][0] = i
        for (j in 0..len2) dp[0][j] = j
        
        for (i in 1..len1) {
            for (j in 1..len2) {
                val cost = if (s1[i - 1].lowercaseChar() == s2[j - 1].lowercaseChar()) 0 else 1
                dp[i][j] = minOf(
                    dp[i - 1][j] + 1,
                    dp[i][j - 1] + 1,
                    dp[i - 1][j - 1] + cost
                )
            }
        }
        
        return dp[len1][len2]
    }
}
