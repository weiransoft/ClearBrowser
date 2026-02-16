package com.clearbrowser.security.datasource

import android.content.Context
import com.clearbrowser.data.database.AppDatabase
import com.clearbrowser.data.database.entity.MaliciousDomainEntity
import com.clearbrowser.data.database.entity.MaliciousUrlEntity
import com.clearbrowser.util.DebugLog
import com.clearbrowser.util.LogTags
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest

class LocalRuleService(
    private val context: Context
) {
    
    private val database = AppDatabase.getInstance(context)
    
    data class LocalCheckResult(
        val url: String,
        val isSafe: Boolean,
        val riskLevel: Int,
        val threats: List<String>,
        val source: String
    )
    
    suspend fun checkUrl(url: String): LocalCheckResult {
        return withContext(Dispatchers.IO) {
            try {
                val urlHash = hashUrl(url)
                val domain = extractDomain(url)
                
                val urlThreat = database.maliciousUrlDao().getByHash(urlHash)
                if (urlThreat != null) {
                    return@withContext LocalCheckResult(
                        url = url,
                        isSafe = false,
                        riskLevel = urlThreat.riskScore,
                        threats = listOf(mapThreatType(urlThreat.threatType)),
                        source = "本地规则库"
                    )
                }
                
                if (domain != null) {
                    val domainThreat = database.maliciousDomainDao().getDomain(domain)
                    if (domainThreat != null) {
                        return@withContext LocalCheckResult(
                            url = url,
                            isSafe = false,
                            riskLevel = domainThreat.riskLevel,
                            threats = listOf(mapDomainThreatType(domainThreat.threatType)),
                            source = "本地规则库"
                        )
                    }
                }
                
                val heuristicResult = checkHeuristics(url)
                if (heuristicResult != null) {
                    return@withContext heuristicResult
                }
                
                LocalCheckResult(
                    url = url,
                    isSafe = true,
                    riskLevel = 0,
                    threats = emptyList(),
                    source = "本地规则库"
                )
            } catch (e: Exception) {
                DebugLog.e(LogTags.SECURITY, "Local rule check failed", e)
                LocalCheckResult(
                    url = url,
                    isSafe = true,
                    riskLevel = 0,
                    threats = emptyList(),
                    source = "本地规则库"
                )
            }
        }
    }
    
    private fun checkHeuristics(url: String): LocalCheckResult? {
        val risks = mutableListOf<String>()
        var riskScore = 0
        
        val suspiciousPorts = listOf(8007, 8008, 8080, 8888, 2087, 2082, 2083)
        for (port in suspiciousPorts) {
            if (url.contains(":$port")) {
                riskScore += 30
                risks.add("可疑端口:$port")
            }
        }
        
        val suspiciousTlds = listOf(".tk", ".ml", ".ga", ".cf", ".gq", ".xyz", ".top", ".wang")
        for (tld in suspiciousTlds) {
            if (url.contains(tld, ignoreCase = true)) {
                riskScore += 25
                risks.add("可疑顶级域名$tld")
            }
        }
        
        val suspiciousPatterns = listOf(
            Regex("""\d{1,2}[dD]\d+[a-f0-9]+""") to "日期模式URL",
            Regex("""[/\.]([a-f0-9]{10,})\.""") to "十六进制子域名",
            Regex("""(login|verify|account|secure|update)\.[^/]*\.(tk|ml|ga|cf|gq)""") to "钓鱼域名模式",
            Regex("""\.(php|asp|jsp)\?[^/]*(login|password|verify|account)""") to "可疑参数模式"
        )
        
        for ((pattern, desc) in suspiciousPatterns) {
            if (pattern.containsMatchIn(url)) {
                riskScore += 20
                risks.add(desc)
            }
        }
        
        val ipPattern = Regex("""https?://\d{1,3}\.\d{1,3}\.\d{1,3}\.\d{1,3}""")
        if (ipPattern.containsMatchIn(url)) {
            riskScore += 35
            risks.add("直接IP地址访问")
        }
        
        return if (riskScore > 0) {
            LocalCheckResult(
                url = url,
                isSafe = riskScore < 40,
                riskLevel = minOf(riskScore, 100),
                threats = risks,
                source = "启发式检测"
            )
        } else {
            null
        }
    }
    
    private fun hashUrl(url: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val digest = md.digest(url.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
    
    private fun extractDomain(url: String): String? {
        return try {
            val uri = java.net.URI(url)
            uri.host
        } catch (e: Exception) {
            val pattern = Regex("""^https?://([^/:]+)""")
            pattern.find(url)?.groupValues?.getOrNull(1)
        }
    }
    
    private fun mapThreatType(type: Int): String {
        return when (type) {
            MaliciousUrlEntity.THREAT_MALWARE -> "恶意软件"
            MaliciousUrlEntity.THREAT_PHISHING -> "钓鱼网站"
            MaliciousUrlEntity.THREAT_UNWANTED -> "潜在有害软件"
            MaliciousUrlEntity.THREAT_HARMFUL -> "有害内容"
            else -> "未知威胁"
        }
    }
    
    private fun mapDomainThreatType(type: Int): String {
        return when (type) {
            MaliciousDomainEntity.THREAT_MALWARE -> "恶意软件域名"
            MaliciousDomainEntity.THREAT_PHISHING -> "钓鱼域名"
            MaliciousDomainEntity.THREAT_SPAM -> "垃圾邮件域名"
            MaliciousDomainEntity.THREAT_SCAM -> "诈骗域名"
            else -> "可疑域名"
        }
    }
    
    companion object {
        @Volatile
        private var INSTANCE: LocalRuleService? = null
        
        fun getInstance(context: Context): LocalRuleService {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: LocalRuleService(context).also { INSTANCE = it }
            }
        }
    }
}
