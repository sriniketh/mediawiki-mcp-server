package mcp

import com.sriniketh.model.PageBacklinks
import com.sriniketh.model.PageLinks
import fakes.FakeMediaWikiClient
import fakes.connectedClient
import io.modelcontextprotocol.kotlin.sdk.types.ListToolsRequest
import io.modelcontextprotocol.kotlin.sdk.types.TextContent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals

class PageLinksServerTest {

    private val wikiClient = FakeMediaWikiClient()

    @Test
    fun `get_page_links returns the links and next_cursor`() = runTest {
        wikiClient.setPageLinksResult(Result.success(PageLinks("Salmon", listOf("Abigail"), nextCursor = "1|0|A")))

        val result = connectedClient(wikiClient)
            .callTool("get_page_links", buildJsonObject { put("page_title", "Salmon") })

        assertEquals<JsonElement?>(
            Json.parseToJsonElement("""{"title":"Salmon","links":["Abigail"],"next_cursor":"1|0|A"}"""),
            result.structuredContent
        )
    }

    @Test
    fun `get_page_backlinks omits next_cursor when there are no more pages`() = runTest {
        wikiClient.setPageBacklinksResult(Result.success(PageBacklinks("Salmon", listOf("Fish"), nextCursor = null)))

        val result = connectedClient(wikiClient)
            .callTool("get_page_backlinks", buildJsonObject { put("page_title", "Salmon") })

        assertEquals<JsonElement?>(
            Json.parseToJsonElement("""{"title":"Salmon","backlinks":["Fish"]}"""),
            result.structuredContent
        )
        assertEquals(50, wikiClient.requestedLimit) // The default stated in the tools' input schemas
    }

    @Test
    fun `link tools pass their arguments to the client`() = runTest {
        val client = connectedClient(wikiClient)

        client.callTool(
            "get_page_links",
            buildJsonObject { put("page_title", "Salmon"); put("limit", 7); put("cursor", "links") }
        )
        assertEquals("Salmon", wikiClient.requestedPageTitle)
        assertEquals(7, wikiClient.requestedLimit)
        assertEquals("links", wikiClient.requestedCursor)

        client.callTool(
            "get_page_backlinks",
            buildJsonObject { put("page_title", "Tuna"); put("limit", 8); put("cursor", "backlinks") }
        )
        assertEquals("Tuna", wikiClient.requestedPageTitle)
        assertEquals(8, wikiClient.requestedLimit)
        assertEquals("backlinks", wikiClient.requestedCursor)
    }

    @Test
    fun `link tools return error results when the client fails`() = runTest {
        wikiClient.setPageLinksResult(Result.failure(Exception("No such page")))
        wikiClient.setPageBacklinksResult(Result.failure(Exception("Bad title")))
        val client = connectedClient(wikiClient)

        val links = client.callTool("get_page_links", buildJsonObject { put("page_title", "x") })
        val backlinks = client.callTool("get_page_backlinks", buildJsonObject { put("page_title", "x") })

        assertEquals(listOf<Boolean?>(true, true), listOf(links.isError, backlinks.isError))
        assertEquals(
            """{"error":"Error occurred while fetching page links: No such page"}""",
            (links.content.single() as TextContent).text
        )
        assertEquals(
            """{"error":"Error occurred while fetching page backlinks: Bad title"}""",
            (backlinks.content.single() as TextContent).text
        )
    }

    @Test
    fun `link tools declare their required fields`() = runTest {
        val tools = connectedClient(wikiClient).listTools(ListToolsRequest()).tools.associateBy { it.name }

        val links = tools.getValue("get_page_links")
        assertEquals(setOf("page_title", "limit", "cursor"), links.inputSchema.properties?.keys)
        assertEquals(listOf("page_title"), links.inputSchema.required)
        assertEquals(listOf("title", "links"), links.outputSchema?.required)

        val backlinks = tools.getValue("get_page_backlinks")
        assertEquals(setOf("page_title", "limit", "cursor"), backlinks.inputSchema.properties?.keys)
        assertEquals(listOf("page_title"), backlinks.inputSchema.required)
        assertEquals(listOf("title", "backlinks"), backlinks.outputSchema?.required)
    }
}
