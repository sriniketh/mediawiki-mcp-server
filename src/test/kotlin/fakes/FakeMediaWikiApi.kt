package fakes

import com.sriniketh.client.MediaWikiClientImpl
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.Parameters
import io.ktor.http.headersOf

/** Serves canned MediaWiki API responses in order and records the query parameters of each request. */
class FakeMediaWikiApi(vararg responses: String) {

    private val remainingResponses = ArrayDeque(responses.toList())
    val requests = mutableListOf<Parameters>()

    val client = MediaWikiClientImpl(
        engine = MockEngine { request ->
            requests += request.url.parameters
            respond(
                content = remainingResponses.removeFirst(),
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            )
        },
        envConfigProvider = FakeEnvConfigProvider(),
        buildConfigProvider = FakeBuildConfigProvider()
    )
}
