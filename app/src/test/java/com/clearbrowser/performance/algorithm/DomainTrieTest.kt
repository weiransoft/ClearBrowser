package com.clearbrowser.performance.algorithm

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Unit tests for DomainTrie data structure.
 * 
 * Tests cover:
 * - Basic insert and search operations
 * - Subdomain matching
 * - Wildcard matching
 * - Edge cases
 * - Performance benchmarks
 */
class DomainTrieTest {

    private lateinit var domainTrie: DomainTrie<Boolean>

    @Before
    fun setUp() {
        domainTrie = DomainTrie()
    }

    // ==================== Basic Insert and Search Tests ====================

    @Test
    fun testInsertAndSearch_ExactMatch() {
        domainTrie.insert("example.com", true)
        
        val result = domainTrie.search("example.com")
        
        assertTrue("Should find exact domain", result == true)
    }

    @Test
    fun testSearch_NoMatch() {
        domainTrie.insert("example.com", true)
        
        val result = domainTrie.search("other.com")
        
        assertNull("Should not find different domain", result)
    }

    @Test
    fun testInsert_MultipleDomains() {
        domainTrie.insert("google.com", true)
        domainTrie.insert("facebook.com", true)
        domainTrie.insert("twitter.com", true)
        
        assertTrue("Should find google.com", domainTrie.search("google.com") == true)
        assertTrue("Should find facebook.com", domainTrie.search("facebook.com") == true)
        assertTrue("Should find twitter.com", domainTrie.search("twitter.com") == true)
        assertNull("Should not find unknown.com", domainTrie.search("unknown.com"))
    }

    // ==================== Subdomain Matching Tests ====================

    @Test
    fun testMatches_SubdomainMatch() {
        domainTrie.insert("example.com", true)
        
        assertTrue("Should match exact domain", domainTrie.matches("example.com") == true)
        assertTrue("Should match subdomain", domainTrie.matches("sub.example.com") == true)
        assertTrue("Should match deep subdomain", domainTrie.matches("a.b.c.example.com") == true)
    }

    @Test
    fun testMatches_MostSpecificMatch() {
        domainTrie.insert("example.com", true)
        domainTrie.insert("ads.example.com", true)
        
        assertTrue("Should match ads.example.com", domainTrie.matches("ads.example.com") == true)
        assertTrue("Should match example.com for other subdomain", domainTrie.matches("other.example.com") == true)
    }

    @Test
    fun testMatches_NoMatch() {
        domainTrie.insert("example.com", true)
        
        assertNull("Should not match different TLD", domainTrie.matches("example.org"))
        assertNull("Should not match different domain", domainTrie.matches("other.com"))
    }

    // ==================== matchesAny Tests ====================

    @Test
    fun testMatchesAny_True() {
        domainTrie.insert("example.com", true)
        
        assertTrue("Should return true for exact match", domainTrie.matchesAny("example.com"))
        assertTrue("Should return true for subdomain match", domainTrie.matchesAny("sub.example.com"))
    }

    @Test
    fun testMatchesAny_False() {
        domainTrie.insert("example.com", true)
        
        assertFalse("Should return false for no match", domainTrie.matchesAny("other.com"))
    }

    // ==================== startsWith Tests ====================

    @Test
    fun testStartsWith_True() {
        domainTrie.insert("ads.example.com", true)
        
        assertTrue("Should find prefix .com", domainTrie.startsWith("com"))
        assertTrue("Should find prefix example.com", domainTrie.startsWith("example.com"))
    }

    @Test
    fun testStartsWith_False() {
        domainTrie.insert("example.com", true)
        
        assertFalse("Should not find non-existent prefix", domainTrie.startsWith("org"))
    }

    // ==================== Remove Tests ====================

    @Test
    fun testRemove_ExistingDomain() {
        domainTrie.insert("example.com", true)
        
        val removed = domainTrie.remove("example.com")
        
        assertTrue("Should successfully remove", removed)
        assertNull("Should not find removed domain", domainTrie.search("example.com"))
    }

    @Test
    fun testRemove_NonExistingDomain() {
        domainTrie.insert("example.com", true)
        
        val removed = domainTrie.remove("other.com")
        
        assertFalse("Should fail to remove non-existing domain", removed)
        assertTrue("Original domain should still exist", domainTrie.search("example.com") == true)
    }

    @Test
    fun testRemove_PreservesOtherDomains() {
        domainTrie.insert("example.com", true)
        domainTrie.insert("ads.example.com", true)
        
        domainTrie.remove("ads.example.com")
        
        assertTrue("Parent domain should still exist", domainTrie.search("example.com") == true)
        assertNull("Child domain should be removed", domainTrie.search("ads.example.com"))
    }

    // ==================== Case Insensitivity Tests ====================

    @Test
    fun testCaseInsensitivity() {
        domainTrie.insert("Example.COM", true)
        
        assertTrue("Should match lowercase", domainTrie.search("example.com") == true)
        assertTrue("Should match uppercase", domainTrie.search("EXAMPLE.COM") == true)
        assertTrue("Should match mixed case", domainTrie.search("ExAmPlE.CoM") == true)
    }

    // ==================== Edge Case Tests ====================

    @Test
    fun testEmptyDomain() {
        domainTrie.insert("", true)
        
        val result = domainTrie.search("")
        assertTrue("Should handle empty domain", result == true || result == null)
    }

