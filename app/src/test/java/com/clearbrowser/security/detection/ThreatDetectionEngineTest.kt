package com.clearbrowser.security.detection

import org.junit.Assert.*
import org.junit.Test

/**
 * Unit tests for ThreatDetectionEngine.
 * 
 * Tests cover:
 * - Threat type classification
 * - Threat action determination
 * - Detection context handling
 * - Threat result structure
 */
class ThreatDetectionEngineTest {

    // ==================== Threat Type Enum Tests ====================

    @Test
    fun testThreatTypeEnum_Values() {
        val expectedTypes = listOf(
            ThreatDetectionEngine.ThreatType.UNKNOWN,
            ThreatDetectionEngine.ThreatType.AD,
            ThreatDetectionEngine.ThreatType.TRACKER,
            ThreatDetectionEngine.ThreatType.MALICIOUS_LINK,
            ThreatDetectionEngine.ThreatType.PHISHING,
            ThreatDetectionEngine.ThreatType.SUSPICIOUS_SCRIPT,
            ThreatDetectionEngine.ThreatType.HIDDEN_REDIRECT
        )
        
        expectedTypes.forEach { type ->
            assertNotNull("ThreatType should exist: $type", type)
        }
    }

    // ==================== Threat Action Enum Tests ====================

    @Test
    fun testThreatActionEnum_Values() {
        val expectedActions = listOf(
            ThreatDetectionEngine.ThreatAction.ALLOW,
            ThreatDetectionEngine.ThreatAction.WARN,
            ThreatDetectionEngine.ThreatAction.BLOCK
        )
        
        expectedActions.forEach { action ->
            assertNotNull("ThreatAction should exist: $action", action)
        }
    }

    // ==================== Resource Type Enum Tests ====================

    @Test
    fun testResourceTypeEnum_Values() {
        val expectedTypes = listOf(
            ThreatDetectionEngine.ResourceType.MAIN_FRAME,
            ThreatDetectionEngine.ResourceType.SUB_FRAME,
            ThreatDetectionEngine.ResourceType.SCRIPT,
            ThreatDetectionEngine.ResourceType.IMAGE,
            ThreatDetectionEngine.ResourceType.STYLESHEET,
            ThreatDetectionEngine.ResourceType.XHR,
            ThreatDetectionEngine.ResourceType.OTHER
        )
        
        expectedTypes.forEach { type ->
            assertNotNull("ResourceType should exist: $type", type)
        }
    }

    // ==================== Detection Context Tests ====================

    @Test
    fun testDetectionContext_Properties() {
        val context = ThreatDetectionEngine.DetectionContext(
            url = "https://example.com/page",
            pageUrl = "https://referrer.com",
            isMainFrame = false,
            resourceType = ThreatDetectionEngine.ResourceType.SCRIPT,
            timestamp = 123456789L
        )
        
        assertEquals("URL should match", "https://example.com/page", context.url)
        assertEquals("Page URL should match", "https://referrer.com", context.pageUrl)
        assertFalse("isMainFrame should be false", context.isMainFrame)
        assertEquals("Resource type should match", 
            ThreatDetectionEngine.ResourceType.SCRIPT, context.resourceType)
        assertEquals("Timestamp should match", 123456789L, context.timestamp)
    }

    // ==================== Threat Result Tests ====================

    @Test
    fun testThreatResult_Properties() {
        val result = ThreatDetectionEngine.ThreatResult(
            isThreat = true,
            threatType = ThreatDetectionEngine.ThreatType.AD,
            riskScore = 75,
            confidence = 0.85f,
            reasons = listOf("ad_keyword", "tracking_domain"),
            action = ThreatDetectionEngine.ThreatAction.WARN
        )
        
        assertTrue("isThreat should be true", result.isThreat)
        assertEquals("Threat type should match", ThreatDetectionEngine.ThreatType.AD, result.threatType)
        assertEquals("Risk score should match", 75, result.riskScore)
        assertEquals("Confidence should match", 0.85f, result.confidence, 0.01f)
        assertEquals("Reasons should match", 2, result.reasons.size)
        assertEquals("Action should match", ThreatDetectionEngine.ThreatAction.WARN, result.action)
    }

    @Test
    fun testThreatResult_Allow() {
        val result = ThreatDetectionEngine.ThreatResult(
            isThreat = false,
            threatType = ThreatDetectionEngine.ThreatType.UNKNOWN,
            riskScore = 0,
            confidence = 0f,
            reasons = emptyList(),
            action = ThreatDetectionEngine.ThreatAction.ALLOW
        )
        
        assertFalse("isThreat should be false", result.isThreat)
        assertEquals("Risk score should be 0", 0, result.riskScore)
        assertEquals("Action should be ALLOW", ThreatDetectionEngine.ThreatAction.ALLOW, result.action)
    }

