package com.sriniketh.mcp.tools

import com.sriniketh.utils.EnvConfigProvider
import com.sriniketh.utils.EnvConfigProviderImpl
import io.modelcontextprotocol.kotlin.sdk.types.Tool
import io.modelcontextprotocol.kotlin.sdk.types.ToolSchema
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class FindPageTitlesTool(
    private val envConfigProvider: EnvConfigProvider = EnvConfigProviderImpl()
) : MediaWikiTool {

    override fun createTool(): Tool = Tool(
        name = "find_page_titles",
        title = "Find Wiki Page Titles",
        description = "Find ${envConfigProvider.wikiName()} pages whose title starts with the given text. " +
            "Use it to get the exact title that the page tools need. To search page text, use search_wiki",
        inputSchema = ToolSchema(
            properties = buildJsonObject {
                put("query", buildJsonObject {
                    put("type", "string")
                    put("description", "Beginning of a page title. Case matters on some wikis")
                })
                put("limit", buildJsonObject {
                    put("type", "integer")
                    put("description", "Maximum number of titles to return (default: 10)")
                    put("default", 10)
                    put("minimum", 1)
                    put("maximum", 500)
                })
            },
            required = listOf("query")
        ),
        outputSchema = ToolSchema(
            properties = buildJsonObject {
                put("results", buildJsonObject {
                    put("type", "array")
                    put("description", "Matching pages, best match first. Redirects are replaced by their target")
                    put("items", buildJsonObject {
                        put("type", "object")
                        put("properties", buildJsonObject {
                            put("title", buildJsonObject {
                                put("type", "string")
                                put("description", "Exact title of the page")
                            })
                            put("url", buildJsonObject {
                                put("type", "string")
                                put("format", "uri")
                                put("description", "Direct URL to the page")
                            })
                        })
                        put("required", buildJsonArray {
                            add("title")
                            add("url")
                        })
                    })
                })
            },
            required = listOf("results")
        ),
        annotations = null
    )
}
