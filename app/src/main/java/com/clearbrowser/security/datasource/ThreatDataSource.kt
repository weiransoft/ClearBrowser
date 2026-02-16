package com.clearbrowser.security.datasource

data class ThreatDataSource(
    val id: String,
    val name: String,
    val type: DataSourceType,
    val url: String,
    val format: DataFormat,
    val updateInterval: Long,
    val isEnabled: Boolean = true,
    val lastUpdate: Long = 0,
    val description: String? = null
) {
    enum class DataSourceType {
        PHISHING,
        MALWARE,
        FRAUD,
        TRACKER,
        AD,
        COMBINED
    }
    
    enum class DataFormat {
        JSON,
        CSV,
        TEXT,
        API
    }
}

object ThreatDataSources {
    
    val DEFAULT_SOURCES = listOf(
        ThreatDataSource(
            id = "phishtank",
            name = "PhishTank",
            type = ThreatDataSource.DataSourceType.PHISHING,
            url = "https://data.phishtank.com/data/online-valid.json",
            format = ThreatDataSource.DataFormat.JSON,
            updateInterval = 6 * 60 * 60 * 1000L,
            description = "Community-driven phishing URL database"
        ),
        ThreatDataSource(
            id = "urlhaus",
            name = "URLhaus",
            type = ThreatDataSource.DataSourceType.MALWARE,
            url = "https://urlhaus.abuse.ch/downloads/text/",
            format = ThreatDataSource.DataFormat.TEXT,
            updateInterval = 12 * 60 * 60 * 1000L,
            description = "Malware URL database by Abuse.ch"
        ),
        ThreatDataSource(
            id = "openphish",
            name = "OpenPhish",
            type = ThreatDataSource.DataSourceType.PHISHING,
            url = "https://openphish.com/feed.txt",
            format = ThreatDataSource.DataFormat.TEXT,
            updateInterval = 6 * 60 * 60 * 1000L,
            description = "Automated phishing detection feed"
        ),
        ThreatDataSource(
            id = "malwaredomainlist",
            name = "Malware Domain List",
            type = ThreatDataSource.DataSourceType.MALWARE,
            url = "https://www.malwaredomainlist.com/hostslist/hosts.txt",
            format = ThreatDataSource.DataFormat.TEXT,
            updateInterval = 24 * 60 * 60 * 1000L,
            description = "Malware domain blocklist"
        ),
        ThreatDataSource(
            id = "easylist_ads",
            name = "EasyList",
            type = ThreatDataSource.DataSourceType.AD,
            url = "https://easylist-downloads.adblockplus.org/easylist.txt",
            format = ThreatDataSource.DataFormat.TEXT,
            updateInterval = 24 * 60 * 60 * 1000L,
            description = "Ad blocking filter list"
        ),
        ThreatDataSource(
            id = "easyprivacy",
            name = "EasyPrivacy",
            type = ThreatDataSource.DataSourceType.TRACKER,
            url = "https://easylist-downloads.adblockplus.org/easyprivacy.txt",
            format = ThreatDataSource.DataFormat.TEXT,
            updateInterval = 24 * 60 * 60 * 1000L,
            description = "Tracker blocking filter list"
        ),
        ThreatDataSource(
            id = "antiadblockfilters",
            name = "Anti-Adblock Filter",
            type = ThreatDataSource.DataSourceType.AD,
            url = "https://easylist-downloads.adblockplus.org/antiadblockfilters.txt",
            format = ThreatDataSource.DataFormat.TEXT,
            updateInterval = 24 * 60 * 60 * 1000L,
            description = "Anti-adblock circumvention filters"
        ),
        ThreatDataSource(
            id = "cn_fraud_domains",
            name = "CN Fraud Domains",
            type = ThreatDataSource.DataSourceType.FRAUD,
            url = "https://raw.githubusercontent.com/privacy-protection-tools/anti-adblock-killer/master/anti-adblock-killer-filters.txt",
            format = ThreatDataSource.DataFormat.TEXT,
            updateInterval = 24 * 60 * 60 * 1000L,
            description = "Chinese fraud domain list"
        )
    )
    
    val GOOGLE_SAFE_BROWSING = ThreatDataSource(
        id = "google_safebrowsing",
        name = "Google Safe Browsing",
        type = ThreatDataSource.DataSourceType.COMBINED,
        url = "https://safebrowsing.googleapis.com/v4/threatMatches:find",
        format = ThreatDataSource.DataFormat.API,
        updateInterval = 0,
        description = "Google Safe Browsing API (real-time)"
    )
}
