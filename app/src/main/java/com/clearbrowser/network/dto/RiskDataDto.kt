package com.clearbrowser.network.dto

import com.google.gson.annotations.SerializedName

data class PhishTankResponse(
    @SerializedName("phish_id")
    val phishId: Long,
    @SerializedName("url")
    val url: String,
    @SerializedName("phish_detail_url")
    val phishDetailUrl: String,
    @SerializedName("submission_time")
    val submissionTime: String,
    @SerializedName("verified")
    val verified: String,
    @SerializedName("verification_time")
    val verificationTime: String?,
    @SerializedName("online")
    val online: String,
    @SerializedName("target")
    val target: String?
)

data class UrlHausResponse(
    @SerializedName("query_status")
    val queryStatus: String,
    @SerializedName("urls")
    val urls: List<UrlHausEntry>?
)

data class UrlHausEntry(
    @SerializedName("id")
    val id: String,
    @SerializedName("url")
    val url: String,
    @SerializedName("url_status")
    val urlStatus: String,
    @SerializedName("date_added")
    val dateAdded: String,
    @SerializedName("threat")
    val threat: String,
    @SerializedName("tags")
    val tags: List<String>?,
    @SerializedName("urlhaus_link")
    val urlhausLink: String
)

data class MalwareDomainResponse(
    val domain: String,
    val type: String?,
    val source: String?
)
