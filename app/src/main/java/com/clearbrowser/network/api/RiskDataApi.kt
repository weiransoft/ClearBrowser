package com.clearbrowser.network.api

import com.clearbrowser.network.dto.PhishTankResponse
import com.clearbrowser.network.dto.UrlHausResponse
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.Url

interface RiskDataApi {
    
    @GET
    suspend fun fetchRawData(@Url url: String): Response<ResponseBody>
    
    @GET("https://data.phishtank.com/data/online-valid.json")
    suspend fun getPhishTankData(): Response<List<PhishTankResponse>>
    
    @GET("https://urlhaus-api.abuse.ch/v1/urls/recent/")
    suspend fun getUrlHausRecent(): Response<UrlHausResponse>
    
    @GET("https://urlhaus-api.abuse.ch/v1/payloads/recent/")
    suspend fun getUrlHausPayloads(): Response<UrlHausResponse>
    
    companion object {
        val DEFAULT_SOURCES = listOf(
            DataSourceConfig(
                id = "stevenblack_hosts",
                name = "StevenBlack Hosts",
                url = "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts",
                type = DataSourceType.MALICIOUS_DOMAINS,
                description = "统一的恶意域名列表"
            ),
            DataSourceConfig(
                id = "phishing_database",
                name = "Phishing Database",
                url = "https://data.phishtank.com/data/online-valid.json",
                type = DataSourceType.PHISHING_URLS,
                description = "钓鱼网站数据库"
            ),
            DataSourceConfig(
                id = "urlhaus",
                name = "URLhaus",
                url = "https://urlhaus-api.abuse.ch/v1/urls/recent/",
                type = DataSourceType.MALWARE_URLS,
                description = "恶意URL数据库"
            ),
            DataSourceConfig(
                id = "easylist",
                name = "EasyList",
                url = "https://easylist-downloads.adblockplus.org/easylist.txt",
                type = DataSourceType.FILTER_RULES,
                description = "广告过滤规则"
            ),
            DataSourceConfig(
                id = "easyprivacy",
                name = "EasyPrivacy",
                url = "https://easylist-downloads.adblockplus.org/easyprivacy.txt",
                type = DataSourceType.TRACKING_DOMAINS,
                description = "隐私追踪器规则"
            ),
            DataSourceConfig(
                id = "adguard_tracking",
                name = "AdGuard Tracking",
                url = "https://filters.adtidy.org/extension/chromium/filters/3.txt",
                type = DataSourceType.TRACKING_DOMAINS,
                description = "AdGuard追踪防护规则"
            ),
            DataSourceConfig(
                id = "adguard_ads",
                name = "AdGuard Ads",
                url = "https://filters.adtidy.org/extension/chromium/filters/2.txt",
                type = DataSourceType.AD_DOMAINS,
                description = "AdGuard广告过滤规则"
            )
        )
    }
}

enum class DataSourceType {
    MALICIOUS_DOMAINS,
    PHISHING_URLS,
    MALWARE_URLS,
    TRACKING_DOMAINS,
    AD_DOMAINS,
    FILTER_RULES
}

data class DataSourceConfig(
    val id: String,
    val name: String,
    val url: String,
    val type: DataSourceType,
    val description: String,
    val updateIntervalHours: Int = 24
)