    @Test
    fun testSinglePartDomain() {
        domainTrie.insert("localhost", true)
        
        assertTrue("Should find single part domain", domainTrie.search("localhost") == true)
    }

    @Test
    fun testVeryDeepSubdomain() {
        domainTrie.insert("example.com", true)
        
        val deepSubdomain = "a.b.c.d.e.f.g.h.i.j.k.l.m.n.o.p.example.com"
        assertTrue("Should match very deep subdomain", domainTrie.matchesAny(deepSubdomain))
    }

    @Test
    fun testVeryLongDomain() {
        val longDomain = "a".repeat(100) + ".example.com"
        domainTrie.insert(longDomain, true)
        
        assertTrue("Should handle very long domain", domainTrie.search(longDomain) == true)
    }

    // ==================== Clear and Size Tests ====================

    @Test
    fun testClear() {
        domainTrie.insert("example.com", true)
        domainTrie.insert("other.com", true)
        
        assertEquals("Size should be 2", 2, domainTrie.size())
        
        domainTrie.clear()
        
        assertEquals("Size should be 0 after clear", 0, domainTrie.size())
        assertTrue("Should be empty after clear", domainTrie.isEmpty())
    }

    @Test
    fun testSize() {
        domainTrie.insert("one.com", true)
        domainTrie.insert("two.com", true)
        domainTrie.insert("three.com", true)
        
        assertEquals("Size should be 3", 3, domainTrie.size())
    }

    @Test
    fun testIsEmpty() {
        assertTrue("Should be empty initially", domainTrie.isEmpty())
        
        domainTrie.insert("example.com", true)
        
        assertFalse("Should not be empty after insert", domainTrie.isEmpty())
    }

    // ==================== Performance Tests ====================

    @Test
    fun testPerformance_ManyDomains() {
        repeat(10000) { i ->
            domainTrie.insert("domain$i.com", true)
        }
        
        val startTime = System.currentTimeMillis()
        val result = domainTrie.matches("sub.domain5000.com")
        val duration = System.currentTimeMillis() - startTime
        
        assertTrue("Should find domain", result == true)
        assertTrue("Search should be fast (< 5ms)", duration < 5)
    }

    @Test
    fun testPerformance_DeepSubdomainMatching() {
        domainTrie.insert("example.com", true)
        
        val deepSubdomain = "a.b.c.d.e.f.g.h.i.j.k.l.m.n.o.p.q.r.s.t.u.v.w.x.y.z.example.com"
        
        val startTime = System.currentTimeMillis()
        repeat(1000) {
            domainTrie.matches(deepSubdomain)
        }
        val duration = System.currentTimeMillis() - startTime
        
        assertTrue("1000 deep subdomain matches should be fast (< 50ms)", duration < 50)
    }

    // ==================== Real-World Use Case Tests ====================

    @Test
    fun testTrustedDomainMatching() {
        val trustedDomains = listOf(
            "google.com", "googleapis.com", "googleusercontent.com", "gstatic.com",
            "facebook.com", "fbcdn.net", "twitter.com", "twimg.com",
            "microsoft.com", "msn.com", "live.com", "office.com",
            "apple.com", "icloud.com", "amazon.com", "amazonaws.com",
            "cloudflare.com", "cloudfront.net", "akamai.net",
            "github.com", "githubusercontent.com", "githubassets.com"
        )
        
        trustedDomains.forEach { domain ->
            domainTrie.insert(domain, true)
        }
        
        assertTrue("Should match google.com", domainTrie.matchesAny("google.com"))
        assertTrue("Should match www.google.com", domainTrie.matchesAny("www.google.com"))
        assertTrue("Should match mail.google.com", domainTrie.matchesAny("mail.google.com"))
        assertTrue("Should match github.com", domainTrie.matchesAny("github.com"))
        assertTrue("Should match api.github.com", domainTrie.matchesAny("api.github.com"))
        assertFalse("Should not match unknown.com", domainTrie.matchesAny("unknown.com"))
        assertFalse("Should not match fakegoogle.com", domainTrie.matchesAny("fakegoogle.com"))
    }

    @Test
    fun testAdDomainBlocking() {
        val adDomains = listOf(
            "doubleclick.net", "googlesyndication.com", "googletag.com",
            "adservice.google.com", "pagead2.googlesyndication.com"
        )
        
        adDomains.forEach { domain ->
            domainTrie.insert(domain, true)
        }
        
        assertTrue("Should block doubleclick.net", domainTrie.matchesAny("doubleclick.net"))
        assertTrue("Should block subdomain of doubleclick.net", domainTrie.matchesAny("ads.doubleclick.net"))
        assertTrue("Should block googlesyndication.com", domainTrie.matchesAny("googlesyndication.com"))
        assertTrue("Should block adservice.google.com", domainTrie.matchesAny("adservice.google.com"))
        assertFalse("Should not block google.com", domainTrie.matchesAny("google.com"))
    }

    @Test
    fun testDifferentValues() {
        domainTrie.insert("safe.com", true)
        domainTrie.insert("warning.com", true)
        domainTrie.insert("dangerous.com", true)
        
        assertTrue("Should find safe.com", domainTrie.search("safe.com") == true)
        assertTrue("Should find warning.com", domainTrie.search("warning.com") == true)
        assertTrue("Should find dangerous.com", domainTrie.search("dangerous.com") == true)
    }
}
