package com.sriniketh.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GetPageSummaryInput(
    @SerialName("page_title")
    val title: String
)

@Serializable
data class PageSummary(
    val title: String,
    val summary: String
)
