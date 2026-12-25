package com.sriniketh

import com.sriniketh.mcp.MediaWikiMCPServer
import io.github.oshai.kotlinlogging.KotlinLoggingConfiguration

suspend fun main() {
    // kotlin-logging prints its startup message to stdout, which must carry only MCP messages.
    KotlinLoggingConfiguration.logStartupMessage = false
    try {
        val server = MediaWikiMCPServer()
        server.start()
        server.awaitShutdown()
    } catch (exception: Exception) {
        exception.printStackTrace(System.err)
        throw exception
    }
}
