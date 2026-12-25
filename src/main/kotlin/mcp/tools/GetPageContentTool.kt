package com.sriniketh.mcp.tools

import com.sriniketh.utils.EnvConfigProvider
import com.sriniketh.utils.EnvConfigProviderImpl
import io.modelcontextprotocol.kotlin.sdk.types.Tool
import io.modelcontextprotocol.kotlin.sdk.types.ToolSchema
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class GetPageContentTool(
    private val envConfigProvider: EnvConfigProvider = EnvConfigProviderImpl()
) : MediaWikiTool {

    override fun createTool(): Tool = Tool(
        name = "get_page_content",
        title = "Get Wiki Page Content",
        description = "Get the content of a specific ${envConfigProvider.wikiName()} page, or of a single section of it",
        inputSchema = ToolSchema(
            properties = buildJsonObject {
                put("page_title", buildJsonObject {
                    put("type", "string")
                    put("description", "The exact title of the ${envConfigProvider.wikiName()} page to retrieve")
                })
                put("section", buildJsonObject {
                    put("type", "integer")
                    put("minimum", 0)
                    put(
                        "description",
                        "Index of the section to return, from get_page_sections. Includes its subsections. " +
                            "0 is the lead before the first heading. Omit for the full page"
                    )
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
                put("content", buildJsonObject {
                    put("type", "string")
                    put("description", "The text content of the page or section (HTML stripped)")
                })
                put("url", buildJsonObject {
                    put("type", "string")
                    put("format", "uri")
                    put("description", "Direct URL to the ${envConfigProvider.wikiName()} page. Absent when it couldn't be looked up")
                })
                put("word_count", buildJsonObject {
                    put("type", "integer")
                    put("description", "Number of words in the content")
                })
            },
            required = listOf("title", "content", "word_count")
        ),
        annotations = null
    )
}
