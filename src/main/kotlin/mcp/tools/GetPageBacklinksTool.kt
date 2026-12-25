package com.sriniketh.mcp.tools

import com.sriniketh.utils.EnvConfigProvider
import com.sriniketh.utils.EnvConfigProviderImpl
import io.modelcontextprotocol.kotlin.sdk.types.Tool
import io.modelcontextprotocol.kotlin.sdk.types.ToolSchema
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class GetPageBacklinksTool(
    private val envConfigProvider: EnvConfigProvider = EnvConfigProviderImpl()
) : MediaWikiTool {

    override fun createTool(): Tool = Tool(
        name = "get_page_backlinks",
        title = "Get Wiki Page Backlinks",
        description = "List the ${envConfigProvider.wikiName()} articles that link to a specific page. " +
            "Articles that link to it through a redirect are not included",
        inputSchema = ToolSchema(
            properties = buildJsonObject {
                put("page_title", buildJsonObject {
                    put("type", "string")
                    put("description", "The exact title of the ${envConfigProvider.wikiName()} page")
                })
                put("limit", buildJsonObject {
                    put("type", "integer")
                    put("description", "Maximum number of backlinks to return (default: 50)")
                    put("default", 50)
                    put("minimum", 1)
                    put("maximum", 500)
                })
                put("cursor", buildJsonObject {
                    put("type", "string")
                    put("description", "next_cursor from the previous call with the same page, to get more backlinks")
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
                put("backlinks", buildJsonObject {
                    put("type", "array")
                    put("description", "Titles of the articles that link to the page")
                    put("items", buildJsonObject {
                        put("type", "string")
                    })
                })
                put("next_cursor", buildJsonObject {
                    put("type", "string")
                    put("description", "Pass as cursor to get more backlinks. Absent when there are no more")
                })
            },
            required = listOf("title", "backlinks")
        ),
        annotations = null
    )
}
