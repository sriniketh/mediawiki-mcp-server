package mcp

import com.sriniketh.model.PageTitle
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

class FindPageTitlesServerTest {

    private val wikiClient = FakeMediaWikiClient()

    @Test
    fun `find_page_titles returns the matching titles`() = runTest {
        wikiClient.setPageTitlesResult(Result.success(listOf(PageTitle("Salmon", "https://testwiki.org/Salmon"))))

        val result = connectedClient(wikiClient)
            .callTool("find_page_titles", buildJsonObject { put("query", "salm") })

        assertEquals<JsonElement?>(
            Json.parseToJsonElement("""{"results":[{"title":"Salmon","url":"https://testwiki.org/Salmon"}]}"""),
            result.structuredContent
        )
    }

    @Test
    fun `find_page_titles passes query and limit to the client, with a default limit of 10`() = runTest {
        val client = connectedClient(wikiClient)

        client.callTool("find_page_titles", buildJsonObject { put("query", "salm") })
        assertEquals("salm", wikiClient.requestedQuery)
        assertEquals(10, wikiClient.requestedLimit)

        client.callTool("find_page_titles", buildJsonObject { put("query", "salm"); put("limit", 3) })
        assertEquals(3, wikiClient.requestedLimit)
    }

    @Test
    fun `find_page_titles returns an error result when the client fails`() = runTest {
        wikiClient.setPageTitlesResult(Result.failure(Exception("Timed out")))

        val result = connectedClient(wikiClient)
            .callTool("find_page_titles", buildJsonObject { put("query", "salm") })

        assertEquals(true, result.isError)
        assertEquals(
            """{"error":"Error occurred while finding page titles: Timed out"}""",
            (result.content.single() as TextContent).text
        )
    }

    @Test
    fun `find_page_titles requires only query`() = runTest {
        val tool = connectedClient(wikiClient).listTools(ListToolsRequest()).tools
            .single { it.name == "find_page_titles" }

        assertEquals(setOf("query", "limit"), tool.inputSchema.properties?.keys)
        assertEquals(listOf("query"), tool.inputSchema.required)
        assertEquals(listOf("results"), tool.outputSchema?.required)
    }
}
