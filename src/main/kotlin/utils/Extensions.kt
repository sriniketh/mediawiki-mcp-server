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
