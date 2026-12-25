package com.sriniketh.mcp.tools

import com.sriniketh.utils.EnvConfigProvider
import com.sriniketh.utils.EnvConfigProviderImpl
import io.modelcontextprotocol.kotlin.sdk.types.Tool
import io.modelcontextprotocol.kotlin.sdk.types.ToolSchema
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class GetPageCategoriesTool(
    private val envConfigProvider: EnvConfigProvider = EnvConfigProviderImpl()
) : MediaWikiTool {

    override fun createTool(): Tool = Tool(
        name = "get_page_categories",
        title = "Get Wiki Page Categories",
        description = "List the categories of a specific ${envConfigProvider.wikiName()} page. " +
            "Pass one to get_category_members to find similar pages",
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
                put("categories", buildJsonObject {
                    put("type", "array")
                    put("description", "Category titles. Hidden maintenance categories are left out")
                    put("items", buildJsonObject {
                        put("type", "string")
                    })
                })
            },
            required = listOf("title", "categories")
        ),
        annotations = null
    )
}
