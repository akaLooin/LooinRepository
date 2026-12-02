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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import world.looin.server.ai.Brain
import world.looin.server.ai.BrainRequest
import world.looin.server.ai.Task
import world.looin.shared.BrainInfo
import world.looin.shared.ImportJob
import world.looin.shared.LooinJson
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.util.Collections
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ImportTest {
    private class ScriptBrain : Brain {
        val seen: MutableList<BrainRequest> = Collections.synchronizedList(mutableListOf())
        override val info = BrainInfo("fake", "fake", true)
        override fun stream(req: BrainRequest): Flow<String> {
            seen += req
            val text = req.turns.last().text
            return flowOf(
                when (req.task) {
                    Task.MEMORY -> buildList {
                        if ("러닝" in text) add("""{"category":"습관","content":"주말마다 한강에서 러닝을 한다","importance":4}""")
                        if ("러닝" in text) add("""{"category":"습관","content":"주말에 한강 러닝을 즐긴다","importance":3}""")
                        if ("디자이너" in text) add("""{"category":"일","content":"UX 디자이너로 일한다","importance":5}""")
                    }.joinToString(",", "[", "]")
                    Task.CONSOLIDATE -> """[{"category":"습관","content":"주말마다 한강에서 러닝을 한다","importance":4},{"category":"일","content":"UX 디자이너로 일한다","importance":5}]"""
                    Task.PROFILE -> """{"bio":"러닝을 좋아하는 UX 디자이너"}"""
                    else -> "### 핵심 정체성\n러닝을 좋아하는 디자이너"
                },
            )
        }
    }

    /** ChatGPT 데이터 내보내기와 같은 모양의 대화 하나. */
    private fun conv(title: String, vararg nodes: Triple<String, String, Any?>, current: String) = buildString {
        append("""{"title":"$title","create_time":1735689600.0,"current_node":"$current","mapping":{""")
        append(nodes.joinToString(",") { (id, role, content) ->
            val parent = nodes.toList().indexOfFirst { it.first == id }.let { if (it == 0) "null" else "\"${nodes[it - 1].first}\"" }
            val msg = when (content) {
                null -> "null"
                is String -> if (content.startsWith("{")) content   // 이미 메시지 JSON
                    else """{"author":{"role":"$role"},"create_time":1735689700.0,"content":{"content_type":"text","parts":["$content"]}}"""
                else -> content.toString()
            }
            """"$id":{"id":"$id","parent":$parent,"message":$msg}"""
        })
        append("}}")
    }

    private fun sampleExport(): ByteArray {
        val c1 = conv(
            "주말 계획",
            Triple("r", "system", null),
            Triple("ctx", "user", """{"author":{"role":"user"},"content":{"content_type":"user_editable_context","user_profile":"저는 UX 디자이너예요","user_instructions":"짧게 답해줘"}}"""),
            Triple("u1", "user", "주말마다 한강에서 러닝해요"),
            Triple("a1", "assistant", "ASSISTANT_SECRET 좋은 습관이네요"),
            Triple("img", "user", """{"author":{"role":"user"},"content":{"content_type":"multimodal_text","parts":[{"asset_pointer":"file-1"},"이 사진 속 러닝화 어때?"]}}"""),
            current = "img",
        )
        // 편집해서 버려진 가지: 현재 줄기(current_node)에 없는 메시지는 가져오지 않는다
        val c2 = """{"title":"편집된 대화","create_time":1735689600.0,"current_node":"b2","mapping":{
            "root":{"id":"root","parent":null,"message":null},
            "old":{"id":"old","parent":"root","message":{"author":{"role":"user"},"content":{"content_type":"text","parts":["DISCARDED_BRANCH"]}}},
            "b2":{"id":"b2","parent":"root","message":{"author":{"role":"user"},"content":{"content_type":"text","parts":["새로 고친 질문"]}}}}}"""
        val json = "[$c1,$c2]"
        return ByteArrayOutputStream().also { bo ->
            ZipOutputStream(bo).use { z ->
                z.putNextEntry(ZipEntry("user.json")); z.write("{}".toByteArray()); z.closeEntry()
                z.putNextEntry(ZipEntry("conversations.json")); z.write(json.toByteArray()); z.closeEntry()
            }
        }.toByteArray()
    }

    @Test
    fun readsOnlyMyMessagesOnTheCurrentBranch() {
        val app = App(Config(0, Files.createTempDirectory("imp").toFile(), "tok-123456789", emptyList(), 0.0, null, proactive = false), ScriptBrain())
        val f = Files.createTempFile("export", ".zip").toFile().apply { writeBytes(sampleExport()) }
        val lines = app.imports.readExport(f)
        val texts = lines.map { it.text }
        assertTrue(texts.any { "UX 디자이너" in it && "나에 대한 설정" in it })   // 맞춤 설정 포함
        assertTrue("주말마다 한강에서 러닝해요" in texts)
        assertTrue("이 사진 속 러닝화 어때?" in texts)                           // 사진 부분은 빼고 글만
        assertTrue("새로 고친 질문" in texts)
        assertFalse(texts.any { "ASSISTANT_SECRET" in it })                      // ChatGPT 답변은 안 가져옴
        assertFalse(texts.any { "DISCARDED_BRANCH" in it })                      // 버려진 가지도 안 가져옴
    }

    @Test
    fun uploadBuildsMemoriesInsightAndProfile() = testApplication {
        val brain = ScriptBrain()
        val token = "tok-123456789"
        val app = App(Config(0, Files.createTempDirectory("imp2").toFile(), token, emptyList(), 0.0, null, proactive = false), brain)
        application { module(app) }
        val started = client.post("/api/import/chatgpt?name=chatgpt-export.zip") {
            bearerAuth(token); contentType(ContentType.Application.OctetStream); setBody(sampleExport())
        }
        assertEquals(HttpStatusCode.OK, started.status, started.bodyAsText())
        var job: ImportJob
        var tries = 0
        do {
            delay(100)
            job = LooinJson.decodeFromString(ImportJob.serializer(), client.get("/api/import/status") { bearerAuth(token) }.bodyAsText())
        } while (job.phase !in setOf("DONE", "FAILED") && tries++ < 100)
        assertEquals("DONE", job.phase, job.error)
        assertEquals(2, job.conversations)
        assertEquals(2, job.memoriesSaved)                       // 중복("주말에 한강 러닝")은 정리돼서 2개
        val w = app.repo.worldForUser(app.repo.anyUserId()!!)!!
        assertEquals(setOf("chatgpt"), app.repo.memories(w.id).map { it.source }.toSet())
        assertTrue(app.repo.latestInsight(w.id) != null)
        assertEquals("러닝을 좋아하는 UX 디자이너", app.repo.profile(w.id).bio)
        assertTrue(app.repo.notices(w.id).any { it.kind == "IMPORT" })
        // 두뇌에게도 ChatGPT 답변은 한 번도 넘어가지 않았다
        assertFalse(brain.seen.any { r -> r.turns.any { "ASSISTANT_SECRET" in it.text } || "ASSISTANT_SECRET" in r.dynamicSystem })

        // 붙여넣기 가져오기
        val pasted = client.post("/api/import/text") {
            bearerAuth(token); contentType(ContentType.Application.Json)
            setBody("""{"text":"- 주말마다 한강에서 러닝을 한다\n- UX 디자이너"}""")
        }
        assertEquals(HttpStatusCode.OK, pasted.status, pasted.bodyAsText())
    }

    @Test
    fun rejectsWrongFiles() = testApplication {
        val token = "tok-123456789"
        val app = App(Config(0, Files.createTempDirectory("imp3").toFile(), token, emptyList(), 0.0, null, proactive = false), ScriptBrain())
        application { module(app) }
        client.post("/api/import/chatgpt?name=photo.zip") {
            bearerAuth(token); contentType(ContentType.Application.OctetStream)
            setBody(ByteArrayOutputStream().also { bo -> ZipOutputStream(bo).use { z -> z.putNextEntry(ZipEntry("a.txt")); z.write(1); z.closeEntry() } }.toByteArray())
        }
        var job: ImportJob
        var tries = 0
        do { delay(100); job = LooinJson.decodeFromString(ImportJob.serializer(), client.get("/api/import/status") { bearerAuth(token) }.bodyAsText()) }
        while (job.phase !in setOf("DONE", "FAILED") && tries++ < 50)
        assertEquals("FAILED", job.phase)
        assertTrue(job.error!!.contains("conversations.json"))
    }
}
