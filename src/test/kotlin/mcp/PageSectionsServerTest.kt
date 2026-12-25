package mcp

import com.sriniketh.model.PageContent
import com.sriniketh.model.PageSection
import com.sriniketh.model.PageSections
import fakes.FakeMediaWikiClient
import fakes.connectedClient
import io.modelcontextprotocol.kotlin.sdk.types.ListToolsRequest
import io.modelcontextprotocol.kotlin.sdk.types.TextContent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PageSectionsServerTest {

    private val wikiClient = FakeMediaWikiClient()

    @Test
    fun `get_page_sections returns the sections and omits index when it is not fetchable`() = runTest {
        wikiClient.setPageSectionsResult(
            Result.success(
                PageSections(
                    title = "Salmon",
                    sections = listOf(
                        PageSection(index = 1, number = "1", title = "Map", level = 2),
                        PageSection(index = null, number = "2", title = "Transcluded", level = 2)
                    )
                )
            )
        )

        val result = connectedClient(wikiClient)
            .callTool("get_page_sections", buildJsonObject { put("page_title", "Salmon") })

        val expected = Json.parseToJsonElement(
            """
            {"title":"Salmon","sections":[
                {"index":1,"number":"1","title":"Map","level":2},
                {"number":"2","title":"Transcluded","level":2}
            ]}
            """
        )
        assertEquals<JsonElement?>(expected, result.structuredContent)
        assertEquals(expected, Json.parseToJsonElement((result.content.single() as TextContent).text))
    }

    @Test
    fun `get_page_sections returns an error result when the client fails`() = runTest {
        wikiClient.setPageSectionsResult(Result.failure(Exception("No such page")))

        val result = connectedClient(wikiClient)
            .callTool("get_page_sections", buildJsonObject { put("page_title", "Nope") })

        assertEquals(true, result.isError)
        assertNull(result.structuredContent)
        assertEquals(
            """{"error":"Error occurred while fetching page sections: No such page"}""",
            (result.content.single() as TextContent).text
        )
    }

    @Test
    fun `get_page_content passes the requested section to the client`() = runTest {
        wikiClient.setPageContentResult(Result.success(PageContent("Salmon", mapOf("*" to "<p>Map</p>"))))

        connectedClient(wikiClient).callTool(
            "get_page_content",
            buildJsonObject {
                put("page_title", "Salmon")
                put("section", 3)
            }
        )

        assertEquals(3, wikiClient.requestedSection)
    }

    @Test
    fun `get_page_content counts no words in an empty lead section`() = runTest {
        wikiClient.setPageContentResult(Result.success(PageContent("Salmon", mapOf("*" to "<div></div>"))))

        val result = connectedClient(wikiClient).callTool(
            "get_page_content",
            buildJsonObject {
                put("page_title", "Salmon")
                put("section", 0)
            }
        )

        assertEquals(0, result.structuredContent?.get("word_count")?.jsonPrimitive?.int)
    }

    @Test
    fun `get_page_sections requires only page_title`() = runTest {
        val tool = connectedClient(wikiClient).listTools(ListToolsRequest()).tools
            .single { it.name == "get_page_sections" }

        assertEquals(setOf("page_title"), tool.inputSchema.properties?.keys)
        assertEquals(listOf("page_title"), tool.inputSchema.required)
        assertEquals(listOf("title", "sections"), tool.outputSchema?.required)
        val section = tool.outputSchema?.properties?.get("sections")?.jsonObject?.get("items")?.jsonObject
        assertEquals(
            listOf("number", "title", "level"),
            section?.get("required")?.jsonArray?.map { it.jsonPrimitive.content }
        )
    }
}
