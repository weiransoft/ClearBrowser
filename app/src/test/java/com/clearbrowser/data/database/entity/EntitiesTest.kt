package com.clearbrowser.data.database.entity

import org.junit.Assert.*
import org.junit.Test

/**
 * Unit tests for database entities.
 * 
 * Tests cover:
 * - Entity creation
 * - Property validation
 * - Type constants
 */
class EntitiesTest {

    // ==================== FilterRuleEntity Tests ====================

    @Test
    fun testFilterRuleEntity_Creation() {
        val entity = FilterRuleEntity(
            id = 1,
            ruleText = "||ads.example.com^",
            ruleType = FilterRuleEntity.TYPE_URL,
            listName = "EasyList",
            isEnabled = true,
            createdAt = System.currentTimeMillis()
        )
        
        assertEquals("ID should match", 1L, entity.id)
        assertEquals("Rule text should match", "||ads.example.com^", entity.ruleText)
        assertEquals("Rule type should match", FilterRuleEntity.TYPE_URL, entity.ruleType)
        assertEquals("List name should match", "EasyList", entity.listName)
        assertTrue("Should be enabled", entity.isEnabled)
    }

    @Test
    fun testFilterRuleEntity_Types() {
        assertEquals("URL type should be 0", 0, FilterRuleEntity.TYPE_URL)
        assertEquals("CSS type should be 1", 1, FilterRuleEntity.TYPE_CSS)
        assertEquals("Script type should be 2", 2, FilterRuleEntity.TYPE_SCRIPT)
    }

    // ==================== UserRuleEntity Tests ====================

    @Test
    fun testUserRuleEntity_Creation() {
        val entity = UserRuleEntity(
            id = 1,
            ruleText = "||custom.ads.com^",
            ruleType = UserRuleEntity.TYPE_URL,
            category = UserRuleEntity.CATEGORY_AD,
            domain = "example.com",
            isEnabled = true,
            createdAt = System.currentTimeMillis()
        )
        
        assertEquals("ID should match", 1L, entity.id)
        assertEquals("Rule text should match", "||custom.ads.com^", entity.ruleText)
        assertEquals("Domain should match", "example.com", entity.domain)
        assertTrue("Should be enabled", entity.isEnabled)
    }

    @Test
    fun testUserRuleEntity_Types() {
        assertEquals("URL type should be 0", 0, UserRuleEntity.TYPE_URL)
        assertEquals("CSS type should be 1", 1, UserRuleEntity.TYPE_CSS)
        assertEquals("Script type should be 2", 2, UserRuleEntity.TYPE_SCRIPT)
    }

    @Test
    fun testUserRuleEntity_Categories() {
        assertEquals("AD category should be 0", 0, UserRuleEntity.CATEGORY_AD)
        assertEquals("POPUP category should be 1", 1, UserRuleEntity.CATEGORY_POPUP)
        assertEquals("REDIRECT category should be 2", 2, UserRuleEntity.CATEGORY_REDIRECT)
        assertEquals("TRACKER category should be 3", 3, UserRuleEntity.CATEGORY_TRACKER)
    }

    // ==================== MaliciousDomainEntity Tests ====================

    @Test
    fun testMaliciousDomainEntity_Creation() {
        val entity = MaliciousDomainEntity(
            id = 1,
            domain = "malware.example.com",
            threatType = MaliciousDomainEntity.THREAT_MALWARE,
            sourceId = "source1",
            riskLevel = MaliciousDomainEntity.THREAT_RISK_LEVEL_HIGH
        )
        
        assertEquals("ID should match", 1L, entity.id)
        assertEquals("Domain should match", "malware.example.com", entity.domain)
        assertEquals("Threat type should match", MaliciousDomainEntity.THREAT_MALWARE, entity.threatType)
        assertEquals("Source ID should match", "source1", entity.sourceId)
    }

    @Test
    fun testMaliciousDomainEntity_ThreatTypes() {
        assertEquals("MALWARE should be 0", 0, MaliciousDomainEntity.THREAT_MALWARE)
        assertEquals("PHISHING should be 1", 1, MaliciousDomainEntity.THREAT_PHISHING)
        assertEquals("SPAM should be 2", 2, MaliciousDomainEntity.THREAT_SPAM)
        assertEquals("SCAM should be 3", 3, MaliciousDomainEntity.THREAT_SCAM)
    }

    // ==================== HistoryEntity Tests ====================

    @Test
    fun testHistoryEntity_Creation() {
        val timestamp = System.currentTimeMillis()
        val entity = HistoryEntity(
            id = 1,
            url = "https://example.com/page",
            title = "Example Page",
            visitedAt = timestamp
        )
        
        assertEquals("ID should match", 1L, entity.id)
        assertEquals("URL should match", "https://example.com/page", entity.url)
        assertEquals("Title should match", "Example Page", entity.title)
        assertEquals("Visited at should match", timestamp, entity.visitedAt)
    }

