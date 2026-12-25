package client

import com.sriniketh.model.PageTitle
import fakes.FakeMediaWikiApi
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class FindPageTitlesClientTest {

    @Test
    fun `handleFindPageTitles pairs each title with its URL`() = runTest {
        val api = FakeMediaWikiApi(
            """
            ["albert ein",["Albert Einstein","Albert Einstein College of Medicine"],["",""],
             ["https://en.wikipedia.org/wiki/Albert_Einstein",
              "https://en.wikipedia.org/wiki/Albert_Einstein_College_of_Medicine"]]
            """
        )

        val result = api.client.handleFindPageTitles("albert ein", 2).getOrThrow()

        assertEquals(
            listOf(
                PageTitle("Albert Einstein", "https://en.wikipedia.org/wiki/Albert_Einstein"),
                PageTitle(
                    "Albert Einstein College of Medicine",
                    "https://en.wikipedia.org/wiki/Albert_Einstein_College_of_Medicine"
                )
            ),
            result
        )
        val request = api.requests.single()
        assertEquals("opensearch", request["action"])
        assertEquals("albert ein", request["search"])
        assertEquals("2", request["limit"])
        assertEquals("resolve", request["redirects"])
    }

    @Test
    fun `handleFindPageTitles returns an empty list when nothing matches`() = runTest {
        val api = FakeMediaWikiApi("""["zzzz",[],[],[]]""")

        assertEquals(emptyList(), api.client.handleFindPageTitles("zzzz", 5).getOrThrow())
    }

    @Test
    fun `handleFindPageTitles fails with the message reported by the API`() = runTest {
        val api = FakeMediaWikiApi(
            """{"error":{"code":"missingparam","info":"The \"search\" parameter must be set.","*":"See api.php"}}"""
        )

        val result = api.client.handleFindPageTitles("", 5)

        assertEquals("The \"search\" parameter must be set.", result.exceptionOrNull()?.message)
    }
}
