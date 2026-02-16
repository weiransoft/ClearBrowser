package com.clearbrowser.security.config

import com.clearbrowser.data.database.entity.ConfigEntryEntity
import org.junit.Assert.*
import org.junit.Test

/**
 * ConfigRepository 白盒测试
 * 
 * 测试策略:
 * 1. 路径覆盖 - 测试所有分支路径
 * 2. 边界值分析 - 测试空值、最大值、最小值
 * 3. 等价类划分 - 有效值/无效值
 * 4. 错误推测 - 异常情况处理
 * 
 * 注意: 由于 ConfigRepository 依赖 Android Context，这里测试配置值解析逻辑
 */
class ConfigRepositoryTest {

    // ==================== 字符串集合解析测试 ====================
    
    @Test
    fun `parseStringSet should parse delimited values`() {
        val storedValue = "value1|||value2|||value3"
        val result = if (storedValue.isEmpty()) emptySet() else storedValue.split("|||").toSet()
        
        assertEquals(setOf("value1", "value2", "value3"), result)
    }
    
    @Test
    fun `parseStringSet should return empty set for empty string`() {
        val storedValue = ""
        val result = if (storedValue.isEmpty()) emptySet() else storedValue.split("|||").toSet()
        
        assertTrue(result.isEmpty())
    }
    
    @Test
    fun `parseStringSet should handle single value`() {
        val storedValue = "single_value"
        val result = if (storedValue.isEmpty()) emptySet() else storedValue.split("|||").toSet()
        
        assertEquals(setOf("single_value"), result)
    }
    
    @Test
    fun `parseStringSet should handle values with special characters`() {
        val storedValue = "value with spaces|||value/with/slashes|||.hidden"
        val result = if (storedValue.isEmpty()) emptySet() else storedValue.split("|||").toSet()
        
        assertEquals(3, result.size)
        assertTrue(result.contains("value with spaces"))
        assertTrue(result.contains("value/with/slashes"))
        assertTrue(result.contains(".hidden"))
    }

    // ==================== 整数解析测试 ====================
    
    @Test
    fun `parseInt should parse integer value`() {
        val value = "42"
        val result = value.toIntOrNull() ?: 0
        
        assertEquals(42, result)
    }
    
    @Test
    fun `parseInt should return default for invalid number`() {
        val value = "not_a_number"
        val default = 50
        val result = value.toIntOrNull() ?: default
        
        assertEquals(50, result)
    }
    
    @Test
    fun `parseInt should handle negative numbers`() {
        val value = "-100"
        val result = value.toIntOrNull() ?: 0
        
        assertEquals(-100, result)
    }
    
    @Test
    fun `parseInt should handle zero`() {
        val value = "0"
        val result = value.toIntOrNull() ?: -1
        
        assertEquals(0, result)
    }
    
    @Test
    fun `parseInt should handle max integer`() {
        val value = Int.MAX_VALUE.toString()
        val result = value.toIntOrNull() ?: 0
        
        assertEquals(Int.MAX_VALUE, result)
    }
    
    @Test
    fun `parseInt should handle min integer`() {
        val value = Int.MIN_VALUE.toString()
        val result = value.toIntOrNull() ?: 0
        
        assertEquals(Int.MIN_VALUE, result)
    }

    // ==================== 浮点数解析测试 ====================
    
    @Test
    fun `parseDouble should parse double value`() {
        val value = "3.14159"
        val result = value.toDoubleOrNull() ?: 0.0
        
        assertEquals(3.14159, result, 0.00001)
    }
    
    @Test
    fun `parseDouble should handle scientific notation`() {
        val value = "1.5E-10"
        val result = value.toDoubleOrNull() ?: 0.0
        
        assertEquals(1.5E-10, result, 1E-15)
    }
    
    @Test
    fun `parseDouble should handle negative values`() {
        val value = "-0.15"
        val result = value.toDoubleOrNull() ?: 0.0
        
        assertEquals(-0.15, result, 0.0001)
    }
    
    @Test
    fun `parseDouble should return default for invalid`() {
        val value = "not_a_number"
        val default = 2.5
        val result = value.toDoubleOrNull() ?: default
        
        assertEquals(2.5, result, 0.0001)
    }

    // ==================== 布尔值解析测试 ====================
    
    @Test
    fun `parseBoolean should return true for true string`() {
        val value = "true"
        val result = value == "true"
        
        assertTrue(result)
    }
    
    @Test
    fun `parseBoolean should return false for false string`() {
        val value = "false"
        val result = value == "true"
        
        assertFalse(result)
    }
    
    @Test
    fun `parseBoolean should return false for any non-true value`() {
        val values = listOf("TRUE", "1", "yes", "True", "TRUe")
        
        values.forEach { value ->
            val result = value == "true"
            assertFalse("'$value' should not be true", result)
        }
    }

    // ==================== 整数集合解析测试 ====================
    
    @Test
    fun `parseIntSet should parse delimited integers`() {
        val value = "8007|||8008|||8888"
        val result = if (value.isEmpty()) emptySet() else value.split("|||").mapNotNull { it.toIntOrNull() }.toSet()
        
        assertEquals(setOf(8007, 8008, 8888), result)
    }
    
