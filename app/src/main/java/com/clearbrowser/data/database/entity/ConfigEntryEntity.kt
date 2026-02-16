package com.clearbrowser.data.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "config_entries",
    indices = [Index(value = ["configKey"], unique = true)]
)
data class ConfigEntryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val configKey: String,
    val configValue: String,
    val configType: Int,
    val category: String,
    val description: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val TYPE_STRING = 0
        const val TYPE_INT = 1
        const val TYPE_LONG = 2
        const val TYPE_DOUBLE = 3
        const val TYPE_BOOLEAN = 4
        const val TYPE_STRING_SET = 5
        const val TYPE_INT_SET = 6
        
        const val CATEGORY_KEYWORDS = "keywords"
        const val CATEGORY_WHITELIST = "whitelist"
        const val CATEGORY_PATTERNS = "patterns"
        const val CATEGORY_THRESHOLDS = "thresholds"
        const val CATEGORY_PENALTIES = "penalties"
        const val CATEGORY_RESOURCES = "resources"
        const val CATEGORY_JS_DETECTION = "js_detection"
        const val CATEGORY_IMAGE_DETECTION = "image_detection"
        const val CATEGORY_BEHAVIOR_DETECTION = "behavior_detection"
    }
}
