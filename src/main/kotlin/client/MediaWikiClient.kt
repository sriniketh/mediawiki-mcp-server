package com.sriniketh.client

import com.sriniketh.model.CategoryMembers
import com.sriniketh.model.CategoryMembersResult
import com.sriniketh.model.GetPageContentParsedResult
import com.sriniketh.model.GetPageSectionsParsedResult
import com.sriniketh.model.PageBacklinks
import com.sriniketh.model.PageCategories
import com.sriniketh.model.PageContent
import com.sriniketh.model.PageLinks
import com.sriniketh.model.PageSection
import com.sriniketh.model.PageSections
import com.sriniketh.model.PageSummary
import com.sriniketh.model.PageTitle
import com.sriniketh.model.QueryPage
import com.sriniketh.model.QueryPagesResult
import com.sriniketh.model.SearchWikiResult
import com.sriniketh.model.WikiPage
import com.sriniketh.utils.BuildConfigProvider
import com.sriniketh.utils.BuildConfigProviderImpl
import com.sriniketh.utils.EnvConfigProvider
import com.sriniketh.utils.EnvConfigProviderImpl
import com.sriniketh.utils.cleanHtmlContent
import com.sriniketh.utils.cleanIntroduction
import io.github.oshai.kotlinlogging.KotlinLogging
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.headers
import io.ktor.client.request.parameter
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

interface MediaWikiClient {
    suspend fun handleSearch(query: String, limit: Int): Result<List<WikiPage>>
    suspend fun handleGetPageContent(pageTitle: String, section: Int? = null): Result<PageContent>
    suspend fun handleGetPageUrl(pageTitle: String): Result<String>
    suspend fun handleGetPageSections(pageTitle: String): Result<PageSections>
    suspend fun handleGetPageSummary(pageTitle: String): Result<PageSummary>
    suspend fun handleFindPageTitles(query: String, limit: Int): Result<List<PageTitle>>
    suspend fun handleGetCategoryMembers(category: String, limit: Int, cursor: String?): Result<CategoryMembers>
    suspend fun handleGetPageCategories(pageTitle: String): Result<PageCategories>
    suspend fun handleGetPageLinks(pageTitle: String, limit: Int, cursor: String?): Result<PageLinks>
    suspend fun handleGetPageBacklinks(pageTitle: String, limit: Int, cursor: String?): Result<PageBacklinks>
}

