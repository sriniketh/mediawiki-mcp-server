package client

import com.sriniketh.model.PageSection
import fakes.FakeMediaWikiApi
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class PageSectionsClientTest {

    @Test
    fun `handleGetPageSections returns the sections of the redirect target`() = runTest {
        val api = FakeMediaWikiApi(
            """
            {"parse":{"title":"Salmon","pageid":2472,"redirects":[{"from":"Salmons","to":"Salmon"}],"sections":[
                {"toclevel":1,"level":"2","line":"Map","number":"1","index":"1","fromtitle":"Salmon","byteoffset":810,"anchor":"Map","linkAnchor":"Map"},
                {"toclevel":2,"level":"3","line":"<i>River</i> &amp; Sea","number":"1.1","index":"2","fromtitle":"Salmon","byteoffset":893,"anchor":"River","linkAnchor":"River"}
            ]}}
            """
        )

        val result = api.client.handleGetPageSections("Salmons").getOrThrow()

        assertEquals("Salmon", result.title)
        assertEquals(
            listOf(
                PageSection(index = 1, number = "1", title = "Map", level = 2),
                PageSection(index = 2, number = "1.1", title = "River & Sea", level = 3)
            ),
            result.sections
        )
        val request = api.requests.single()
        assertEquals("parse", request["action"])
        assertEquals("Salmons", request["page"])
        assertEquals("sections", request["prop"])
        assertEquals("true", request["redirects"])
    }

    @Test
    fun `handleGetPageSections leaves index unset for sections that cannot be fetched from the page`() = runTest {
        val api = FakeMediaWikiApi(
            """
            {"parse":{"title":"Log","pageid":1,"redirects":[],"sections":[
                {"toclevel":1,"level":"2","line":"Transcluded","number":"1","index":"T-1","fromtitle":"Template:Log","byteoffset":null,"anchor":"Transcluded","linkAnchor":"Transcluded"},
                {"toclevel":1,"level":"2","line":"Raw HTML heading","number":"2","index":"","fromtitle":false,"byteoffset":null,"anchor":"Raw","linkAnchor":"Raw"}
            ]}}
            """
        )

        val sections = api.client.handleGetPageSections("Log").getOrThrow().sections

        assertEquals(listOf("Transcluded", "Raw HTML heading"), sections.map { it.title })
        assertEquals(listOf(null, null), sections.map { it.index })
    }

    @Test
    fun `handleGetPageSections fails with the message reported by the API`() = runTest {
        val api = FakeMediaWikiApi(
            """{"error":{"code":"missingtitle","info":"The page you specified doesn't exist.","*":"See api.php"}}"""
        )

        val result = api.client.handleGetPageSections("Nope")

        assertEquals("The page you specified doesn't exist.", result.exceptionOrNull()?.message)
    }

    @Test
    fun `handleGetPageContent requests only the given section and follows redirects`() = runTest {
        val api = FakeMediaWikiApi(PAGE_CONTENT)

        api.client.handleGetPageContent("Salmon", section = 0).getOrThrow()

        assertEquals("0", api.requests.single()["section"])
        assertEquals("true", api.requests.single()["redirects"])
    }

    @Test
    fun `handleGetPageContent requests the whole page when no section is given`() = runTest {
        val api = FakeMediaWikiApi(PAGE_CONTENT)

        api.client.handleGetPageContent("Salmon").getOrThrow()

        assertFalse(api.requests.single().contains("section"))
    }

    @Test
    fun `handleGetPageContent fails with the message reported by the API`() = runTest {
        val api = FakeMediaWikiApi(
            """{"error":{"code":"nosuchsection","info":"There is no section 99 in Salmon.","*":"See api.php"}}"""
        )

        val result = api.client.handleGetPageContent("Salmon", section = 99)

        assertEquals("There is no section 99 in Salmon.", result.exceptionOrNull()?.message)
    }

    private companion object {
        const val PAGE_CONTENT =
            """{"parse":{"title":"Salmon","pageid":2472,"redirects":[],"text":{"*":"<p>A fish.</p>"}}}"""
    }
}
