package com.sriniketh.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Input of both get_page_links and get_page_backlinks. */
@Serializable
data class PageLinksInput(
    @SerialName("page_title")
    val title: String,
    val limit: Int = 50,
    val cursor: String? = null
)

@Serializable
data class PageLinks(
    val title: String,
    val links: List<String>,
    @SerialName("next_cursor")
    val nextCursor: String? = null
)

@Serializable
data class PageBacklinks(
    val backlinks: List<String>,
    @SerialName("next_cursor")
    val nextCursor: String? = null
)

@Serializable
data class BacklinksResult(
    @SerialName("continue")
    val continuation: BacklinksContinuation? = null,
    val query: BacklinksQuery
)

@Serializable
data class BacklinksContinuation(
    val blcontinue: String
)

@Serializable
data class BacklinksQuery(
    val backlinks: List<TitleReference>
)
