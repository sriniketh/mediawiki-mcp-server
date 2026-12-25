package client

import fakes.FakeMediaWikiApi
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class PageUrlClientTest {

    @Test
    fun `handleGetPageUrl returns the full URL reported by the wiki`() = runTest {
        val api = FakeMediaWikiApi(
            """
            {"batchcomplete":true,"query":{"pages":[{"pageid":736,"ns":0,"title":"Albert Einstein",
             "contentmodel":"wikitext","pagelanguage":"en","touched":"2026-12-24T00:00:00Z","lastrevid":1,"length":2,
             "fullurl":"https://en.wikipedia.org/wiki/Albert_Einstein",
             "editurl":"https://en.wikipedia.org/w/index.php?title=Albert_Einstein&action=edit",
             "canonicalurl":"http://en.wikipedia.org/wiki/Albert_Einstein"}]}}
            """
        )

        val result = api.client.handleGetPageUrl("Albert Einstein")

        assertEquals("https://en.wikipedia.org/wiki/Albert_Einstein", result.getOrThrow())
        val request = api.requests.single()
        assertEquals("Albert Einstein", request["titles"])
        assertEquals("info", request["prop"])
        assertEquals("url", request["inprop"])
    }

    @Test
    fun `handleGetPageUrl fails when the wiki returns no URL`() = runTest {
        val api = FakeMediaWikiApi(
            """{"batchcomplete":true,"query":{"pages":[{"ns":-1,"title":"Special:Version","special":true}]}}"""
        )

        assertEquals(
            "The wiki returned no URL for the page 'Special:Version'.",
            api.client.handleGetPageUrl("Special:Version").exceptionOrNull()?.message
        )
    }

    @Test
    fun `handleGetPageUrl fails when the page does not exist`() = runTest {
        val api = FakeMediaWikiApi(
            """{"batchcomplete":true,"query":{"pages":[{"ns":0,"title":"Nope","missing":true,
               "canonicalurl":"https://en.wikipedia.org/wiki/Nope"}]}}"""
        )

        assertEquals("The page 'Nope' doesn't exist.", api.client.handleGetPageUrl("Nope").exceptionOrNull()?.message)
    }
}
