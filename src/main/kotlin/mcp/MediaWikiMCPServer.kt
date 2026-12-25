package com.sriniketh.mcp

import com.sriniketh.utils.cleanHtmlContent
import com.sriniketh.client.MediaWikiClient
import com.sriniketh.client.MediaWikiClientImpl
import com.sriniketh.model.FindPageTitlesInput
import com.sriniketh.model.FindPageTitlesOutput
import com.sriniketh.model.GetCategoryMembersInput
import com.sriniketh.model.GetPageCategoriesInput
import com.sriniketh.model.GetPageContentInput
import com.sriniketh.model.GetPageContentOutput
import com.sriniketh.model.GetPageSectionsInput
import com.sriniketh.model.GetPageSummaryInput
import com.sriniketh.model.PageLinksInput
import com.sriniketh.model.SearchWikiInput
import com.sriniketh.model.SearchWikiOutput
import com.sriniketh.mcp.tools.FindPageTitlesTool
import com.sriniketh.mcp.tools.GetCategoryMembersTool
import com.sriniketh.mcp.tools.GetPageCategoriesTool
import com.sriniketh.mcp.tools.GetPageContentTool
import com.sriniketh.mcp.tools.GetPageLinksTool
import com.sriniketh.mcp.tools.GetPageBacklinksTool
import com.sriniketh.mcp.tools.GetPageSectionsTool
import com.sriniketh.mcp.tools.GetPageSummaryTool
import com.sriniketh.mcp.tools.MediaWikiTool
import com.sriniketh.mcp.tools.SearchTool
import com.sriniketh.utils.BuildConfigProvider
import com.sriniketh.utils.BuildConfigProviderImpl
import com.sriniketh.utils.EnvConfigProvider
import com.sriniketh.utils.EnvConfigProviderImpl
import io.github.oshai.kotlinlogging.KotlinLogging
import io.ktor.http.Url
import io.modelcontextprotocol.kotlin.sdk.server.Server
import io.modelcontextprotocol.kotlin.sdk.types.CallToolResult
import io.modelcontextprotocol.kotlin.sdk.types.Implementation
import io.modelcontextprotocol.kotlin.sdk.types.ServerCapabilities
import io.modelcontextprotocol.kotlin.sdk.types.TextContent
import io.modelcontextprotocol.kotlin.sdk.server.ServerOptions
import io.modelcontextprotocol.kotlin.sdk.server.ServerSession
import io.modelcontextprotocol.kotlin.sdk.server.StdioServerTransport
import io.modelcontextprotocol.kotlin.sdk.shared.Transport
import kotlinx.coroutines.CompletableDeferred
import kotlinx.io.asSink
import kotlinx.io.asSource
import kotlinx.io.buffered
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

