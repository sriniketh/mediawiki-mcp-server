package com.sriniketh.model

import kotlinx.serialization.Serializable

@Serializable
data class FindPageTitlesInput(
    val query: String,
    val limit: Int = 10
)

@Serializable
data class FindPageTitlesOutput(
    val results: List<PageTitle>
)

@Serializable
data class PageTitle(
    val title: String,
    val url: String
)