    @Test
    fun testThreatResult_Block() {
        val result = ThreatDetectionEngine.ThreatResult(
            isThreat = true,
            threatType = ThreatDetectionEngine.ThreatType.MALICIOUS_LINK,
            riskScore = 95,
            confidence = 0.98f,
            reasons = listOf("malicious_database", "phishing_pattern"),
            action = ThreatDetectionEngine.ThreatAction.BLOCK
        )
        
        assertTrue("isThreat should be true", result.isThreat)
        assertEquals("Risk score should be high", 95, result.riskScore)
        assertEquals("Action should be BLOCK", ThreatDetectionEngine.ThreatAction.BLOCK, result.action)
    }

    // ==================== Threat Type Tests ====================

    @Test
    fun testThreatType_Unknown() {
        val type = ThreatDetectionEngine.ThreatType.UNKNOWN
        assertNotNull("UNKNOWN type should exist", type)
    }

    @Test
    fun testThreatType_Ad() {
        val type = ThreatDetectionEngine.ThreatType.AD
        assertNotNull("AD type should exist", type)
    }

    @Test
    fun testThreatType_Tracker() {
        val type = ThreatDetectionEngine.ThreatType.TRACKER
        assertNotNull("TRACKER type should exist", type)
    }

    @Test
    fun testThreatType_MaliciousLink() {
        val type = ThreatDetectionEngine.ThreatType.MALICIOUS_LINK
        assertNotNull("MALICIOUS_LINK type should exist", type)
    }

    @Test
    fun testThreatType_Phishing() {
        val type = ThreatDetectionEngine.ThreatType.PHISHING
        assertNotNull("PHISHING type should exist", type)
    }

    // ==================== Action Tests ====================

    @Test
    fun testAction_Allow() {
        val action = ThreatDetectionEngine.ThreatAction.ALLOW
        assertNotNull("ALLOW action should exist", action)
    }

    @Test
    fun testAction_Warn() {
        val action = ThreatDetectionEngine.ThreatAction.WARN
        assertNotNull("WARN action should exist", action)
    }

    @Test
    fun testAction_Block() {
        val action = ThreatDetectionEngine.ThreatAction.BLOCK
        assertNotNull("BLOCK action should exist", action)
    }

    // ==================== Resource Type Tests ====================

    @Test
    fun testResourceType_MainFrame() {
        val type = ThreatDetectionEngine.ResourceType.MAIN_FRAME
        assertNotNull("MAIN_FRAME type should exist", type)
    }

    @Test
    fun testResourceType_Script() {
        val type = ThreatDetectionEngine.ResourceType.SCRIPT
        assertNotNull("SCRIPT type should exist", type)
    }

    @Test
    fun testResourceType_Image() {
        val type = ThreatDetectionEngine.ResourceType.IMAGE
        assertNotNull("IMAGE type should exist", type)
    }

    @Test
    fun testResourceType_XHR() {
        val type = ThreatDetectionEngine.ResourceType.XHR
        assertNotNull("XHR type should exist", type)
    }

    // ==================== Clickjacking Protection Tests ====================

    @Test
    fun testGetClickjackingProtectionScript() {
        val script = ThreatDetectionEngine.getClickjackingProtectionScript()
        assertNotNull("Should return protection script", script)
        assertTrue("Script should not be empty", script.isNotEmpty())
    }

    // ==================== Threat Result Copy Tests ====================

    @Test
    fun testThreatResult_Copy() {
        val original = ThreatDetectionEngine.ThreatResult(
            isThreat = true,
            threatType = ThreatDetectionEngine.ThreatType.AD,
            riskScore = 50,
            confidence = 0.7f,
            reasons = listOf("ad_keyword"),
            action = ThreatDetectionEngine.ThreatAction.WARN
        )
        
        val copy = original.copy(riskScore = 80)
        
        assertEquals("isThreat should be same", original.isThreat, copy.isThreat)
        assertEquals("Risk score should be changed", 80, copy.riskScore)
        assertEquals("Threat type should be same", original.threatType, copy.threatType)
    }

    // ==================== Detection Context Copy Tests ====================

    @Test
    fun testDetectionContext_Copy() {
        val original = ThreatDetectionEngine.DetectionContext(
            url = "https://example.com/page",
            pageUrl = "https://referrer.com",
            isMainFrame = true,
            resourceType = ThreatDetectionEngine.ResourceType.MAIN_FRAME
        )
        
        val copy = original.copy(isMainFrame = false)
        
        assertEquals("URL should be same", original.url, copy.url)
        assertFalse("isMainFrame should be changed", copy.isMainFrame)
    }
}
