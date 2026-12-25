package com.sriniketh.mcp.tools

import com.sriniketh.utils.EnvConfigProvider
import com.sriniketh.utils.EnvConfigProviderImpl
import io.modelcontextprotocol.kotlin.sdk.types.Tool
import io.modelcontextprotocol.kotlin.sdk.types.ToolSchema
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class GetPageSectionsTool(
    private val envConfigProvider: EnvConfigProvider = EnvConfigProviderImpl()
) : MediaWikiTool {

    override fun createTool(): Tool = Tool(
        name = "get_page_sections",
        title = "Get Wiki Page Sections",
        description = "List the sections (table of contents) of a specific ${envConfigProvider.wikiName()} page. " +
            "Pass a section's index to get_page_content to read only that section of a long page",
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
                put("sections", buildJsonObject {
                    put("type", "array")
                    put("description", "Sections in page order. Empty when the page has no headings")
                    put("items", buildJsonObject {
                        put("type", "object")
                        put("properties", buildJsonObject {
                            put("index", buildJsonObject {
                                put("type", "integer")
                                put(
                                    "description",
                                    "Value to pass as section to get_page_content. " +
                                        "Absent when the section can't be fetched on its own"
                                )
                            })
                            put("number", buildJsonObject {
                                put("type", "string")
                                put("description", "Position in the table of contents, e.g. 2.1")
                            })
                            put("title", buildJsonObject {
                                put("type", "string")
                                put("description", "Section heading")
                            })
                            put("level", buildJsonObject {
                                put("type", "integer")
                                put("description", "Heading level, from 1 to 6")
                            })
                        })
                        put("required", buildJsonArray {
                            add("number")
                            add("title")
                            add("level")
                        })
                    })
                })
            },
            required = listOf("title", "sections")
        ),
        annotations = null
    )
}
