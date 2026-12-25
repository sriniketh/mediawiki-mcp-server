package mcp

import com.sriniketh.model.PageContent
import fakes.FakeMediaWikiClient
import fakes.connectedClient
import io.modelcontextprotocol.kotlin.sdk.types.TextContent
import kotlinx.coroutines.test.runTest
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
    fun `get_page_content returns an error result when the URL lookup fails`() = runTest {
        wikiClient.setPageUrlResult(Result.failure(Exception("Timed out")))

        val result = connectedClient(wikiClient)
            .callTool("get_page_content", buildJsonObject { put("page_title", "UK") })

        assertEquals(true, result.isError)
        assertEquals(
            """{"error":"Error occurred while fetching page content: Timed out"}""",
            (result.content.single() as TextContent).text
        )
    }
}
