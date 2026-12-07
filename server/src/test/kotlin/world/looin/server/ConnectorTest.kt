package world.looin.server

import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import world.looin.server.ai.Brain
import world.looin.server.ai.BrainRequest
import world.looin.shared.BrainInfo
import world.looin.shared.ConnectorInfo
import world.looin.shared.LooinJson
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ConnectorTest {
    private class Quiet : Brain {
        override val info = BrainInfo("fake", "fake", true)
        override fun stream(req: BrainRequest): Flow<String> = flowOf("ok")
    }

    @Test
    fun claudeCanSaveMemoriesThroughMcp() = testApplication {
        val token = "tok-123456789"
        val app = App(Config(0, Files.createTempDirectory("mcp").toFile(), token, emptyList(), 0.0, null, proactive = false), Quiet())
        application { module(app) }
        val info = LooinJson.decodeFromString(ConnectorInfo.serializer(), client.get("/api/connector") { bearerAuth(token) }.bodyAsText())
        val path = "/mcp/" + info.url.substringAfterLast("/mcp/")
        suspend fun rpc(body: String) = client.post(path) { contentType(ContentType.Application.Json); setBody(body) }

        assertEquals(HttpStatusCode.NotFound, client.post("/mcp/wrong-key") { setBody("{}") }.status)
        val init = rpc("""{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-06-18","capabilities":{},"clientInfo":{"name":"claude","version":"1"}}}""").bodyAsText()
        assertTrue("\"protocolVersion\":\"2025-06-18\"" in init && "akael" in init)
        assertEquals(HttpStatusCode.Accepted, rpc("""{"jsonrpc":"2.0","method":"notifications/initialized"}""").status)
        val list = rpc("""{"jsonrpc":"2.0","id":2,"method":"tools/list"}""").bodyAsText()
        assertTrue("akael_save_memories" in list && "akael_list_memories" in list && "akael_status" in list)
        assertTrue("아직 없음" in rpc("""{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"akael_status","arguments":{}}}""").bodyAsText())

        val save = """{"jsonrpc":"2.0","id":4,"method":"tools/call","params":{"name":"akael_save_memories","arguments":{"memories":[
            {"content":"주말마다 한강에서 러닝을 한다","category":"습관","importance":4},
            {"content":"주말마다  한강에서 러닝을 한다"},{"content":"UX 디자이너로 일한다","category":"일"},{"content":" "}]}}}"""
        assertTrue("저장 2개, 건너뜀 2개" in rpc(save).bodyAsText())
        assertTrue("저장 0개" in rpc(save).bodyAsText())   // 다시 보내도 중복 저장되지 않는다

        val w = app.repo.worldForUser(app.repo.anyUserId()!!)!!
        assertEquals(listOf("claude", "claude"), app.repo.memories(w.id).map { it.source })
        assertTrue(app.repo.notices(w.id).any { "Claude" in it.title })
        assertTrue("러닝" in rpc("""{"jsonrpc":"2.0","id":5,"method":"tools/call","params":{"name":"akael_list_memories","arguments":{}}}""").bodyAsText())
        val after = LooinJson.decodeFromString(ConnectorInfo.serializer(), client.get("/api/connector") { bearerAuth(token) }.bodyAsText())
        assertEquals(2, after.totalFromClaude)
        assertTrue(after.lastSyncAt != null)
        assertTrue("-32601" in rpc("""{"jsonrpc":"2.0","id":6,"method":"nope"}""").bodyAsText())

        // 키를 다시 만들면 예전 주소는 막힌다
        client.post("/api/connector/rotate") { bearerAuth(token) }
        assertEquals(HttpStatusCode.NotFound, rpc("""{"jsonrpc":"2.0","id":7,"method":"ping"}""").status)
    }
}
