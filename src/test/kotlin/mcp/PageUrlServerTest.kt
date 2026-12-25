package mcp

import com.sriniketh.model.PageContent
import fakes.FakeMediaWikiClient
import fakes.connectedClient
import io.modelcontextprotocol.kotlin.sdk.types.ListToolsRequest
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals

class PageUrlServerTest {

    private val wikiClient = FakeMediaWikiClient().apply {
        setPageContentResult(Result.success(PageContent("United Kingdom", mapOf("*" to "<p>A country.</p>"))))
    }

    @Test
    fun `get_page_content returns the wiki's URL for the resolved title`() = runTest {
        wikiClient.setPageUrlResult(Result.success("https://testwiki.org/wiki/United_Kingdom"))

        val result = connectedClient(wikiClient)
            .callTool("get_page_content", buildJsonObject { put("page_title", "UK") })

        assertEquals(
            "https://testwiki.org/wiki/United_Kingdom",
            result.structuredContent?.get("url")?.jsonPrimitive?.content
        )
        assertEquals("United Kingdom", wikiClient.requestedUrlTitle)
    }

    @Test
    fun `get_page_content still returns the content when the URL lookup fails`() = runTest {
        wikiClient.setPageUrlResult(Result.failure(Exception("Too Many Requests")))
        val client = connectedClient(wikiClient)

        val result = client.callTool("get_page_content", buildJsonObject { put("page_title", "UK") })

        assertEquals<JsonElement?>(
            Json.parseToJsonElement("""{"title":"United Kingdom","content":"A country.","word_count":2}"""),
            result.structuredContent
        )
        val tool = client.listTools(ListToolsRequest()).tools.single { it.name == "get_page_content" }
        assertEquals(listOf("title", "content", "word_count"), tool.outputSchema?.required)
    }
}
