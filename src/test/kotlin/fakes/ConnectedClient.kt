package fakes

import com.sriniketh.client.MediaWikiClient
import com.sriniketh.mcp.MediaWikiMCPServer
import com.sriniketh.mcp.tools.FindPageTitlesTool
import com.sriniketh.mcp.tools.GetCategoryMembersTool
import com.sriniketh.mcp.tools.GetPageCategoriesTool
import com.sriniketh.mcp.tools.GetPageContentTool
import com.sriniketh.mcp.tools.GetPageLinksTool
import com.sriniketh.mcp.tools.GetPageBacklinksTool
import com.sriniketh.mcp.tools.GetPageSectionsTool
import com.sriniketh.mcp.tools.GetPageSummaryTool
import com.sriniketh.mcp.tools.SearchTool
import io.modelcontextprotocol.kotlin.sdk.client.Client
import io.modelcontextprotocol.kotlin.sdk.types.Implementation

/** Starts a server with the real tool definitions and returns an MCP client connected to it. */
suspend fun connectedClient(wikiClient: MediaWikiClient): Client {
    val envConfigProvider = FakeEnvConfigProvider()
    val (serverTransport, clientTransport) = FakeTransport.createLinkedPair()
    MediaWikiMCPServer(
        wikiClient = wikiClient,
        transport = serverTransport,
        searchTool = SearchTool(envConfigProvider),
        getPageContentTool = GetPageContentTool(envConfigProvider),
        getPageSectionsTool = GetPageSectionsTool(envConfigProvider),
        getPageSummaryTool = GetPageSummaryTool(envConfigProvider),
        findPageTitlesTool = FindPageTitlesTool(envConfigProvider),
        getCategoryMembersTool = GetCategoryMembersTool(envConfigProvider),
        getPageCategoriesTool = GetPageCategoriesTool(envConfigProvider),
        getPageLinksTool = GetPageLinksTool(envConfigProvider),
        getPageBacklinksTool = GetPageBacklinksTool(envConfigProvider),
        envConfigProvider = envConfigProvider,
        buildConfigProvider = FakeBuildConfigProvider()
    ).start()
    return Client(Implementation("Test Client", "1.0.0")).also { it.connect(clientTransport) }
}
