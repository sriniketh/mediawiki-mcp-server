package com.sriniketh.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GetPageSectionsInput(
    @SerialName("page_title")
    val title: String
)

@Serializable
data class PageSections(
    val title: String,
    val sections: List<PageSection>
)

@Serializable
data class PageSection(
    /** Null when the section is not part of the page's own source, so it can't be fetched on its own. */
    val index: Int? = null,
    val number: String,
    val title: String,
    val level: Int
)

@Serializable
data class GetPageSectionsParsedResult(
    val parse: ParsedSections
)

@Serializable
data class ParsedSections(
    val title: String,
    val sections: List<ParsedSection>
)

@Serializable
data class ParsedSection(
    val index: String,
    val number: String,
    val line: String,
    val level: Int
)