class MediaWikiClientImpl(
    engine: HttpClientEngine = CIO.create(),
    envConfigProvider: EnvConfigProvider = EnvConfigProviderImpl(),
    buildConfigProvider: BuildConfigProvider = BuildConfigProviderImpl()
) : MediaWikiClient {

    private val wikiName: String = envConfigProvider.wikiName()
    private val wikiBaseUrl: String = envConfigProvider.apiUrl()
    private val appVersion: String = buildConfigProvider.appVersion()

    companion object {
        private val logger = KotlinLogging.logger {}
    }

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
    }

    private val client: HttpClient = HttpClient(engine) {
        defaultRequest {
            url(wikiBaseUrl)
            headers {
                append("User-Agent", "$wikiName MCP/$appVersion")
                append("Accept", "application/json")
            }
            contentType(ContentType.Application.Json)
        }
        install(ContentNegotiation) {
            json(json)
        }
        install(Logging) {
            level = LogLevel.INFO
        }
    }

    override suspend fun handleSearch(query: String, limit: Int): Result<List<WikiPage>> {
        logger.info { "Starting search for query: '$query' with limit: $limit" }
        return runCatching {
            fetch<SearchWikiResult> {
                parameter("action", "query")
                parameter("list", "search")
                parameter("srsearch", query)
                parameter("srlimit", limit.toString())
                parameter("srwhat", "text")
                parameter("srprop", "snippet|wordcount|sectiontitle|categorysnippet")
            }
        }.map { response ->
            logger.info { "Search returned ${response.query.search.size} results for query: '$query'" }
            response.query.search
        }.onFailure { error ->
            logger.error(error) { "Search failed for query: '$query', error: ${error.message}" }
        }
    }

    override suspend fun handleGetPageContent(pageTitle: String, section: Int?): Result<PageContent> {
        logger.info { "Fetching content for page title: '$pageTitle', section: $section" }
        return runCatching {
            fetch<GetPageContentParsedResult> {
                parameter("action", "parse")
                parameter("page", pageTitle)
                parameter("prop", "text")
                parameter("section", section)
                parameter("redirects", true)
                parameter("disablelimitreport", true)
                parameter("disableeditsection", true)
            }
        }.map { response ->
            logger.info { "Successfully fetched content for page title: '$pageTitle'" }
            response.parse
        }.onFailure { error ->
            logger.error(error) { "Failed to fetch content for page title: '$pageTitle', error: ${error.message}" }
        }
    }

    override suspend fun handleGetPageUrl(pageTitle: String): Result<String> {
        logger.info { "Fetching URL for page title: '$pageTitle'" }
        return runCatching {
            val page = fetchPage(pageTitle) {
                parameter("prop", "info")
                parameter("inprop", "url")
            }
            checkNotNull(page.canonicalUrl) { "The wiki returned no URL for the page '${page.title}'." }
        }.onFailure { error ->
            logger.error(error) { "Failed to fetch URL for page title: '$pageTitle', error: ${error.message}" }
        }
    }

    override suspend fun handleGetPageSections(pageTitle: String): Result<PageSections> {
        logger.info { "Fetching sections for page title: '$pageTitle'" }
        return runCatching {
            fetch<GetPageSectionsParsedResult> {
                parameter("action", "parse")
                parameter("page", pageTitle)
                // Deprecated in favour of tocdata, which older wikis don't have.
                parameter("prop", "sections")
                parameter("redirects", true)
            }
        }.map { response ->
            logger.info { "Fetched ${response.parse.sections.size} sections for page title: '$pageTitle'" }
            PageSections(
                title = response.parse.title,
                sections = response.parse.sections.map { section ->
                    PageSection(
                        // Transcluded sections have an index like "T-1", and raw HTML headings have an empty one.
                        index = section.index.toIntOrNull(),
                        number = section.number,
                        title = section.line.cleanHtmlContent(),
                        level = section.level
                    )
                }
            )
        }.onFailure { error ->
            logger.error(error) { "Failed to fetch sections for page title: '$pageTitle', error: ${error.message}" }
        }
    }

    override suspend fun handleGetPageSummary(pageTitle: String): Result<PageSummary> {
        logger.info { "Fetching summary for page title: '$pageTitle'" }
        return runCatching {
            val page = fetchPage(pageTitle) {
                parameter("prop", "extracts")
                parameter("exintro", true)
                parameter("explaintext", true)
            }
            // Extracts come from an extension that not every wiki has. They leave out some page layouts, and on some
            // wikis lists too, so a disambiguation page is cut off at "Mario can refer to one of the following:".
            val summary = page.extract?.trim()?.takeUnless { it.isEmpty() || it.endsWith(":") }
                ?: handleGetPageContent(page.title, section = 0).getOrThrow().text["*"].orEmpty().cleanIntroduction()
            PageSummary(title = page.title, summary = summary)
        }.onSuccess {
            logger.info { "Successfully fetched summary for page title: '$pageTitle'" }
        }.onFailure { error ->
            logger.error(error) { "Failed to fetch summary for page title: '$pageTitle', error: ${error.message}" }
        }
    }

    override suspend fun handleFindPageTitles(query: String, limit: Int): Result<List<PageTitle>> {
        logger.info { "Finding page titles for query: '$query' with limit: $limit" }
        return runCatching {
            // The response is an array: [query, titles, descriptions, urls]
            val response = fetch<JsonArray> {
                parameter("action", "opensearch")
                parameter("search", query)
                parameter("limit", limit)
                parameter("redirects", "resolve")
            }
            response[1].jsonArray.zip(response[3].jsonArray) { title, url ->
                PageTitle(title = title.jsonPrimitive.content, url = url.jsonPrimitive.content)
            }
        }.onSuccess { titles ->
            logger.info { "Found ${titles.size} page titles for query: '$query'" }
        }.onFailure { error ->
            logger.error(error) { "Failed to find page titles for query: '$query', error: ${error.message}" }
        }
    }

    override suspend fun handleGetCategoryMembers(
        category: String,
        limit: Int,
        cursor: String?
    ): Result<CategoryMembers> {
        logger.info { "Fetching members of category: '$category' with limit: $limit" }
        return runCatching {
            val prefixedCategory = "Category:$category"
            val response = if (':' !in category) {
                fetchCategoryMembers(prefixedCategory, limit, cursor)
            } else {
                // Only the wiki knows whether the text before the colon is its (localized) category namespace.
                try {
                    fetchCategoryMembers(category, limit, cursor)
                } catch (error: MediaWikiApiException) {
                    // "invalidtitle" means that the text before the colon is a prefix for another wiki.
                    if (error.code !in setOf("invalidcategory", "invalidtitle")) throw error
                    fetchCategoryMembers(prefixedCategory, limit, cursor)
                }
            }
            CategoryMembers(
                members = response.query.categoryMembers,
                nextCursor = response.continuation?.cmcontinue
            )
        }.onSuccess { result ->
            logger.info { "Fetched ${result.members.size} members of category: '$category'" }
        }.onFailure { error ->
            logger.error(error) { "Failed to fetch members of category: '$category', error: ${error.message}" }
        }
    }

    override suspend fun handleGetPageCategories(pageTitle: String): Result<PageCategories> {
        logger.info { "Fetching categories for page title: '$pageTitle'" }
        return runCatching {
            val page = fetchPage(pageTitle) {
                parameter("prop", "categories")
                parameter("clshow", "!hidden")
                parameter("cllimit", "max")
            }
            PageCategories(title = page.title, categories = page.categories.map { it.title })
        }.onSuccess { result ->
            logger.info { "Fetched ${result.categories.size} categories for page title: '$pageTitle'" }
        }.onFailure { error ->
            logger.error(error) { "Failed to fetch categories for page title: '$pageTitle', error: ${error.message}" }
        }
    }

    override suspend fun handleGetPageLinks(pageTitle: String, limit: Int, cursor: String?): Result<PageLinks> {
        logger.info { "Fetching links for page title: '$pageTitle' with limit: $limit" }
        return runCatching {
            val response = fetchPages(pageTitle) {
                parameter("prop", "links")
                parameter("plnamespace", 0)
                parameter("pllimit", limit)
                parameter("plcontinue", cursor)
            }
            val page = response.singlePage(pageTitle)
            PageLinks(
                title = page.title,
                links = page.links.map { it.title },
                nextCursor = response.continuation?.plcontinue
            )
        }.onSuccess { result ->
            logger.info { "Fetched ${result.links.size} links for page title: '$pageTitle'" }
        }.onFailure { error ->
            logger.error(error) { "Failed to fetch links for page title: '$pageTitle', error: ${error.message}" }
        }
    }

    override suspend fun handleGetPageBacklinks(
        pageTitle: String,
        limit: Int,
        cursor: String?
    ): Result<PageBacklinks> {
        logger.info { "Fetching backlinks for page title: '$pageTitle' with limit: $limit" }
        return runCatching {
            val response = fetchPages(pageTitle) {
                parameter("prop", "linkshere")
                parameter("lhprop", "title")
                parameter("lhnamespace", 0)
                parameter("lhshow", "!redirect")
                parameter("lhlimit", limit)
                parameter("lhcontinue", cursor)
            }
            val page = response.singlePage(pageTitle)
            PageBacklinks(
                title = page.title,
                backlinks = page.linksHere.map { it.title },
                nextCursor = response.continuation?.lhcontinue
            )
        }.onSuccess { result ->
            logger.info { "Fetched ${result.backlinks.size} backlinks for page title: '$pageTitle'" }
        }.onFailure { error ->
            logger.error(error) { "Failed to fetch backlinks for page title: '$pageTitle', error: ${error.message}" }
        }
    }

    private suspend fun fetchCategoryMembers(title: String, limit: Int, cursor: String?): CategoryMembersResult =
        fetch {
            parameter("action", "query")
            parameter("list", "categorymembers")
            parameter("cmtitle", title)
            parameter("cmlimit", limit)
            parameter("cmprop", "title|type")
            parameter("cmcontinue", cursor)
            parameter("formatversion", 2)
        }

    private suspend fun fetchPage(pageTitle: String, parameters: HttpRequestBuilder.() -> Unit): QueryPage =
        fetchPages(pageTitle, parameters).singlePage(pageTitle)

    private suspend fun fetchPages(pageTitle: String, parameters: HttpRequestBuilder.() -> Unit): QueryPagesResult =
        fetch {
            parameter("action", "query")
            parameter("titles", pageTitle)
            parameter("redirects", true)
            parameter("formatversion", 2)
            parameters()
        }

    private fun QueryPagesResult.singlePage(pageTitle: String): QueryPage {
        val page = query.pages.singleOrNull() ?: error("'$pageTitle' is not the title of a single page on this wiki.")
        page.invalidReason?.let { error(it) }
        check(!page.missing) { "The page '${page.title}' doesn't exist." }
        return page
    }

    private suspend inline fun <reified T> fetch(crossinline parameters: HttpRequestBuilder.() -> Unit): T {
        val response = client.get {
            parameters()
            parameter("format", "json")
        }.body<JsonElement>()
        (response as? JsonObject)?.get("error")?.jsonObject?.let { error ->
            throw MediaWikiApiException(
                code = error.getValue("code").jsonPrimitive.content,
                info = error.getValue("info").jsonPrimitive.content
            )
        }
        return json.decodeFromJsonElement(response)
    }
}
