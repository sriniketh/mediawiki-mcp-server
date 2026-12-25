package com.sriniketh.mcp.tools

import com.sriniketh.utils.EnvConfigProvider
import com.sriniketh.utils.EnvConfigProviderImpl
import io.modelcontextprotocol.kotlin.sdk.types.Tool
import io.modelcontextprotocol.kotlin.sdk.types.ToolSchema
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class GetPageSummaryTool(
    private val envConfigProvider: EnvConfigProvider = EnvConfigProviderImpl()
) : MediaWikiTool {

    override fun createTool(): Tool = Tool(
        name = "get_page_summary",
        title = "Get Wiki Page Summary",
        description = "Get the introduction of a specific ${envConfigProvider.wikiName()} page. " +
            "Much shorter than get_page_content, so prefer it to check what a page is about",
        inputSchema = ToolSchema(
            properties = buildJsonObject {
                put("page_title", buildJsonObject {
                    put("type", "string")
                    put("description", "The exact title of the ${envConfigProvider.wikiName()} page")
                })
            },
            required = listOf("page_title")
        ),
        outputSchema = ToolSchema(
            properties = buildJsonObject {
                put("title", buildJsonObject {
                    put("type", "string")
                    put("description", "The title of the ${envConfigProvider.wikiName()} page")
                })
                put("summary", buildJsonObject {
                    put("type", "string")
                    put("description", "Text before the first heading. Lists and tables may be left out; " +
                        "get_page_content with section 0 has them. Empty when the page has no introduction")
                })
            },
            required = listOf("title", "summary")
        ),
        annotations = null
    )
}
