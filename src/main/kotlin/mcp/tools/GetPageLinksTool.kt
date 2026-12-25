package com.sriniketh.mcp.tools

import com.sriniketh.utils.EnvConfigProvider
import com.sriniketh.utils.EnvConfigProviderImpl
import io.modelcontextprotocol.kotlin.sdk.types.Tool
import io.modelcontextprotocol.kotlin.sdk.types.ToolSchema
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class GetPageLinksTool(
    private val envConfigProvider: EnvConfigProvider = EnvConfigProviderImpl()
) : MediaWikiTool {

    override fun createTool(): Tool = Tool(
        name = "get_page_links",
        title = "Get Wiki Page Links",
        description = "List the ${envConfigProvider.wikiName()} articles that a specific page links to",
        inputSchema = ToolSchema(
            properties = buildJsonObject {
                put("page_title", buildJsonObject {
                    put("type", "string")
                    put("description", "The exact title of the ${envConfigProvider.wikiName()} page")
                })
                put("limit", buildJsonObject {
                    put("type", "integer")
                    put("description", "Maximum number of links to return (default: 50)")
                    put("default", 50)
                    put("minimum", 1)
                    put("maximum", 500)
                })
                put("cursor", buildJsonObject {
                    put("type", "string")
                    put("description", "next_cursor from the previous call with the same page, to get more links")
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
                put("links", buildJsonObject {
                    put("type", "array")
                    put("description", "Titles of the linked articles, sorted with uppercase before lowercase. Some may not exist yet")
                    put("items", buildJsonObject {
                        put("type", "string")
                    })
                })
                put("next_cursor", buildJsonObject {
                    put("type", "string")
                    put("description", "Pass as cursor to get more links. Absent when there are no more")
                })
            },
            required = listOf("title", "links")
        ),
        annotations = null
    )
}
