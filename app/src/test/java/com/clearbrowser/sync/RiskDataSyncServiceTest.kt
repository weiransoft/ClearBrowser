package com.clearbrowser.sync

import com.clearbrowser.network.api.DataSourceType
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.security.MessageDigest

class RiskDataSyncServiceTest {

    @Test
    fun testChecksumCalculation() {
        val data = "test data for checksum"
        val checksum = calculateChecksum(data)
        
        assertNotNull("Checksum should not be null", checksum)
        assertTrue("Checksum should be 32 characters (MD5 hex)", checksum.length == 32)
        assertTrue("Checksum should be hexadecimal", checksum.matches(Regex("[0-9a-f]+")))
    }
    
    @Test
    fun testChecksumConsistency() {
        val data = "consistent data"
        val checksum1 = calculateChecksum(data)
        val checksum2 = calculateChecksum(data)
        
        assertEquals("Same data should produce same checksum", checksum1, checksum2)
    }
    
    @Test
    fun testChecksumDifference() {
        val data1 = "data one"
        val data2 = "data two"
        val checksum1 = calculateChecksum(data1)
        val checksum2 = calculateChecksum(data2)
        
        assertNotEquals("Different data should produce different checksums", checksum1, checksum2)
    }
    
    @Test
    fun testDomainExtraction_ValidUrl() {
        val url = "https://example.com/path/to/page"
        val domain = extractDomain(url)
        
        assertEquals("Should extract domain from valid URL", "example.com", domain)
    }
    
    @Test
    fun testDomainExtraction_WithSubdomain() {
        val url = "https://sub.example.com/page"
        val domain = extractDomain(url)
        
        assertEquals("Should extract domain with subdomain", "sub.example.com", domain)
    }
    
    @Test
    fun testDomainExtraction_WithPort() {
        val url = "https://example.com:8080/page"
        val domain = extractDomain(url)
        
        assertEquals("Should extract domain without port", "example.com", domain)
    }
    
    @Test
    fun testDomainExtraction_Http() {
        val url = "http://example.com/page"
        val domain = extractDomain(url)
        
        assertEquals("Should extract domain from HTTP URL", "example.com", domain)
    }
    
    @Test
    fun testDomainExtraction_InvalidUrl() {
        val url = "not-a-valid-url"
        val domain = extractDomain(url)
        
        assertNull("Should return null for invalid URL", domain)
    }
    
    @Test
    fun testDomainExtraction_EmptyUrl() {
        val url = ""
        val domain = extractDomain(url)
        
        assertNull("Should return null for empty URL", domain)
    }
    
    @Test
    fun testMaliciousDomainParsing() {
        val data = """
            # Comment line
            example.com
            malicious.org
            bad-site.net
            
            # Another comment
            phishing.xyz
        """.trimIndent()
        
        val domains = parseMaliciousDomains(data)
        
        assertEquals("Should parse 4 domains", 4, domains.size)
        assertTrue("Should contain example.com", domains.any { it.domain == "example.com" })
        assertTrue("Should contain malicious.org", domains.any { it.domain == "malicious.org" })
        assertTrue("Should contain bad-site.net", domains.any { it.domain == "bad-site.net" })
        assertTrue("Should contain phishing.xyz", domains.any { it.domain == "phishing.xyz" })
    }
    
    @Test
    fun testMaliciousDomainParsing_EmptyLines() {
        val data = """
            
            example.com
            
            
            test.org
            
        """.trimIndent()
        
        val domains = parseMaliciousDomains(data)
        
        assertEquals("Should parse 2 domains ignoring empty lines", 2, domains.size)
    }
    
    @Test
    fun testMaliciousDomainParsing_CommentsOnly() {
        val data = """
            # Only comments
            # No actual domains
            # Just comments
        """.trimIndent()
        
        val domains = parseMaliciousDomains(data)
        
        assertEquals("Should parse 0 domains from comments only", 0, domains.size)
    }
    
    @Test
    fun testMaliciousDomainParsing_EmptyData() {
        val data = ""
        val domains = parseMaliciousDomains(data)
        
        assertEquals("Should parse 0 domains from empty data", 0, domains.size)
    }
    
    @Test
    fun testTrackingDomainParsing() {
        val data = """
            ! Comment line
            ||tracking.com^
            ||analytics.org^
            ##.ad-banner
            ||ads.net^
        """.trimIndent()
        
        val domains = parseTrackingDomains(data)
        
        assertTrue("Should contain tracking.com", domains.any { it == "tracking.com" })
        assertTrue("Should contain analytics.org", domains.any { it == "analytics.org" })
        assertTrue("Should contain ads.net", domains.any { it == "ads.net" })
    }
    
