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
        assertEquals("true", request["redirects"])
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
    fun `handleGetPageBacklinks returns the pages linking to the redirect target and the next cursor`() = runTest {
        val api = FakeMediaWikiApi(
            """
            {"continue":{"lhcontinue":"1081","continue":"||"},
             "query":{"redirects":[{"from":"PacmanFAQ","to":"Pacman"}],
              "pages":[{"pageid":1577,"ns":0,"title":"Pacman","linkshere":[
                {"ns":0,"title":"Frequently asked questions"},{"ns":0,"title":"Cursor themes"}]}]}}
            """
        )

        val result = api.client.handleGetPageBacklinks("PacmanFAQ", limit = 2, cursor = null).getOrThrow()

        assertEquals(
            PageBacklinks("Pacman", listOf("Frequently asked questions", "Cursor themes"), nextCursor = "1081"),
            result
        )
        val request = api.requests.single()
        assertEquals("PacmanFAQ", request["titles"])
        assertEquals("true", request["redirects"])
        assertEquals("linkshere", request["prop"])
        assertEquals("title", request["lhprop"])
        assertEquals("0", request["lhnamespace"])
        assertEquals("!redirect", request["lhshow"])
        assertEquals("2", request["lhlimit"])
        assertFalse(request.contains("lhcontinue"))
    }

    @Test
    fun `handleGetPageBacklinks sends the cursor and returns none on the last page`() = runTest {
        val api = FakeMediaWikiApi(
            """{"batchcomplete":true,"query":{"pages":[{"pageid":1577,"ns":0,"title":"Pacman"}]}}"""
        )

        val result = api.client.handleGetPageBacklinks("Pacman", 2, cursor = "1081").getOrThrow()

        assertEquals("1081", api.requests.single()["lhcontinue"])
        assertEquals(PageBacklinks("Pacman", emptyList(), nextCursor = null), result)
    }

    @Test
    fun `handleGetPageBacklinks fails when the page does not exist`() = runTest {
        val api = FakeMediaWikiApi(
            """{"batchcomplete":true,"query":{"pages":[{"ns":0,"title":"Nope","missing":true}]}}"""
        )

        val result = api.client.handleGetPageBacklinks("Nope", 2, cursor = null)

        assertEquals("The page 'Nope' doesn't exist.", result.exceptionOrNull()?.message)
    }
}
