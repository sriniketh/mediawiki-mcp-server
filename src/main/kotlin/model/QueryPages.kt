package com.sriniketh.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Response to `action=query` for given titles, with `formatversion=2`. */
@Serializable
data class QueryPagesResult(
    @SerialName("continue")
    val continuation: QueryPagesContinuation? = null,
    val query: QueryPages = QueryPages()
)

@Serializable
data class QueryPagesContinuation(
    val plcontinue: String? = null,
    val lhcontinue: String? = null
)

@Serializable
data class QueryPages(
    val pages: List<QueryPage> = emptyList()
)

@Serializable
data class QueryPage(
    val title: String,
    val missing: Boolean = false,
    @SerialName("invalidreason")
    val invalidReason: String? = null,
    @SerialName("canonicalurl")
    val canonicalUrl: String? = null,
    val extract: String? = null,
    val categories: List<TitleReference> = emptyList(),
    val links: List<TitleReference> = emptyList(),
    @SerialName("linkshere")
    val linksHere: List<TitleReference> = emptyList()
)

@Serializable
data class TitleReference(
    val title: String
)
