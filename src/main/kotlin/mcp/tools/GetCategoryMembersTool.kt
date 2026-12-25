package com.sriniketh.mcp.tools

import com.sriniketh.utils.EnvConfigProvider
import com.sriniketh.utils.EnvConfigProviderImpl
import io.modelcontextprotocol.kotlin.sdk.types.Tool
import io.modelcontextprotocol.kotlin.sdk.types.ToolSchema
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class GetCategoryMembersTool(
    private val envConfigProvider: EnvConfigProvider = EnvConfigProviderImpl()
) : MediaWikiTool {

    override fun createTool(): Tool = Tool(
        name = "get_category_members",
        title = "Get Wiki Category Members",
        description = "List the pages, subcategories and files directly in a ${envConfigProvider.wikiName()} " +
            "category. Pages in its subcategories are not included",
        inputSchema = ToolSchema(
            properties = buildJsonObject {
                put("category", buildJsonObject {
                    put("type", "string")
                    put("description", "Category name, with or without the \"Category:\" prefix")
                })
                put("limit", buildJsonObject {
                    put("type", "integer")
                    put("description", "Maximum number of members to return (default: 50)")
                    put("default", 50)
                    put("minimum", 1)
                    put("maximum", 500)
                })
                put("cursor", buildJsonObject {
                    put("type", "string")
                    put("description", "next_cursor from the previous call with the same category, to get more members")
                })
            },
            required = listOf("category")
        ),
        outputSchema = ToolSchema(
            properties = buildJsonObject {
                put("members", buildJsonObject {
                    put("type", "array")
                    put("description", "Members of the category. Empty when the category has none or doesn't exist")
                    put("items", buildJsonObject {
                        put("type", "object")
                        put("properties", buildJsonObject {
                            put("title", buildJsonObject {
                                put("type", "string")
                                put("description", "Exact title of the member")
                            })
                            put("type", buildJsonObject {
                                put("type", "string")
                                put("enum", buildJsonArray {
                                    add("page")
                                    add("subcat")
                                    add("file")
                                })
                                put("description", "Kind of member. Pass a subcat's title to this tool to list it")
                            })
                        })
                        put("required", buildJsonArray {
                            add("title")
                            add("type")
                        })
                    })
                })
                put("next_cursor", buildJsonObject {
                    put("type", "string")
                    put("description", "Pass as cursor to get more members. Absent when there are no more")
                })
            },
            required = listOf("members")
        ),
        annotations = null
    )
}
