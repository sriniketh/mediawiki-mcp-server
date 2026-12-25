import org.junit.jupiter.api.Timeout
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ApplicationTest {

    @Test
    @Timeout(30, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
    fun `server writes only MCP messages to stdout`() {
        val workingDirectory = Files.createTempDirectory("mediawiki-mcp-server").toFile()
        val process = ProcessBuilder(
            "${System.getProperty("java.home")}/bin/java",
            "-cp", System.getProperty("java.class.path"),
            "com.sriniketh.ApplicationKt"
        )
            .directory(workingDirectory)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .apply {
                environment()["WIKI_NAME"] = "TestWiki"
                environment()["WIKI_API_URL"] = "https://testwiki.org/api.php"
            }
            .start()

        try {
            val stdin = process.outputWriter()
            val stdout = process.inputReader()
            stdin.write(INITIALIZE_REQUEST)
            stdin.newLine()
            stdin.flush()
            val firstLine = stdout.readLine()
            stdin.close()

            assertTrue(firstLine.startsWith("{\"id\":1,\"result\":"), "Unexpected output: $firstLine")
            assertTrue(process.waitFor(20, TimeUnit.SECONDS), "Server did not exit after stdin closed")
            assertEquals(emptyList(), stdout.readLines())
        } finally {
            process.destroyForcibly()
            workingDirectory.deleteRecursively()
        }
    }

    private companion object {
        const val INITIALIZE_REQUEST =
            """{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-06-18",""" +
                """"capabilities":{},"clientInfo":{"name":"test","version":"1.0.0"}}}"""
    }
}
