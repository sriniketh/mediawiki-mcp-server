package fakes

import com.sriniketh.client.MediaWikiClient
import com.sriniketh.model.CategoryMembers
import com.sriniketh.model.PageBacklinks
import com.sriniketh.model.PageCategories
import com.sriniketh.model.PageContent
import com.sriniketh.model.PageLinks
import com.sriniketh.model.PageSections
import com.sriniketh.model.PageSummary
import com.sriniketh.model.PageTitle
import com.sriniketh.model.WikiPage

class FakeMediaWikiClient : MediaWikiClient {

    private var searchResult: Result<List<WikiPage>>? = null
    private var pageContentResult: Result<PageContent>? = null
    private var pageUrlResult: Result<String>? = null
    private var pageSectionsResult: Result<PageSections>? = null
    private var pageSummaryResult: Result<PageSummary>? = null
    private var pageTitlesResult: Result<List<PageTitle>>? = null
    private var categoryMembersResult: Result<CategoryMembers>? = null
    private var pageCategoriesResult: Result<PageCategories>? = null
    private var pageLinksResult: Result<PageLinks>? = null
    private var pageBacklinksResult: Result<PageBacklinks>? = null

    var requestedSection: Int? = null
        private set
    var requestedUrlTitle: String? = null
        private set
    var requestedQuery: String? = null
        private set
    var requestedCategory: String? = null
        private set
    var requestedPageTitle: String? = null
        private set
    var requestedLimit: Int? = null
        private set
    var requestedCursor: String? = null
        private set

    fun setSearchResults(result: Result<List<WikiPage>>) {
        searchResult = result
    }

    fun setPageContentResult(result: Result<PageContent>) {
        pageContentResult = result
    }

    fun setPageUrlResult(result: Result<String>) {
        pageUrlResult = result
    }

    fun setPageSectionsResult(result: Result<PageSections>) {
        pageSectionsResult = result
    }

    fun setPageSummaryResult(result: Result<PageSummary>) {
        pageSummaryResult = result
    }

    fun setPageTitlesResult(result: Result<List<PageTitle>>) {
        pageTitlesResult = result
    }

    fun setCategoryMembersResult(result: Result<CategoryMembers>) {
        categoryMembersResult = result
    }

    fun setPageCategoriesResult(result: Result<PageCategories>) {
        pageCategoriesResult = result
    }

    fun setPageLinksResult(result: Result<PageLinks>) {
        pageLinksResult = result
    }

    fun setPageBacklinksResult(result: Result<PageBacklinks>) {
        pageBacklinksResult = result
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

    override suspend fun handleGetPageUrl(pageTitle: String): Result<String> {
        requestedUrlTitle = pageTitle
        return pageUrlResult ?: Result.success("https://testwiki.org/$pageTitle")
    }

    override suspend fun handleGetPageSections(pageTitle: String): Result<PageSections> {
        return pageSectionsResult ?: Result.success(PageSections(title = pageTitle, sections = emptyList()))
    }

    override suspend fun handleGetPageSummary(pageTitle: String): Result<PageSummary> {
        return pageSummaryResult ?: Result.success(PageSummary(title = pageTitle, summary = "Default summary."))
    }

    override suspend fun handleFindPageTitles(query: String, limit: Int): Result<List<PageTitle>> {
        requestedQuery = query
        requestedLimit = limit
        return pageTitlesResult ?: Result.success(emptyList())
    }

    override suspend fun handleGetCategoryMembers(
        category: String,
        limit: Int,
        cursor: String?
    ): Result<CategoryMembers> {
        requestedCategory = category
        requestedLimit = limit
        requestedCursor = cursor
        return categoryMembersResult ?: Result.success(CategoryMembers(members = emptyList()))
    }

    override suspend fun handleGetPageCategories(pageTitle: String): Result<PageCategories> {
        requestedPageTitle = pageTitle
        return pageCategoriesResult ?: Result.success(PageCategories(title = pageTitle, categories = emptyList()))
    }

    override suspend fun handleGetPageLinks(pageTitle: String, limit: Int, cursor: String?): Result<PageLinks> {
        requestedPageTitle = pageTitle
        requestedLimit = limit
        requestedCursor = cursor
        return pageLinksResult ?: Result.success(PageLinks(title = pageTitle, links = emptyList()))
    }

    override suspend fun handleGetPageBacklinks(
        pageTitle: String,
        limit: Int,
        cursor: String?
    ): Result<PageBacklinks> {
        requestedPageTitle = pageTitle
        requestedLimit = limit
        requestedCursor = cursor
        return pageBacklinksResult ?: Result.success(PageBacklinks(title = pageTitle, backlinks = emptyList()))
    }
}
