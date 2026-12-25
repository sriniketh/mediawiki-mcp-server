package mcp

import com.sriniketh.model.PageSummary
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

class PageSummaryServerTest {

    private val wikiClient = FakeMediaWikiClient()

    @Test
    fun `get_page_summary returns the title and summary`() = runTest {
        wikiClient.setPageSummaryResult(Result.success(PageSummary("United Kingdom", "The UK is a country.")))

        val result = connectedClient(wikiClient)
            .callTool("get_page_summary", buildJsonObject { put("page_title", "UK") })

        assertEquals<JsonElement?>(
            Json.parseToJsonElement("""{"title":"United Kingdom","summary":"The UK is a country."}"""),
            result.structuredContent
        )
    }

    @Test
    fun `get_page_summary returns an error result when the client fails`() = runTest {
        wikiClient.setPageSummaryResult(Result.failure(Exception("No such page")))

        val result = connectedClient(wikiClient)
            .callTool("get_page_summary", buildJsonObject { put("page_title", "Nope") })

        assertEquals(true, result.isError)
        assertEquals(
            """{"error":"Error occurred while fetching page summary: No such page"}""",
            (result.content.single() as TextContent).text
        )
    }

    @Test
    fun `get_page_summary requires only page_title`() = runTest {
        val tool = connectedClient(wikiClient).listTools(ListToolsRequest()).tools
            .single { it.name == "get_page_summary" }

        assertEquals(setOf("page_title"), tool.inputSchema.properties?.keys)
        assertEquals(listOf("page_title"), tool.inputSchema.required)
        assertEquals(listOf("title", "summary"), tool.outputSchema?.required)
    }
}