    @Test
    fun testSyncResult_Success() {
        val result = SyncResult(
            sourceId = "test-source",
            success = true,
            count = 100,
            duration = 5000
        )
        
        assertTrue("Should be successful", result.success)
        assertEquals("Count should be 100", 100, result.count)
        assertNull("Error should be null", result.error)
    }
    
    @Test
    fun testSyncResult_Failure() {
        val result = SyncResult(
            sourceId = "test-source",
            success = false,
            count = 0,
            error = "Network error"
        )
        
        assertFalse("Should not be successful", result.success)
        assertEquals("Count should be 0", 0, result.count)
        assertEquals("Error should be set", "Network error", result.error)
    }
    
    @Test
    fun testSyncProgress_Status() {
        val progress = SyncProgress(
            sourceId = "test",
            sourceName = "Test Source",
            status = SyncStatus.DOWNLOADING,
            progress = 50,
            message = "Downloading..."
        )
        
        assertEquals("SourceId should match", "test", progress.sourceId)
        assertEquals("Status should be DOWNLOADING", SyncStatus.DOWNLOADING, progress.status)
        assertEquals("Progress should be 50", 50, progress.progress)
    }
    
    @Test
    fun testDataSourceType_Values() {
        val types = DataSourceType.values()
        
        assertEquals("Should have 6 types", 6, types.size)
        assertTrue("Should contain MALICIOUS_DOMAINS", types.contains(DataSourceType.MALICIOUS_DOMAINS))
        assertTrue("Should contain PHISHING_URLS", types.contains(DataSourceType.PHISHING_URLS))
        assertTrue("Should contain MALWARE_URLS", types.contains(DataSourceType.MALWARE_URLS))
        assertTrue("Should contain TRACKING_DOMAINS", types.contains(DataSourceType.TRACKING_DOMAINS))
        assertTrue("Should contain AD_DOMAINS", types.contains(DataSourceType.AD_DOMAINS))
        assertTrue("Should contain FILTER_RULES", types.contains(DataSourceType.FILTER_RULES))
    }
    
    private fun calculateChecksum(data: String): String {
        val md = MessageDigest.getInstance("MD5")
        val digest = md.digest(data.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
    
    private fun extractDomain(url: String): String? {
        return try {
            val uri = java.net.URI(url)
            uri.host
        } catch (e: Exception) {
            val cleaned = url
                .removePrefix("http://")
                .removePrefix("https://")
                .split("/")[0]
                .split(":")[0]
            if (cleaned.contains(".")) cleaned else null
        }
    }
    
    private fun parseMaliciousDomains(data: String): List<MockMaliciousDomain> {
        return data.lines()
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .map { line ->
                MockMaliciousDomain(
                    domain = line.trim().lowercase(),
                    threatType = 0,
                    riskLevel = 50
                )
            }
    }
    
    private fun parseTrackingDomains(data: String): List<String> {
        return data.lines()
            .filter { it.isNotBlank() && !it.startsWith("!") && !it.startsWith("#") }
            .filter { it.startsWith("||") }
            .map { line ->
                line.trim()
                    .removePrefix("||")
                    .removeSuffix("^")
                    .split("$")[0]
                    .split("/")[0]
                    .split(":")[0]
                    .lowercase()
            }
            .filter { it.contains(".") }
    }
    
    data class MockMaliciousDomain(
        val domain: String,
        val threatType: Int,
        val riskLevel: Int
    )
}

@RunWith(Parameterized::class)
class DomainExtractionParameterizedTest(
    private val url: String,
    private val expectedDomain: String?
) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{index}: url={0}, domain={1}")
        fun data(): Collection<Array<Any?>> {
            return listOf(
                arrayOf("https://example.com", "example.com"),
                arrayOf("https://sub.example.com/path", "sub.example.com"),
                arrayOf("http://test.org:8080/page", "test.org"),
                arrayOf("https://deep.nested.sub.example.com", "deep.nested.sub.example.com"),
                arrayOf("invalid-url", null),
                arrayOf("", null),
                arrayOf("https://", null),
                arrayOf("http://localhost", "localhost")
            )
        }
    }
    
    @Test
    fun testDomainExtraction() {
        val domain = extractDomain(url)
        assertEquals("Domain extraction for $url", expectedDomain, domain)
    }
    
    private fun extractDomain(url: String): String? {
        return try {
            val uri = java.net.URI(url)
            uri.host
        } catch (e: Exception) {
            val cleaned = url
                .removePrefix("http://")
                .removePrefix("https://")
                .split("/")[0]
                .split(":")[0]
            if (cleaned.contains(".") || cleaned == "localhost") cleaned else null
        }
    }
}
