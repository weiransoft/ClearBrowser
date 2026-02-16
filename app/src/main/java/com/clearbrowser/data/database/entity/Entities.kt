package com.clearbrowser.data.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "filter_rules",
    indices = [Index(value = ["ruleText"], unique = true)]
)
data class FilterRuleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val ruleText: String,
    val ruleType: Int,
    val listName: String?,
    val isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val TYPE_URL = 0
        const val TYPE_CSS = 1
        const val TYPE_SCRIPT = 2
    }
}

@Entity(
    tableName = "user_rules",
    indices = [Index(value = ["ruleText"], unique = true)]
)
data class UserRuleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val ruleText: String,
    val ruleType: Int,
    val category: Int,
    val domain: String?,
    val isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long? = null,
    val hitCount: Int = 0,
    val lastHitAt: Long? = null
) {
    companion object {
        const val TYPE_URL = 0
        const val TYPE_CSS = 1
        const val TYPE_SCRIPT = 2
        
        const val CATEGORY_AD = 0
        const val CATEGORY_POPUP = 1
        const val CATEGORY_REDIRECT = 2
        const val CATEGORY_TRACKER = 3
    }
}

@Entity(
    tableName = "malicious_url_cache",
    indices = [Index(value = ["urlHash"], unique = true)]
)
data class MaliciousUrlEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val urlHash: String,
    val url: String,
    val threatType: Int,
    val riskScore: Int,
    val lastChecked: Long = System.currentTimeMillis()
) {
    companion object {
        const val THREAT_MALWARE = 0
        const val THREAT_PHISHING = 1
        const val THREAT_UNWANTED = 2
        const val THREAT_HARMFUL = 3
    }
}

@Entity(
    tableName = "block_statistics",
    indices = [Index(value = ["date"], unique = true)]
)
data class BlockStatisticsEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val date: String,
    val adsBlocked: Int = 0,
    val trackersBlocked: Int = 0,
    val threatsBlocked: Int = 0,
    val popupsBlocked: Int = 0
)

@Entity(
    tableName = "whitelist",
    indices = [Index(value = ["domain"], unique = true)]
)
data class WhitelistEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val domain: String,
    val whitelistType: Int,
    val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val TYPE_AD = 0
        const val TYPE_TRACKER = 1
        const val TYPE_ALL = 2
    }
}

@Entity(
    tableName = "bookmarks",
    indices = [Index(value = ["url"], unique = true)]
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val url: String,
    val title: String?,
    val favicon: ByteArray?,
    val createdAt: Long = System.currentTimeMillis(),
    val folder: String? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as BookmarkEntity
        return id == other.id
    }

    override fun hashCode(): Int = id.hashCode()
}

@Entity(
    tableName = "history",
    indices = [Index(value = ["url"])]
)
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val url: String,
    val title: String?,
    val visitedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "risk_data_sources",
    indices = [Index(value = ["sourceId"], unique = true)]
)
data class RiskDataSourceEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val sourceId: String,
    val name: String,
    val url: String,
    val type: Int,
    val isEnabled: Boolean = true,
    val autoUpdate: Boolean = true,
    val updateIntervalHours: Int = 24,
    val lastSyncAt: Long? = null,
    val lastSyncSuccess: Boolean = false,
    val lastSyncCount: Int = 0,
    val checksum: String? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val TYPE_MALICIOUS_DOMAINS = 0
        const val TYPE_PHISHING_URLS = 1
        const val TYPE_MALWARE_URLS = 2
        const val TYPE_TRACKING_DOMAINS = 3
        const val TYPE_AD_DOMAINS = 4
        const val TYPE_FILTER_RULES = 5
    }
}

@Entity(
    tableName = "malicious_domains",
    indices = [Index(value = ["domain"], unique = true)]
)
data class MaliciousDomainEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val domain: String,
    val threatType: Int,
    val sourceId: String,
    val riskLevel: Int = 50,
    val firstSeen: Long = System.currentTimeMillis(),
    val lastUpdated: Long = System.currentTimeMillis()
) {
    companion object {
        const val THREAT_MALWARE = 0
        const val THREAT_PHISHING = 1
        const val THREAT_SPAM = 2
        const val THREAT_SCAM = 3
        const val THREAT_RISK_LEVEL_LOW = 30
        const val THREAT_RISK_LEVEL_MEDIUM = 50
        const val THREAT_RISK_LEVEL_HIGH = 80
    }
}

@Entity(
    tableName = "behavior_rules",
    indices = [Index(value = ["ruleKey"], unique = true)]
)
data class BehaviorRuleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val ruleKey: String,
    val ruleType: String,
    val pattern: String,
    val riskScore: Int,
    val description: String?,
    val isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val TYPE_URL_PATTERN = "url_pattern"
        const val TYPE_PORT = "port"
        const val TYPE_TLD = "tld"
        const val TYPE_TAG = "tag"
        const val TYPE_CLASS_PATTERN = "class_pattern"
        const val TYPE_SCRIPT_PATTERN = "script_pattern"
        const val TYPE_SEMANTIC_WORD = "semantic_word"
    }
}

@Entity(
    tableName = "script_rules",
    indices = [Index(value = ["ruleName"], unique = true)]
)
data class ScriptRuleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val ruleName: String,
    val scriptType: String,
    val scriptContent: String,
    val priority: Int = 0,
    val isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val TYPE_PROTECTION = "protection"
        const val TYPE_DETECTION = "detection"
        const val TYPE_REMOVAL = "removal"
        const val TYPE_MONITOR = "monitor"
    }
}