class MediaWikiMCPServer(
    private val wikiClient: MediaWikiClient = MediaWikiClientImpl(),
    private val transport: Transport = stdioServerTransport(),
    private val searchTool: MediaWikiTool = SearchTool(),
    private val getPageContentTool: MediaWikiTool = GetPageContentTool(),
    private val getPageSectionsTool: MediaWikiTool = GetPageSectionsTool(),
    private val getPageSummaryTool: MediaWikiTool = GetPageSummaryTool(),
    private val findPageTitlesTool: MediaWikiTool = FindPageTitlesTool(),
    private val getCategoryMembersTool: MediaWikiTool = GetCategoryMembersTool(),
    private val getPageCategoriesTool: MediaWikiTool = GetPageCategoriesTool(),
    private val getPageLinksTool: MediaWikiTool = GetPageLinksTool(),
    private val getPageBacklinksTool: MediaWikiTool = GetPageBacklinksTool(),
    private val envConfigProvider: EnvConfigProvider = EnvConfigProviderImpl(),
    buildConfigProvider: BuildConfigProvider = BuildConfigProviderImpl()
) {

    companion object {
        private val logger = KotlinLogging.logger {}
    }

    private val sessionClosed = CompletableDeferred<Unit>()

    private val server = Server(
        Implementation(
            name = "mediawiki-mcp-server",
            title = "${envConfigProvider.wikiName()} MCP Server",
            version = buildConfigProvider.appVersion()
        ),
        ServerOptions(
            capabilities = ServerCapabilities(
                tools = ServerCapabilities.Tools()
            )
        )
    )

    suspend fun start(): ServerSession {
        logger.info { "Starting MediaWiki MCP Server..." }

        server.addTool(searchTool.createTool()) { request ->
            val input = Json.decodeFromJsonElement<SearchWikiInput>(request.arguments ?: buildJsonObject {})
            logger.info { "Received search tool request for query: '${input.query}' with limit: ${input.limit}" }

            wikiClient.handleSearch(input.query, input.limit).fold(
                onSuccess = { results ->
                    logger.info { "Successfully processed search request, returning ${results.size} results" }
                    val result = SearchWikiOutput(
                        results = results,
                        totalResults = results.size,
                        query = input.query
                    )
                    val response = Json.encodeToJsonElement(result).jsonObject
                    CallToolResult(
                        content = listOf(TextContent(Json.encodeToString(response))),
                        structuredContent = response
                    )
                },
                onFailure = { error ->
                    logger.error(error) { "Failed to process search request for query '${input.query}': ${error.message}" }
                    val response = buildJsonObject {
                        put("error", "Error occurred while searching the wiki: ${error.message}")
                    }
                    CallToolResult(content = listOf(TextContent(Json.encodeToString(response))), isError = true)
                }
            )
        }

        server.addTool(getPageContentTool.createTool()) { request ->
            val input = Json.decodeFromJsonElement<GetPageContentInput>(request.arguments ?: buildJsonObject {})
            logger.info { "Received get_page_content tool request for page title: '${input.title}', section: ${input.section}" }

            wikiClient.handleGetPageContent(input.title, input.section).fold(
                onSuccess = { pageContent ->
                    logger.info { "Successfully fetched content for page title: '${input.title}'" }
                    val htmlContent = pageContent.text["*"].orEmpty()
                    val cleanContent = htmlContent.cleanHtmlContent()
                    val apiUrl = Url(envConfigProvider.apiUrl())
                    val result = GetPageContentOutput(
                        title = pageContent.title,
                        content = cleanContent,
                        url = "${apiUrl.protocol}://${apiUrl.host}/${pageContent.title.replace(" ", "_")}",
                        wordCount = cleanContent.split("\\s+".toRegex()).count { it.isNotEmpty() }
                    )
                    val response = Json.encodeToJsonElement(result).jsonObject
                    CallToolResult(
                        content = listOf(TextContent(Json.encodeToString(response))),
                        structuredContent = response
                    )
                },
                onFailure = { error ->
                    logger.error(error) { "Failed to fetch content for page title '${input.title}': ${error.message}" }
                    val response = buildJsonObject {
                        put("error", "Error occurred while fetching page content: ${error.message}")
                    }
                    CallToolResult(content = listOf(TextContent(Json.encodeToString(response))), isError = true)
                }
            )
        }

        server.addTool(getPageSectionsTool.createTool()) { request ->
            val input = Json.decodeFromJsonElement<GetPageSectionsInput>(request.arguments ?: buildJsonObject {})
            logger.info { "Received get_page_sections tool request for page title: '${input.title}'" }
            wikiClient.handleGetPageSections(input.title).toCallToolResult("Error occurred while fetching page sections")
        }

        server.addTool(getPageSummaryTool.createTool()) { request ->
            val input = Json.decodeFromJsonElement<GetPageSummaryInput>(request.arguments ?: buildJsonObject {})
            logger.info { "Received get_page_summary tool request for page title: '${input.title}'" }
            wikiClient.handleGetPageSummary(input.title).toCallToolResult("Error occurred while fetching page summary")
        }

        server.addTool(findPageTitlesTool.createTool()) { request ->
            val input = Json.decodeFromJsonElement<FindPageTitlesInput>(request.arguments ?: buildJsonObject {})
            logger.info { "Received find_page_titles tool request for query: '${input.query}' with limit: ${input.limit}" }
            wikiClient.handleFindPageTitles(input.query, input.limit)
                .map { titles -> FindPageTitlesOutput(titles) }
                .toCallToolResult("Error occurred while finding page titles")
        }

        server.addTool(getCategoryMembersTool.createTool()) { request ->
            val input = Json.decodeFromJsonElement<GetCategoryMembersInput>(request.arguments ?: buildJsonObject {})
            logger.info { "Received get_category_members tool request for category: '${input.category}' with limit: ${input.limit}" }
            wikiClient.handleGetCategoryMembers(input.category, input.limit, input.cursor)
                .toCallToolResult("Error occurred while fetching category members")
        }

        server.addTool(getPageCategoriesTool.createTool()) { request ->
            val input = Json.decodeFromJsonElement<GetPageCategoriesInput>(request.arguments ?: buildJsonObject {})
            logger.info { "Received get_page_categories tool request for page title: '${input.title}'" }
            wikiClient.handleGetPageCategories(input.title)
                .toCallToolResult("Error occurred while fetching page categories")
        }

        server.addTool(getPageLinksTool.createTool()) { request ->
            val input = Json.decodeFromJsonElement<PageLinksInput>(request.arguments ?: buildJsonObject {})
            logger.info { "Received get_page_links tool request for page title: '${input.title}' with limit: ${input.limit}" }
            wikiClient.handleGetPageLinks(input.title, input.limit, input.cursor)
                .toCallToolResult("Error occurred while fetching page links")
        }

        server.addTool(getPageBacklinksTool.createTool()) { request ->
            val input = Json.decodeFromJsonElement<PageLinksInput>(request.arguments ?: buildJsonObject {})
            logger.info { "Received get_page_backlinks tool request for page title: '${input.title}' with limit: ${input.limit}" }
            wikiClient.handleGetPageBacklinks(input.title, input.limit, input.cursor)
                .toCallToolResult("Error occurred while fetching page backlinks")
        }

        logger.info { "Setting up transport and connecting server..." }
        val session = server.createSession(transport)
        session.onClose {
            logger.info { "Transport closed, session shutting down" }
            sessionClosed.complete(Unit)
        }
        logger.info { "MediaWiki MCP Server connected and ready to handle requests" }
        return session
    }

    suspend fun awaitShutdown() {
        sessionClosed.await()
    }

    private inline fun <reified T> Result<T>.toCallToolResult(errorMessage: String): CallToolResult = fold(
        onSuccess = { output ->
            val response = Json.encodeToJsonElement(output).jsonObject
            CallToolResult(
                content = listOf(TextContent(Json.encodeToString(response))),
                structuredContent = response
            )
        },
        onFailure = { error ->
            logger.error(error) { "$errorMessage: ${error.message}" }
            val response = buildJsonObject {
                put("error", "$errorMessage: ${error.message}")
            }
            CallToolResult(content = listOf(TextContent(Json.encodeToString(response))), isError = true)
        }
    )
}

private fun stdioServerTransport(): StdioServerTransport = StdioServerTransport(
    System.`in`.asSource().buffered(),
    System.out.asSink().buffered()
) {}
