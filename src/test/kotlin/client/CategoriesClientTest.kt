package client

import com.sriniketh.model.CategoryMember
import com.sriniketh.model.PageCategories
import fakes.FakeMediaWikiApi
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class CategoriesClientTest {

    @Test
    fun `handleGetCategoryMembers returns the members and the cursor of the next page`() = runTest {
        val api = FakeMediaWikiApi(
            """
            {"batchcomplete":true,"continue":{"cmcontinue":"subcat|4641|3501","continue":"-||"},
             "query":{"categorymembers":[
                {"ns":0,"title":"Fish","type":"page"},
                {"ns":14,"title":"Category:Crab pot fish","type":"subcat"}
             ]}}
            """
        )

        val result = api.client.handleGetCategoryMembers("Category:Fish", limit = 2, cursor = null).getOrThrow()

        assertEquals(
            listOf(CategoryMember("Fish", "page"), CategoryMember("Category:Crab pot fish", "subcat")),
            result.members
        )
        assertEquals("subcat|4641|3501", result.nextCursor)
        val request = api.requests.single()
        assertEquals("query", request["action"])
        assertEquals("categorymembers", request["list"])
        assertEquals("Category:Fish", request["cmtitle"])
        assertEquals("2", request["cmlimit"])
        assertEquals("title|type", request["cmprop"])
        assertFalse(request.contains("cmcontinue"))
    }

    @Test
    fun `handleGetCategoryMembers sends the cursor and returns none on the last page`() = runTest {
        val api = FakeMediaWikiApi(
            """{"batchcomplete":true,"query":{"categorymembers":[{"ns":0,"title":"Tuna","type":"page"}]}}"""
        )

        val result = api.client.handleGetCategoryMembers("Category:Fish", 2, cursor = "subcat|4641|3501").getOrThrow()

        assertEquals("subcat|4641|3501", api.requests.single()["cmcontinue"])
        assertNull(result.nextCursor)
    }

    @Test
    fun `handleGetCategoryMembers adds the namespace when the name has none`() = runTest {
        val api = FakeMediaWikiApi(
            """{"batchcomplete":true,"query":{"categorymembers":[{"ns":0,"title":"Fish","type":"page"}]}}"""
        )

        val result = api.client.handleGetCategoryMembers("Fish", 5, cursor = null).getOrThrow()

        assertEquals(listOf(CategoryMember("Fish", "page")), result.members)
        assertEquals(listOf<String?>("Category:Fish"), api.requests.map { it["cmtitle"] })
    }

    @Test
    fun `handleGetCategoryMembers keeps a localized namespace`() = runTest {
        val api = FakeMediaWikiApi(NO_MEMBERS)

        api.client.handleGetCategoryMembers("Kategorie:Fische", 5, cursor = null).getOrThrow()

        assertEquals(listOf<String?>("Kategorie:Fische"), api.requests.map { it["cmtitle"] })
    }

    @Test
    fun `handleGetCategoryMembers adds the namespace when the colon is part of the name`() = runTest {
        val api = FakeMediaWikiApi(INVALID_CATEGORY, NO_MEMBERS)

        api.client.handleGetCategoryMembers("Captain Toad: Treasure Tracker", 5, cursor = null).getOrThrow()

        assertEquals(
            listOf<String?>("Captain Toad: Treasure Tracker", "Category:Captain Toad: Treasure Tracker"),
            api.requests.map { it["cmtitle"] }
        )
    }

    @Test
    fun `handleGetCategoryMembers adds the namespace when the name starts like a link to another wiki`() = runTest {
        val api = FakeMediaWikiApi(
            """{"error":{"code":"invalidtitle","info":"Bad title \"Wikipedia: Foo\".","docref":""}}""",
            NO_MEMBERS
        )

        api.client.handleGetCategoryMembers("Wikipedia: Foo", 5, cursor = null).getOrThrow()

        assertEquals(listOf<String?>("Wikipedia: Foo", "Category:Wikipedia: Foo"), api.requests.map { it["cmtitle"] })
    }

    @Test
    fun `handleGetCategoryMembers does not retry other API errors`() = runTest {
        val api = FakeMediaWikiApi("""{"error":{"code":"badcontinue","info":"Invalid continue param.","docref":""}}""")

        val result = api.client.handleGetCategoryMembers("Category:Fish", 5, cursor = "garbage")

        assertEquals("Invalid continue param.", result.exceptionOrNull()?.message)
        assertEquals(1, api.requests.size)
    }

    @Test
    fun `handleGetPageCategories returns the visible categories of the redirect target`() = runTest {
        val api = FakeMediaWikiApi(
            """
            {"batchcomplete":true,"query":{"redirects":[{"from":"Salmons","to":"Salmon"}],
             "pages":[{"pageid":2472,"ns":0,"title":"Salmon","categories":[
                {"ns":14,"title":"Category:Fall fish"},{"ns":14,"title":"Category:River fish"}]}]}}
            """
        )

        val result = api.client.handleGetPageCategories("Salmons").getOrThrow()

        assertEquals(PageCategories("Salmon", listOf("Category:Fall fish", "Category:River fish")), result)
        val request = api.requests.single()
        assertEquals("categories", request["prop"])
        assertEquals("!hidden", request["clshow"])
        assertEquals("max", request["cllimit"])
    }

    @Test
    fun `handleGetPageCategories returns an empty list for a page without categories`() = runTest {
        val api = FakeMediaWikiApi(
            """{"batchcomplete":true,"query":{"pages":[{"pageid":1,"ns":0,"title":"Salmon"}]}}"""
        )

        assertEquals(emptyList(), api.client.handleGetPageCategories("Salmon").getOrThrow().categories)
    }

    @Test
    fun `handleGetPageCategories fails when the page does not exist`() = runTest {
        val api = FakeMediaWikiApi(
            """{"batchcomplete":true,"query":{"pages":[{"ns":0,"title":"Nope","missing":true}]}}"""
        )

        assertEquals(
            "The page 'Nope' doesn't exist.",
            api.client.handleGetPageCategories("Nope").exceptionOrNull()?.message
        )
    }

    private companion object {
        const val NO_MEMBERS = """{"batchcomplete":true,"query":{"categorymembers":[]}}"""
        const val INVALID_CATEGORY =
            """{"error":{"code":"invalidcategory","info":"The category name you entered is not valid.","docref":""}}"""
    }
}
