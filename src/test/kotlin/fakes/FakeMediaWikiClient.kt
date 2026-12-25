package fakes

import com.sriniketh.client.MediaWikiClient
import com.sriniketh.model.PageContent
import com.sriniketh.model.PageSections
import com.sriniketh.model.WikiPage

class FakeMediaWikiClient : MediaWikiClient {

    private var searchResult: Result<List<WikiPage>>? = null
    private var pageContentResult: Result<PageContent>? = null
    private var pageSectionsResult: Result<PageSections>? = null

    var requestedSection: Int? = null
        private set

    fun setSearchResults(result: Result<List<WikiPage>>) {
        searchResult = result
    }

    fun setPageContentResult(result: Result<PageContent>) {
        pageContentResult = result
    }

    fun setPageSectionsResult(result: Result<PageSections>) {
        pageSectionsResult = result
    }

    override suspend fun handleSearch(query: String, limit: Int): Result<List<WikiPage>> {
        return searchResult ?: Result.success(
            listOf(
                WikiPage(title = "Default Test Page", snippet = "Default test snippet")
            )
        )
    }

    override suspend fun handleGetPageContent(pageTitle: String, section: Int?): Result<PageContent> {
        requestedSection = section
        return pageContentResult ?: Result.success(
            PageContent(
                title = pageTitle,
                text = mapOf("*" to "Default fake content for $pageTitle.")
            )
        )
    }

    override suspend fun handleGetPageSections(pageTitle: String): Result<PageSections> {
        return pageSectionsResult ?: Result.success(PageSections(title = pageTitle, sections = emptyList()))
    }
}
