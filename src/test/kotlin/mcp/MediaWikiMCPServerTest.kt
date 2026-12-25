package mcp

import com.sriniketh.mcp.MediaWikiMCPServer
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
import com.sriniketh.model.PageContent
import com.sriniketh.model.WikiPage
import fakes.FakeBuildConfigProvider
import fakes.FakeEnvConfigProvider
import fakes.FakeMediaWikiClient
import fakes.FakeMediaWikiTool
import fakes.FakeTransport
import io.modelcontextprotocol.kotlin.sdk.client.Client
import io.modelcontextprotocol.kotlin.sdk.types.ClientCapabilities
import io.modelcontextprotocol.kotlin.sdk.types.Implementation
import io.modelcontextprotocol.kotlin.sdk.types.ListToolsRequest
import io.modelcontextprotocol.kotlin.sdk.types.TextContent
import io.modelcontextprotocol.kotlin.sdk.client.ClientOptions
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class MediaWikiMCPServerTest {

    @Test
    fun `server is created with correct tools`() = runTest {
        val (server, client, clientTransport) = createClientServerWithLinkedTransport(
            fakeSearchTool = FakeMediaWikiTool("search_wiki"),
            fakeGetPageContentTool = FakeMediaWikiTool("get_page_content")
        )
        server.start()
        client.connect(clientTransport)
        val tools = client.listTools(
            request = ListToolsRequest()
        )
        assertEquals(
            setOf(
                "search_wiki",
                "get_page_content",
                "get_page_sections",
                "get_page_summary",
                "find_page_titles",
                "get_category_members",
                "get_page_categories",
                "get_page_links",
                "get_page_backlinks"
            ),
            tools.tools.map { it.name }.toSet()
        )
    }

    @Test
    fun `tools list round trip returns flat, non-nested input schemas for the real tools`() = runTest {
        val (server, client, clientTransport) = createClientServerWithLinkedTransport(
            fakeSearchTool = SearchTool(FakeEnvConfigProvider()),
            fakeGetPageContentTool = GetPageContentTool(FakeEnvConfigProvider())
        )
        server.start()
        client.connect(clientTransport)
        val tools = client.listTools(request = ListToolsRequest())

        val searchInputSchema = tools.tools.first { it.name == "search_wiki" }.inputSchema
        val searchProperties = searchInputSchema.properties!!
        assertEquals(setOf("query", "limit"), searchProperties.keys)
        assertEquals(listOf("query"), searchInputSchema.required)

        val getPageContentInputSchema = tools.tools.first { it.name == "get_page_content" }.inputSchema
        val getPageContentProperties = getPageContentInputSchema.properties!!
        assertEquals(setOf("page_title", "section"), getPageContentProperties.keys)
        assertEquals(listOf("page_title"), getPageContentInputSchema.required)
    }

    @Test
    fun `server responds with successful tool result when client triggers search query and wikiclient returns successful response`() =
        runTest {
            val fakeResponse = listOf(
                WikiPage(
                    title = "Test Page",
                    snippet = "Test snippet about the query"
                ),
                WikiPage(
                    title = "Another Page",
                    snippet = "Another snippet"
                )
            )
            val fakeMediaWikiClient = FakeMediaWikiClient()
            fakeMediaWikiClient.setSearchResults(Result.success(fakeResponse))
            val (server, client, clientTransport) = createClientServerWithLinkedTransport(fakeMediaWikiClient)

            server.start()
            client.connect(clientTransport)
            val result = client.callTool(
                "search_wiki",
                buildJsonObject {
                    put("query", "test query")
                    put("limit", 10)
                }
            )

            assertEquals(1, result.content.size)
            val content = result.content[0] as TextContent
            val responseJson = Json.parseToJsonElement(content.text).jsonObject
            assertTrue(responseJson.containsKey("results"))

            assertNotNull(result.structuredContent)
            assertEquals(responseJson, result.structuredContent)

            val resultsArray = responseJson["results"]!!.jsonArray
            assertEquals(2, resultsArray.size)
            val firstResult = resultsArray[0].jsonObject
            assertEquals("Test Page", firstResult["title"]!!.jsonPrimitive.content)
            assertEquals("Test snippet about the query", firstResult["snippet"]!!.jsonPrimitive.content)
            val secondResult = resultsArray[1].jsonObject
            assertEquals("Another Page", secondResult["title"]!!.jsonPrimitive.content)
            assertEquals("Another snippet", secondResult["snippet"]!!.jsonPrimitive.content)
            assertEquals("test query", responseJson["query"]!!.jsonPrimitive.content)
            assertEquals(2, responseJson["totalResults"]!!.jsonPrimitive.int)
            assertTrue(result.isError != true)
        }

    @Test
    fun `server responds with structuredContent satisfying declared outputSchema when search result only has title set`() =
        runTest {
            val fakeMediaWikiClient = FakeMediaWikiClient()
            fakeMediaWikiClient.setSearchResults(Result.success(listOf(WikiPage(title = "Minimal Page"))))
            val (server, client, clientTransport) = createClientServerWithLinkedTransport(
                fakeMediaWikiClient = fakeMediaWikiClient,
                fakeSearchTool = SearchTool(FakeEnvConfigProvider())
            )

            server.start()
            client.connect(clientTransport)
            val tools = client.listTools(request = ListToolsRequest())
            val outputSchema = tools.tools.first { it.name == "search_wiki" }.outputSchema!!
            val itemRequired = outputSchema.properties!!["results"]!!
                .jsonObject["items"]!!.jsonObject["required"]!!.jsonArray.map { it.jsonPrimitive.content }
            val topLevelRequired = outputSchema.required!!

            val result = client.callTool(
                "search_wiki",
                buildJsonObject {
                    put("query", "minimal query")
                    put("limit", 10)
                }
            )

            assertNotNull(result.structuredContent)
            for (key in topLevelRequired) {
                assertTrue(result.structuredContent!!.containsKey(key))
            }
            val firstResult = result.structuredContent!!["results"]!!.jsonArray[0].jsonObject
            for (key in itemRequired) {
                assertTrue(firstResult.containsKey(key))
            }
            assertEquals(setOf("title"), firstResult.keys)
        }

    @Test
    fun `server responds with structuredContent containing empty results when search returns no matches`() =
        runTest {
            val fakeMediaWikiClient = FakeMediaWikiClient()
            fakeMediaWikiClient.setSearchResults(Result.success(emptyList()))
            val (server, client, clientTransport) = createClientServerWithLinkedTransport(fakeMediaWikiClient)

            server.start()
            client.connect(clientTransport)
            val result = client.callTool(
                "search_wiki",
                buildJsonObject {
                    put("query", "no matches query")
                    put("limit", 10)
                }
            )

            assertNotNull(result.structuredContent)
            val resultsArray = result.structuredContent!!["results"]!!.jsonArray
            assertEquals(0, resultsArray.size)

            val content = result.content[0] as TextContent
            val responseJson = Json.parseToJsonElement(content.text).jsonObject
            assertEquals(result.structuredContent, responseJson)
            assertTrue(result.isError != true)
        }

    @Test
    fun `server responds with failure tool result when client triggers search query but wikiclient returns failure`() =
        runTest {
            val fakeMediaWikiClient = FakeMediaWikiClient()
            fakeMediaWikiClient.setSearchResults(Result.failure(Exception("Search failed")))
            val (server, client, clientTransport) = createClientServerWithLinkedTransport(fakeMediaWikiClient)

            server.start()
            client.connect(clientTransport)
            val result = client.callTool(
                "search_wiki",
                buildJsonObject {
                    put("query", "failing query")
                    put("limit", 10)
                }
            )

            assertEquals(true, result.isError)
            assertEquals(null, result.structuredContent)
            assertEquals(1, result.content.size)
            val content = result.content[0] as TextContent
            assertTrue(content.text.isNotEmpty())
            val responseJson = Json.parseToJsonElement(content.text).jsonObject
            assertTrue(responseJson.containsKey("error"))

            val errorMessage = responseJson["error"]!!.jsonPrimitive.content
            assertTrue(errorMessage.contains("Error occurred while searching the wiki"))
            assertTrue(errorMessage.contains("Search failed"))
        }

    @Test
    fun `server responds with successful tool result when client triggers get page content query and wikiclient returns successful response`() =
        runTest {
            val testPageContent = PageContent(
                title = "Test Page",
                text = mapOf("*" to "<p>This is the content of the test page</p>")
            )
            val fakeMediaWikiClient = FakeMediaWikiClient()
            fakeMediaWikiClient.setPageContentResult(Result.success(testPageContent))
            val (server, client, clientTransport) = createClientServerWithLinkedTransport(fakeMediaWikiClient)

            server.start()
            client.connect(clientTransport)
            val result = client.callTool(
                "get_page_content",
                buildJsonObject {
                    put("page_title", "Test Page")
                }
            )

            assertEquals(1, result.content.size)
            val content = result.content[0] as TextContent
            val responseJson = Json.parseToJsonElement(content.text).jsonObject
            assertTrue(responseJson.containsKey("title"))

            assertNotNull(result.structuredContent)
            assertEquals(responseJson, result.structuredContent)

            assertEquals("Test Page", responseJson["title"]!!.jsonPrimitive.content)
            assertEquals("This is the content of the test page", responseJson["content"]!!.jsonPrimitive.content)
            assertNotNull(responseJson["url"]!!.jsonPrimitive.content)
            assertEquals(8, responseJson["word_count"]!!.jsonPrimitive.int)
            assertTrue(result.isError != true)
        }

    @Test
    fun `server responds with failure tool result when client triggers get page content query but wikiclient returns failure`() =
        runTest {
            val fakeMediaWikiClient = FakeMediaWikiClient()
            fakeMediaWikiClient.setPageContentResult(Result.failure(Exception("Page not found")))
            val (server, client, clientTransport) = createClientServerWithLinkedTransport(fakeMediaWikiClient)

            server.start()
            client.connect(clientTransport)
            val result = client.callTool(
                "get_page_content",
                buildJsonObject {
                    put("page_title", "Nonexistent Page")
                }
            )

            assertEquals(true, result.isError)
            assertEquals(null, result.structuredContent)
            assertEquals(1, result.content.size)
            val content = result.content[0] as TextContent
            assertTrue(content.text.isNotEmpty())
            val responseJson = Json.parseToJsonElement(content.text).jsonObject
            assertTrue(responseJson.containsKey("error"))

            val errorMessage = responseJson["error"]!!.jsonPrimitive.content
            assertTrue(errorMessage.contains("Error occurred while fetching page content"))
            assertTrue(errorMessage.contains("Page not found"))
        }

    @Test
    fun `initialize response advertises tools capability without listChanged`() = runTest {
        val (server, client, clientTransport) = createClientServerWithLinkedTransport()

        server.start()
        client.connect(clientTransport)

        val toolsCapability = client.serverCapabilities?.tools
        assertNotNull(toolsCapability)
        assertTrue(toolsCapability.listChanged != true)
    }

    @Test
    fun `Implementation name is stable across different wiki configurations while title reflects the wiki`() =
        runTest {
            val (firstServer, firstClient, firstClientTransport) = createClientServerWithLinkedTransport(
                envConfigProvider = FakeEnvConfigProvider("Wiki One")
            )
            val (secondServer, secondClient, secondClientTransport) = createClientServerWithLinkedTransport(
                envConfigProvider = FakeEnvConfigProvider("Wiki Two")
            )

            firstServer.start()
            firstClient.connect(firstClientTransport)
            secondServer.start()
            secondClient.connect(secondClientTransport)

            val firstServerInfo = firstClient.serverVersion
            val secondServerInfo = secondClient.serverVersion
            assertNotNull(firstServerInfo)
            assertNotNull(secondServerInfo)

            assertEquals(firstServerInfo.name, secondServerInfo.name)
            assertTrue(firstServerInfo.title != secondServerInfo.title)
            assertEquals("0.1.0-test", firstServerInfo.version)
        }

    @Test
    fun `awaitShutdown returns once the transport closes`() = runTest {
        val (server, serverTransport, _) = createServerWithLinkedTransport()
        server.start()

        serverTransport.close()

        withTimeout(5_000) {
            server.awaitShutdown()
        }
    }

    @Test
    fun `explicit session close produces the same shutdown path as a transport close`() = runTest {
        val (server, _, _) = createServerWithLinkedTransport()
        val session = server.start()

        session.close()

        withTimeout(5_000) {
            server.awaitShutdown()
        }
    }

    @Test
    fun `session close hook fires exactly once even when closed more than once`() = runTest {
        val (server, _, _) = createServerWithLinkedTransport()
        val session = server.start()

        var closeCount = 0
        session.onClose { closeCount++ }

        withTimeout(5_000) {
            session.close()
            session.close()
            server.awaitShutdown()
        }

        assertEquals(1, closeCount)
    }

    private fun createServerWithLinkedTransport(
        fakeMediaWikiClient: FakeMediaWikiClient = FakeMediaWikiClient(),
        fakeSearchTool: MediaWikiTool = FakeMediaWikiTool("search_wiki"),
        fakeGetPageContentTool: MediaWikiTool = FakeMediaWikiTool("get_page_content"),
        envConfigProvider: FakeEnvConfigProvider = FakeEnvConfigProvider()
    ): Triple<MediaWikiMCPServer, FakeTransport, FakeTransport> {
        val (serverTransport, clientTransport) = FakeTransport.createLinkedPair()
        val server = MediaWikiMCPServer(
            wikiClient = fakeMediaWikiClient,
            transport = serverTransport,
            searchTool = fakeSearchTool,
            getPageContentTool = fakeGetPageContentTool,
            getPageSectionsTool = GetPageSectionsTool(envConfigProvider),
            getPageSummaryTool = GetPageSummaryTool(envConfigProvider),
            findPageTitlesTool = FindPageTitlesTool(envConfigProvider),
            getCategoryMembersTool = GetCategoryMembersTool(envConfigProvider),
            getPageCategoriesTool = GetPageCategoriesTool(envConfigProvider),
            getPageLinksTool = GetPageLinksTool(envConfigProvider),
            getPageBacklinksTool = GetPageBacklinksTool(envConfigProvider),
            envConfigProvider = envConfigProvider,
            buildConfigProvider = FakeBuildConfigProvider()
        )
        return Triple(server, serverTransport, clientTransport)
    }

    private fun createClientServerWithLinkedTransport(
        fakeMediaWikiClient: FakeMediaWikiClient = FakeMediaWikiClient(),
        fakeSearchTool: MediaWikiTool = FakeMediaWikiTool("search_wiki"),
        fakeGetPageContentTool: MediaWikiTool = FakeMediaWikiTool("get_page_content"),
        envConfigProvider: FakeEnvConfigProvider = FakeEnvConfigProvider()
    ): Triple<MediaWikiMCPServer, Client, FakeTransport> {
        val (serverTransport, clientTransport) = FakeTransport.createLinkedPair()
        val server = MediaWikiMCPServer(
            wikiClient = fakeMediaWikiClient,
            transport = serverTransport,
            searchTool = fakeSearchTool,
            getPageContentTool = fakeGetPageContentTool,
            getPageSectionsTool = GetPageSectionsTool(envConfigProvider),
            getPageSummaryTool = GetPageSummaryTool(envConfigProvider),
            findPageTitlesTool = FindPageTitlesTool(envConfigProvider),
            getCategoryMembersTool = GetCategoryMembersTool(envConfigProvider),
            getPageCategoriesTool = GetPageCategoriesTool(envConfigProvider),
            getPageLinksTool = GetPageLinksTool(envConfigProvider),
            getPageBacklinksTool = GetPageBacklinksTool(envConfigProvider),
            envConfigProvider = envConfigProvider,
            buildConfigProvider = FakeBuildConfigProvider()
        )
        val client = Client(
            Implementation("Test Client", "1.0.0"),
            ClientOptions(capabilities = ClientCapabilities())
        )
        return Triple(server, client, clientTransport)
    }
}
