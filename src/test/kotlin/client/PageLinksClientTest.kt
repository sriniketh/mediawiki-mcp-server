package client

import com.sriniketh.model.PageBacklinks
import com.sriniketh.model.PageLinks
import fakes.FakeMediaWikiApi
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class PageLinksClientTest {

    @Test
    fun `handleGetPageLinks returns the links of the redirect target and the cursor of the next page`() = runTest {
        val api = FakeMediaWikiApi(
            """
            {"continue":{"plcontinue":"2472|0|Acorn","continue":"||"},
             "query":{"redirects":[{"from":"Salmons","to":"Salmon"}],
              "pages":[{"pageid":2472,"ns":0,"title":"Salmon","links":[
                {"ns":0,"title":"2 Willow Lane"},{"ns":0,"title":"Abigail"}]}]}}
            """
        )

        val result = api.client.handleGetPageLinks("Salmons", limit = 2, cursor = null).getOrThrow()

        assertEquals(PageLinks("Salmon", listOf("2 Willow Lane", "Abigail"), nextCursor = "2472|0|Acorn"), result)
        val request = api.requests.single()
        assertEquals("links", request["prop"])
        assertEquals("0", request["plnamespace"])
        assertEquals("2", request["pllimit"])
        assertFalse(request.contains("plcontinue"))
    }

    @Test
    fun `handleGetPageLinks sends the cursor and returns none on the last page`() = runTest {
        val api = FakeMediaWikiApi(
            """
            {"batchcomplete":true,"query":{"pages":[
                {"pageid":2472,"ns":0,"title":"Salmon","links":[{"ns":0,"title":"Willy"}]}]}}
            """
        )

        val result = api.client.handleGetPageLinks("Salmon", 2, cursor = "2472|0|Willy").getOrThrow()

        assertEquals("2472|0|Willy", api.requests.single()["plcontinue"])
        assertEquals(PageLinks("Salmon", listOf("Willy"), nextCursor = null), result)
    }

    @Test
    fun `handleGetPageLinks fails when the page does not exist`() = runTest {
        val api = FakeMediaWikiApi(
            """{"batchcomplete":true,"query":{"pages":[{"ns":0,"title":"Nope","missing":true}]}}"""
        )

        val result = api.client.handleGetPageLinks("Nope", 2, cursor = null)

        assertEquals("The page 'Nope' doesn't exist.", result.exceptionOrNull()?.message)
    }

    @Test
    fun `handleGetPageBacklinks returns the linking pages and the cursor of the next page`() = runTest {
        val api = FakeMediaWikiApi(
            """
            {"batchcomplete":true,"continue":{"blcontinue":"0|255","continue":"-||"},
             "query":{"backlinks":[{"pageid":208,"ns":0,"title":"Fish"},{"pageid":209,"ns":0,"title":"Quests"}]}}
            """
        )

        val result = api.client.handleGetPageBacklinks("Salmon", limit = 2, cursor = null).getOrThrow()

        assertEquals(PageBacklinks(listOf("Fish", "Quests"), nextCursor = "0|255"), result)
        val request = api.requests.single()
        assertEquals("query", request["action"])
        assertEquals("backlinks", request["list"])
        assertEquals("Salmon", request["bltitle"])
        assertEquals("0", request["blnamespace"])
        assertEquals("nonredirects", request["blfilterredir"])
        assertEquals("2", request["bllimit"])
        assertFalse(request.contains("blcontinue"))
    }

    @Test
    fun `handleGetPageBacklinks sends the cursor and returns none on the last page`() = runTest {
        val api = FakeMediaWikiApi("""{"batchcomplete":true,"query":{"backlinks":[]}}""")

        val result = api.client.handleGetPageBacklinks("Salmon", 2, cursor = "0|255").getOrThrow()

        assertEquals("0|255", api.requests.single()["blcontinue"])
        assertEquals(PageBacklinks(emptyList(), nextCursor = null), result)
    }

    @Test
    fun `handleGetPageBacklinks fails with the message reported by the API`() = runTest {
        val api = FakeMediaWikiApi("""{"error":{"code":"invalidtitle","info":"Bad title \"a[b\".","docref":""}}""")

        val result = api.client.handleGetPageBacklinks("a[b", 2, cursor = null)

        assertEquals("Bad title \"a[b\".", result.exceptionOrNull()?.message)
    }
}
