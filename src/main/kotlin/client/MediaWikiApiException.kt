package com.sriniketh.client

/** An error reported by the MediaWiki API, which sends errors with an HTTP 200 status. */
class MediaWikiApiException(val code: String, info: String) : Exception(info)