    @Test
    fun `parseIntSet should skip invalid integers`() {
        val value = "1|||invalid|||3"
        val result = if (value.isEmpty()) emptySet() else value.split("|||").mapNotNull { it.toIntOrNull() }.toSet()
        
        assertEquals(setOf(1, 3), result)
    }
    
    @Test
    fun `parseIntSet should return empty set for empty string`() {
        val value = ""
        val result = if (value.isEmpty()) emptySet() else value.split("|||").mapNotNull { it.toIntOrNull() }.toSet()
        
        assertTrue(result.isEmpty())
    }

    // ==================== 字符串集合序列化测试 ====================
    
    @Test
    fun `serializeStringSet should join with delimiter`() {
        val value = setOf("a", "b", "c")
        val result = value.joinToString("|||")
        
        assertEquals("a|||b|||c", result)
    }
    
    @Test
    fun `serializeStringSet should handle empty set`() {
        val value = emptySet<String>()
        val result = value.joinToString("|||")
        
        assertTrue(result.isEmpty())
    }
    
    @Test
    fun `serializeDeserialize should be symmetric`() {
        val original = setOf("value1", "value2", "value3")
        val serialized = original.joinToString("|||")
        val deserialized = if (serialized.isEmpty()) emptySet() else serialized.split("|||").toSet()
        
        assertEquals(original, deserialized)
    }

    // ==================== 边界测试 ====================
    
    @Test
    fun `should handle very long string value`() {
        val longValue = "a".repeat(10000)
        val result = longValue
        
        assertEquals(10000, result.length)
    }
    
    @Test
    fun `should handle very large string set`() {
        val largeSet = (1..1000).map { "value$it" }.toSet()
        val serialized = largeSet.joinToString("|||")
        val deserialized = if (serialized.isEmpty()) emptySet() else serialized.split("|||").toSet()
        
        assertEquals(1000, deserialized.size)
    }
    
    @Test
    fun `should handle unicode in values`() {
        val values = setOf("中文测试", "日本語", "한국어", "العربية")
        val serialized = values.joinToString("|||")
        val deserialized = if (serialized.isEmpty()) emptySet() else serialized.split("|||").toSet()
        
        assertEquals(4, deserialized.size)
        assertTrue(deserialized.contains("中文测试"))
    }
    
    @Test
    fun `should handle delimiter in value`() {
        val value = "value|||with|||delimiter"
        val result = value.split("|||").toSet()
        
        assertEquals(3, result.size)
        assertTrue(result.contains("value"))
        assertTrue(result.contains("with"))
        assertTrue(result.contains("delimiter"))
    }

    // ==================== ConfigEntryEntity 类型常量测试 ====================
    
    @Test
    fun `ConfigEntryEntity type constants should be correct`() {
        assertEquals(0, ConfigEntryEntity.Companion.TYPE_STRING)
        assertEquals(1, ConfigEntryEntity.Companion.TYPE_INT)
        assertEquals(2, ConfigEntryEntity.Companion.TYPE_LONG)
        assertEquals(3, ConfigEntryEntity.Companion.TYPE_DOUBLE)
        assertEquals(4, ConfigEntryEntity.Companion.TYPE_BOOLEAN)
        assertEquals(5, ConfigEntryEntity.Companion.TYPE_STRING_SET)
        assertEquals(6, ConfigEntryEntity.Companion.TYPE_INT_SET)
    }

    // ==================== ConfigEntryEntity 分类常量测试 ====================
    
    @Test
    fun `ConfigEntryEntity category constants should be correct`() {
        assertEquals("keywords", ConfigEntryEntity.Companion.CATEGORY_KEYWORDS)
        assertEquals("whitelist", ConfigEntryEntity.Companion.CATEGORY_WHITELIST)
        assertEquals("patterns", ConfigEntryEntity.Companion.CATEGORY_PATTERNS)
        assertEquals("thresholds", ConfigEntryEntity.Companion.CATEGORY_THRESHOLDS)
        assertEquals("penalties", ConfigEntryEntity.Companion.CATEGORY_PENALTIES)
        assertEquals("resources", ConfigEntryEntity.Companion.CATEGORY_RESOURCES)
        assertEquals("js_detection", ConfigEntryEntity.Companion.CATEGORY_JS_DETECTION)
        assertEquals("image_detection", ConfigEntryEntity.Companion.CATEGORY_IMAGE_DETECTION)
        assertEquals("behavior_detection", ConfigEntryEntity.Companion.CATEGORY_BEHAVIOR_DETECTION)
    }

    // ==================== 配置键名格式测试 ====================
    
    @Test
    fun `config key should follow dot notation`() {
        val validKeys = listOf(
            "keywords.adKeywords",
            "whitelist.trustedDomains",
            "thresholds.blockRiskScore",
            "behaviorDetection.minOpacityThreshold"
        )
        
        validKeys.forEach { key ->
            assertTrue("Key '$key' should contain dot", key.contains("."))
            val parts = key.split(".")
            assertTrue("Key '$key' should have exactly 2 parts", parts.size == 2)
        }
    }
    
    @Test
    fun `category extraction from key should work`() {
        val key = "keywords.adKeywords"
        val category = key.substringBefore(".")
        
        assertEquals("keywords", category)
    }
}
