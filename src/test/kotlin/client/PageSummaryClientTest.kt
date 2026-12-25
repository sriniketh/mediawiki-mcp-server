package client

import com.sriniketh.model.PageSummary
import fakes.FakeMediaWikiApi
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class PageSummaryClientTest {

    @Test
    fun `handleGetPageSummary returns the plain text intro of the redirect target`() = runTest {
        val api = FakeMediaWikiApi(
            """
            {"batchcomplete":true,"query":{"redirects":[{"from":"UK","to":"United Kingdom"}],
             "pages":[{"pageid":31717,"ns":0,"title":"United Kingdom","extract":"The UK is a country."}]}}
            """
        )

        val result = api.client.handleGetPageSummary("UK").getOrThrow()

        assertEquals(PageSummary("United Kingdom", "The UK is a country."), result)
        val request = api.requests.single()
        assertEquals("query", request["action"])
        assertEquals("extracts", request["prop"])
        assertEquals("UK", request["titles"])
        assertEquals("true", request["exintro"])
        assertEquals("true", request["explaintext"])
        assertEquals("true", request["redirects"])
        assertEquals("2", request["formatversion"])
    }

    @Test
    fun `handleGetPageSummary uses the lead section when the wiki has no TextExtracts extension`() = runTest {
        val api = FakeMediaWikiApi(
            """
            {"batchcomplete":true,"warnings":{"query":{"warnings":"Unrecognized value for parameter \"prop\": extracts"}},
             "query":{"pages":[{"pageid":1,"ns":0,"title":"Pacman"}]}}
            """,
            LEAD_SECTION
        )

        val result = api.client.handleGetPageSummary("pacman").getOrThrow()

        assertEquals(PageSummary("Pacman", "A package manager."), result)
        assertEquals("parse", api.requests[1]["action"])
        assertEquals("Pacman", api.requests[1]["page"])
        assertEquals("0", api.requests[1]["section"])
    }

    @Test
    fun `handleGetPageSummary uses the lead section when the extract is empty`() = runTest {
        val api = FakeMediaWikiApi(
            """{"batchcomplete":true,"query":{"pages":[{"pageid":1,"ns":0,"title":"Pacman","extract":""}]}}""",
            LEAD_SECTION
        )

        val result = api.client.handleGetPageSummary("Pacman").getOrThrow()

        assertEquals("A package manager.", result.summary)
    }

    @Test
    fun `handleGetPageSummary uses the lead section when the extract lost its list`() = runTest {
        val api = FakeMediaWikiApi(
            """
            {"batchcomplete":true,"query":{"pages":[{"pageid":1,"ns":0,"title":"Mario (disambiguation)",
             "extract":"Mario can refer to one of the following:\n"}]}}
            """,
            """
            {"parse":{"title":"Mario (disambiguation)","pageid":1,"redirects":[],"text":{"*":
             "<p><b>Mario</b> can refer to one of the following:</p><ul><li>Mario, the protagonist.</li><li>Baby Mario.</li></ul>"}}}
            """
        )

        val result = api.client.handleGetPageSummary("Mario (disambiguation)").getOrThrow()

        assertEquals(
            "Mario can refer to one of the following: Mario, the protagonist. Baby Mario.",
            result.summary
        )
    }

    @Test
    fun `handleGetPageSummary leaves infoboxes, hatnotes and references out of the lead section`() = runTest {
        val api = FakeMediaWikiApi(
            NO_EXTRACT,
            """
            {"parse":{"title":"Pacman","pageid":1,"redirects":[],"text":{"*":
             "<div class=\"mw-parser-output\"><div class=\"hatnote\">Not to be confused with Pac-Man.</div><table class=\"infobox\"><tr><td>Written in C</td></tr></table><p>A package manager.<sup class=\"reference\">[1]</sup></p><div class=\"mw-references-wrap\"><ol class=\"references\"><li>Retrieved 2024.</li></ol></div></div>"}}}
            """
        )

        val result = api.client.handleGetPageSummary("Pacman").getOrThrow()

        assertEquals("A package manager.", result.summary)
    }

    @Test
    fun `handleGetPageSummary keeps a lead section that consists only of a table`() = runTest {
        val api = FakeMediaWikiApi(
            NO_EXTRACT,
            """
            {"parse":{"title":"Pacman","pageid":1,"redirects":[],"text":{"*":
             "<table><tr><td>Welcome to the wiki!</td></tr></table>"}}}
            """
        )

        val result = api.client.handleGetPageSummary("Pacman").getOrThrow()

        assertEquals("Welcome to the wiki!", result.summary)
    }

    @Test
    fun `handleGetPageSummary fails when the page does not exist`() = runTest {
        val api = FakeMediaWikiApi(
            """{"batchcomplete":true,"query":{"pages":[{"ns":0,"title":"Nope zzz","missing":true}]}}"""
        )

        val result = api.client.handleGetPageSummary("Nope_zzz")

        assertEquals("The page 'Nope zzz' doesn't exist.", result.exceptionOrNull()?.message)
    }

    @Test
    fun `handleGetPageSummary fails with the API's reason when the title is invalid`() = runTest {
        val api = FakeMediaWikiApi(
            """
            {"batchcomplete":true,"query":{"pages":[{"title":"a[b",
             "invalidreason":"The requested page title contains invalid characters: \"[\".","invalid":true}]}}
            """
        )

        val result = api.client.handleGetPageSummary("a[b")

        assertEquals(
            "The requested page title contains invalid characters: \"[\".",
            result.exceptionOrNull()?.message
        )
    }

    @Test
    fun `handleGetPageSummary fails instead of answering for one of several titles`() = runTest {
        val api = FakeMediaWikiApi(
            """
            {"batchcomplete":true,"query":{"pages":[
                {"pageid":1,"ns":0,"title":"Salmon","extract":"A fish."},
                {"pageid":2,"ns":0,"title":"Tuna","extract":"Another fish."}
            ]}}
            """
        )

        val result = api.client.handleGetPageSummary("Salmon|Tuna")

        assertEquals("'Salmon|Tuna' is not the title of a single page on this wiki.", result.exceptionOrNull()?.message)
    }

    @Test
    fun `handleGetPageSummary fails clearly when the API returns no page for the title`() = runTest {
        val api = FakeMediaWikiApi(
            """{"batchcomplete":true,"query":{"interwiki":[{"title":"fr:Paris","iw":"fr"}]}}""",
            """{"batchcomplete":true}"""
        )

        val interwiki = api.client.handleGetPageSummary("fr:Paris")
        val blank = api.client.handleGetPageSummary("")

        assertEquals("'fr:Paris' is not the title of a single page on this wiki.", interwiki.exceptionOrNull()?.message)
        assertEquals("'' is not the title of a single page on this wiki.", blank.exceptionOrNull()?.message)
    }

    private companion object {
        const val NO_EXTRACT =
            """{"batchcomplete":true,"query":{"pages":[{"pageid":1,"ns":0,"title":"Pacman"}]}}"""
        const val LEAD_SECTION =
            """{"parse":{"title":"Pacman","pageid":1,"redirects":[],"text":{"*":"<p>A <b>package</b> manager.</p>"}}}"""
    }
}
