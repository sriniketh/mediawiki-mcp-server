package mcp

import com.sriniketh.model.CategoryMember
import com.sriniketh.model.CategoryMembers
import com.sriniketh.model.PageCategories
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

class CategoriesServerTest {

    private val wikiClient = FakeMediaWikiClient()

    @Test
    fun `get_category_members returns the members and next_cursor`() = runTest {
        wikiClient.setCategoryMembersResult(
            Result.success(CategoryMembers(listOf(CategoryMember("Fish", "page")), nextCursor = "page|1"))
        )

        val result = connectedClient(wikiClient)
            .callTool("get_category_members", buildJsonObject { put("category", "Fish") })

        assertEquals<JsonElement?>(
            Json.parseToJsonElement("""{"members":[{"title":"Fish","type":"page"}],"next_cursor":"page|1"}"""),
            result.structuredContent
        )
    }

    @Test
    fun `get_category_members omits next_cursor when there are no more members`() = runTest {
        wikiClient.setCategoryMembersResult(Result.success(CategoryMembers(emptyList(), nextCursor = null)))

        val result = connectedClient(wikiClient)
            .callTool("get_category_members", buildJsonObject { put("category", "Fish") })

        assertEquals<JsonElement?>(Json.parseToJsonElement("""{"members":[]}"""), result.structuredContent)
        assertEquals(50, wikiClient.requestedLimit) // The default stated in the tool's input schema
    }

    @Test
    fun `get_category_members passes its arguments to the client`() = runTest {
        connectedClient(wikiClient).callTool(
            "get_category_members",
            buildJsonObject {
                put("category", "Fish")
                put("limit", 7)
                put("cursor", "page|1")
            }
        )

        assertEquals("Fish", wikiClient.requestedCategory)
        assertEquals(7, wikiClient.requestedLimit)
        assertEquals("page|1", wikiClient.requestedCursor)
    }

    @Test
    fun `get_page_categories returns the categories`() = runTest {
        wikiClient.setPageCategoriesResult(Result.success(PageCategories("Salmon", listOf("Category:Fall fish"))))

        val result = connectedClient(wikiClient)
            .callTool("get_page_categories", buildJsonObject { put("page_title", "Salmon") })

        assertEquals<JsonElement?>(
            Json.parseToJsonElement("""{"title":"Salmon","categories":["Category:Fall fish"]}"""),
            result.structuredContent
        )
        assertEquals("Salmon", wikiClient.requestedPageTitle)
    }

    @Test
    fun `category tools return error results when the client fails`() = runTest {
        wikiClient.setCategoryMembersResult(Result.failure(Exception("Bad category")))
        wikiClient.setPageCategoriesResult(Result.failure(Exception("No such page")))
        val client = connectedClient(wikiClient)

        val members = client.callTool("get_category_members", buildJsonObject { put("category", "x") })
        val categories = client.callTool("get_page_categories", buildJsonObject { put("page_title", "x") })

        assertEquals(listOf<Boolean?>(true, true), listOf(members.isError, categories.isError))
        assertEquals(
            """{"error":"Error occurred while fetching category members: Bad category"}""",
            (members.content.single() as TextContent).text
        )
        assertEquals(
            """{"error":"Error occurred while fetching page categories: No such page"}""",
            (categories.content.single() as TextContent).text
        )
    }

    @Test
    fun `category tools declare their required fields`() = runTest {
        val tools = connectedClient(wikiClient).listTools(ListToolsRequest()).tools.associateBy { it.name }

        val members = tools.getValue("get_category_members")
        assertEquals(setOf("category", "limit", "cursor"), members.inputSchema.properties?.keys)
        assertEquals(listOf("category"), members.inputSchema.required)
        assertEquals(listOf("members"), members.outputSchema?.required)

        val categories = tools.getValue("get_page_categories")
        assertEquals(listOf("page_title"), categories.inputSchema.required)
        assertEquals(listOf("title", "categories"), categories.outputSchema?.required)
    }
}
