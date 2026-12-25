package com.sriniketh.utils

import io.github.oshai.kotlinlogging.KotlinLogging
import org.jsoup.Jsoup

private val logger = KotlinLogging.logger {}

fun String.cleanHtmlContent(): String {
    if (this.isBlank()) {
        logger.warn { "Html content is empty" }
        return ""
    }

    val document = Jsoup.parse(this)
    // A section parsed on its own reports references defined in other sections as errors.
    document.select(".mw-ext-cite-error").remove()

    return document
        .select("body")
        .text()
        .replace("\\s+".toRegex(), " ")
        .trim()
}

private const val NOT_INTRODUCTION =
    "table, .infobox, .hatnote, .reference, .references, .mw-references-wrap, .noprint, .noexcerpt"

/** Cleans the HTML of a lead section, keeping only its prose and lists where it has any. */
fun String.cleanIntroduction(): String {
    val document = Jsoup.parse(this)
    document.select(NOT_INTRODUCTION).remove()
    return document.body().html().cleanHtmlContent().ifEmpty { cleanHtmlContent() }
}
