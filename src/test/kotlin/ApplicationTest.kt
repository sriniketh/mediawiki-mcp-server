import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ApplicationTest {

    private val workingDirectory: File = Files.createTempDirectory("mediawiki-mcp-server").toFile()

    @AfterTest
    fun deleteWorkingDirectory() {
        workingDirectory.deleteRecursively()
    }

    @Test
    fun `server writes only MCP messages to stdout`() {
        assertStdoutHasOnlyTheInitializeResponse()
    }

    @Test
    fun `server writes only MCP messages to stdout when the log file can't be created`() {
        workingDirectory.resolve("logs").writeText("A file where the log directory should be")

        assertStdoutHasOnlyTheInitializeResponse()
    }

    private fun assertStdoutHasOnlyTheInitializeResponse() {
        val stderr = workingDirectory.resolve("stderr.txt")
        val process = ProcessBuilder(
            "${System.getProperty("java.home")}/bin/java",
            "-cp", System.getProperty("java.class.path"),
            "com.sriniketh.ApplicationKt"
        )
            .directory(workingDirectory)
            .redirectError(stderr)
            .apply {
                environment()["WIKI_NAME"] = "TestWiki"
                environment()["WIKI_API_URL"] = "https://testwiki.org/api.php"
                environment().remove("KOTLIN_LOGGING_STARTUP_MESSAGE") // Would hide the message this test looks for.
            }
            .start()

        try {
            val stdin = process.outputWriter()
            val stdout = process.inputReader()
            stdin.write(INITIALIZE_REQUEST)
            stdin.newLine()
            stdin.flush()
            // A blocked read can't be interrupted, so wait for it from here to always reach the cleanup below.
            val firstLine = CompletableFuture.supplyAsync { stdout.readLine() }.get(20, TimeUnit.SECONDS)
            stdin.close()

            assertNotNull(firstLine, "Server exited without a response. stderr:\n${stderr.readText()}")
            val response = runCatching { Json.parseToJsonElement(firstLine).jsonObject }.getOrNull()
            assertNotNull(response, "Not an MCP message: $firstLine")
            assertEquals(1, response["id"]?.jsonPrimitive?.int)
            assertTrue("result" in response, "Unexpected response: $firstLine")

            assertTrue(process.waitFor(20, TimeUnit.SECONDS), "Server did not exit after stdin closed")
            assertEquals(emptyList(), stdout.readLines())
        } finally {
            process.destroyForcibly()
        }
    }

    private companion object {
        const val INITIALIZE_REQUEST =
            """{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-06-18",""" +
                """"capabilities":{},"clientInfo":{"name":"test","version":"1.0.0"}}}"""
    }
}
