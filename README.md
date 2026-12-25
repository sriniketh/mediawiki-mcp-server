[![build](https://github.com/sriniketh/mediawiki-mcp-server/actions/workflows/build.yml/badge.svg)](https://github.com/sriniketh/mediawiki-mcp-server/actions/workflows/build.yml)

# MediaWiki MCP Server

A MediaWiki [MCP](https://modelcontextprotocol.io/docs/getting-started/intro) server written in Kotlin. Provides access
to content on MediaWiki-based websites through MCP and helps ground answers.

Uses the official [Kotlin MCP SDK](https://github.com/modelcontextprotocol/kotlin-sdk) for the server
and [ktor](https://ktor.io/)
client for HTTP requests.

## Tools available

| Tool | What it does | Arguments |
|---|---|---|
| `search_wiki` | Search the text of the wiki's pages | `query`, `limit` (default 5) |
| `find_page_titles` | Find exact page titles from the beginning of a title | `query`, `limit` (default 10) |
| `get_page_summary` | Get the introduction of a page | `page_title` |
| `get_page_sections` | List the sections of a page | `page_title` |
| `get_page_content` | Get the text of a page, or of one section of it | `page_title`, `section` (optional) |
| `get_page_links` | List the articles that a page links to | `page_title`, `limit` (default 50), `cursor` (optional) |
| `get_page_backlinks` | List the articles that link to a page | `page_title`, `limit` (default 50), `cursor` (optional) |
| `get_page_categories` | List the categories of a page | `page_title` |
| `get_category_members` | List the pages, subcategories and files in a category | `category`, `limit` (default 50), `cursor` (optional) |

- **Titles:** the page tools need the exact title of a page. Use `find_page_titles` or `search_wiki` to get it. Redirects
  are followed.
- **Long pages:** call `get_page_sections`, then pass a section's `index` to `get_page_content` as `section`. Section `0`
  is the text before the first heading.
- **Long lists:** when there are more results, the response has a `next_cursor`. Pass it as `cursor` in the next call.

## Build Steps

### Environment Variables

- `WIKI_NAME`: Display name for the wiki used in tools (e.g., "Wikipedia", "Wikibooks")
- `WIKI_API_URL`: Full URL to the MediaWiki API endpoint (e.g., "https://en.wikipedia.org/w/api.php")

### Build

```bash
docker build -t mediawiki-mcp-server .
```

### Running with application

```bash
docker run -i -e WIKI_NAME="Wikipedia" -e WIKI_API_URL="https://en.wikipedia.org/w/api.php" mediawiki-mcp-server
```

### Example MCP Configuration

The following can be added to your Claude/LM Studio MCP configuration in order to spin up the containers:

```json
{
  "mcpServers": {
    "wikipedia-mediawiki": {
      "command": "docker",
      "args": [
        "run",
        "--name",
        "wikipedia-mcp",
        "--rm",
        "-i",
        "-e",
        "WIKI_NAME=Wikipedia",
        "-e",
        "WIKI_API_URL=https://en.wikipedia.org/w/api.php",
        "mediawiki-mcp-server"
      ]
    },
    "mario-mediawiki": {
      "command": "docker",
      "args": [
        "run",
        "--name",
        "mario-wiki-mcp",
        "--rm",
        "-i",
        "-e",
        "WIKI_NAME=Mario Wiki",
        "-e",
        "WIKI_API_URL=https://www.mariowiki.com/api.php",
        "mediawiki-mcp-server"
      ]
    }
  }
}
```

Some wikis block automated clients. If every call fails with `403 Forbidden`, the wiki is refusing the server's requests.

## Logging

The server uses Logback for logging with the following configuration:

- **Console output**: Logs are written to stderr for MCP compatibility
- **File logging**: Logs are saved to `logs/mediawiki-mcp-server.log` inside the container with rotation and retention
  policies

## License

```
   Copyright 2025 Sriniketh Ramachandran

   Licensed under the Apache License, Version 2.0 (the "License");
   you may not use this file except in compliance with the License.
   You may obtain a copy of the License at

       http://www.apache.org/licenses/LICENSE-2.0

   Unless required by applicable law or agreed to in writing, software
   distributed under the License is distributed on an "AS IS" BASIS,
   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
   See the License for the specific language governing permissions and
   limitations under the License.
```