    // ==================== BookmarkEntity Tests ====================

    @Test
    fun testBookmarkEntity_Creation() {
        val entity = BookmarkEntity(
            id = 1,
            url = "https://example.com",
            title = "Example",
            favicon = null,
            createdAt = System.currentTimeMillis()
        )
        
        assertEquals("ID should match", 1L, entity.id)
        assertEquals("URL should match", "https://example.com", entity.url)
        assertEquals("Title should match", "Example", entity.title)
    }

    // ==================== WhitelistEntity Tests ====================

    @Test
    fun testWhitelistEntity_Creation() {
        val entity = WhitelistEntity(
            id = 1,
            domain = "example.com",
            whitelistType = WhitelistEntity.TYPE_AD,
            createdAt = System.currentTimeMillis()
        )
        
        assertEquals("ID should match", 1L, entity.id)
        assertEquals("Domain should match", "example.com", entity.domain)
        assertEquals("Whitelist type should match", WhitelistEntity.TYPE_AD, entity.whitelistType)
    }

    @Test
    fun testWhitelistEntity_Types() {
        assertEquals("AD type should be 0", 0, WhitelistEntity.TYPE_AD)
        assertEquals("TRACKER type should be 1", 1, WhitelistEntity.TYPE_TRACKER)
        assertEquals("ALL type should be 2", 2, WhitelistEntity.TYPE_ALL)
    }

    // ==================== RiskDataSourceEntity Tests ====================

    @Test
    fun testRiskDataSourceEntity_Creation() {
        val entity = RiskDataSourceEntity(
            id = 1,
            sourceId = "source1",
            name = "Test Source",
            url = "https://api.example.com/threats",
            type = RiskDataSourceEntity.TYPE_MALICIOUS_DOMAINS,
            isEnabled = true,
            lastSyncAt = System.currentTimeMillis(),
            lastSyncSuccess = true,
            lastSyncCount = 100
        )
        
        assertEquals("Source ID should match", "source1", entity.sourceId)
        assertEquals("Name should match", "Test Source", entity.name)
        assertEquals("URL should match", "https://api.example.com/threats", entity.url)
        assertTrue("Should be enabled", entity.isEnabled)
        assertTrue("Last sync should be success", entity.lastSyncSuccess)
        assertEquals("Last sync count should match", 100, entity.lastSyncCount)
    }

    @Test
    fun testRiskDataSourceEntity_Types() {
        assertEquals("MALICIOUS_DOMAINS should be 0", 0, RiskDataSourceEntity.TYPE_MALICIOUS_DOMAINS)
        assertEquals("PHISHING_URLS should be 1", 1, RiskDataSourceEntity.TYPE_PHISHING_URLS)
        assertEquals("MALWARE_URLS should be 2", 2, RiskDataSourceEntity.TYPE_MALWARE_URLS)
    }

    // ==================== BlockStatisticsEntity Tests ====================

    @Test
    fun testBlockStatisticsEntity_Creation() {
        val entity = BlockStatisticsEntity(
            id = 1,
            date = "2024-01-15",
            adsBlocked = 100,
            trackersBlocked = 50,
            threatsBlocked = 10,
            popupsBlocked = 5
        )
        
        assertEquals("ID should match", 1L, entity.id)
        assertEquals("Date should match", "2024-01-15", entity.date)
        assertEquals("Ads blocked should match", 100, entity.adsBlocked)
        assertEquals("Trackers blocked should match", 50, entity.trackersBlocked)
        assertEquals("Threats blocked should match", 10, entity.threatsBlocked)
        assertEquals("Popups blocked should match", 5, entity.popupsBlocked)
    }

    // ==================== MaliciousUrlEntity Tests ====================

    @Test
    fun testMaliciousUrlEntity_Creation() {
        val entity = MaliciousUrlEntity(
            id = 1,
            urlHash = "abc123",
            url = "https://malware.example.com",
            threatType = MaliciousUrlEntity.THREAT_MALWARE,
            riskScore = 90
        )
        
        assertEquals("ID should match", 1L, entity.id)
        assertEquals("URL hash should match", "abc123", entity.urlHash)
        assertEquals("URL should match", "https://malware.example.com", entity.url)
        assertEquals("Threat type should match", MaliciousUrlEntity.THREAT_MALWARE, entity.threatType)
        assertEquals("Risk score should match", 90, entity.riskScore)
    }

    // ==================== Entity Copy Tests ====================

    @Test
    fun testFilterRuleEntity_Copy() {
        val original = FilterRuleEntity(
            id = 1,
            ruleText = "||ads.example.com^",
            ruleType = 0,
            listName = "EasyList",
            isEnabled = true,
            createdAt = 1000
        )
        
        val copy = original.copy(isEnabled = false)
        
        assertEquals("ID should be same", original.id, copy.id)
        assertEquals("Rule text should be same", original.ruleText, copy.ruleText)
        assertFalse("isEnabled should be changed", copy.isEnabled)
    }
}
