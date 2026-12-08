package world.looin.server

import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receiveText
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import world.looin.shared.LooinJson
import world.looin.shared.World
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant

/**
 * Claude 커넥터: Claude 앱(claude.ai)이 아카엘에 기억을 넘겨주는 문.
 * MCP(Model Context Protocol)의 Streamable HTTP 방식 중 꼭 필요한 부분만 구현한 무상태 서버.
 *  - 주소: POST /mcp/<비밀 키>  (키는 data/connector_key.txt, 앱의 "Claude 연동" 카드에서 확인·재발급)
 *  - 도구: akael_status / akael_list_memories / akael_save_memories
 * 로그인 대신 주소 안의 긴 비밀 키로 보호한다 — 주소가 곧 열쇠이므로 남에게 보여주면 안 된다.
 */
class Connector(private val app: App, private val keyFile: File) {
    companion object {
        const val SOURCE = "claude"
        val VERSIONS = listOf("2025-11-25", "2025-06-18", "2025-03-26", "2024-11-05")
        const val MAX_ITEMS = 100

        val WEEKLY_PROMPT = """
            아카엘 커넥터로 주간 동기화를 해줘. 양쪽으로 주고받는 거야.
            0. 먼저 akael_get_updates 로 지난 일주일 동안 아카엘에서 있었던 일(일지, 새 기억, 주민 프로젝트)을 읽어.
               그중 나에 대해 중요한 내용은 네 메모리에 기억해 두고, 무엇을 새로 알게 됐는지 맨 끝에 짧게 알려줘.
            1. akael_status 로 마지막 동기화 시각을 확인하고, akael_list_memories 로 아카엘이 이미 아는 내용을 봐.
            2. 그 이후 나와 나눈 대화와 네 메모리에서, 나에 대해 새로 알게 됐거나 달라진 사실을 찾아
               (선호, 가치관, 경험, 목표, 관계, 일·프로젝트, 습관, 건강·생활, 관심사, 말투).
            3. 아카엘이 이미 아는 것과 겹치지 않는 것만, 한 문장씩 akael_save_memories 로 저장해. 달라진 사실은 "(예전엔 ~, 지금은 ~)" 처럼 써줘.
               (0번에서 아카엘에게서 읽은 내용을 다시 아카엘에 저장하지는 마.)
            4. 저장한 내용을 짧게 목록으로 알려줘. 새로운 게 없으면 없다고만 말해.
        """.trimIndent()
    }

    @Volatile private var key: String = if (keyFile.exists()) keyFile.readText().trim() else newKey()

    private fun newKey(): String {
        val k = ByteArray(24).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
        keyFile.parentFile?.mkdirs(); keyFile.writeText(k)
        runCatching { java.nio.file.Files.setPosixFilePermissions(keyFile.toPath(), java.nio.file.attribute.PosixFilePermissions.fromString("rw-------")) }
        return k
    }

    fun currentKey() = key
    fun rotate(): String { key = newKey(); return key }
    fun matches(candidate: String) = MessageDigest.isEqual(candidate.toByteArray(), key.toByteArray())

    private val tools: JsonArray = buildJsonArray {
        addJsonObject {
            put("name", "akael_status")
            put("description", "아카엘(루인의 개인 AI)의 동기화 상태: 마지막으로 Claude 가 기억을 넘겨준 시각과 기억 개수. 동기화를 시작할 때 먼저 부른다.")
            putJsonObject("inputSchema") { put("type", "object"); putJsonObject("properties") {} }
        }
        addJsonObject {
            put("name", "akael_get_updates")
            put("description", "최근 아카엘 세계에서 있었던 일: 아카엘의 일지(루인과의 대화·커뮤니티·회의·주민 프로젝트 요약), 아카엘 안에서 새로 쌓인 루인에 대한 기억, 끝난 주민 프로젝트 보고서. Claude 가 아카엘 쪽 소식을 알아갈 때 부른다.")
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("days") { put("type", "integer"); put("description", "며칠 전까지 (기본 7, 최대 60)") }
                }
            }
        }
        addJsonObject {
            put("name", "akael_list_memories")
            put("description", "아카엘이 이미 알고 있는 루인에 대한 기억 목록. 새 기억을 저장하기 전에 불러서 겹치는 내용을 피한다.")
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("limit") { put("type", "integer"); put("description", "최대 개수 (기본 200)") }
                }
            }
        }
        addJsonObject {
            put("name", "akael_save_memories")
            put("description", "루인에 대해 새로 알게 된 사실을 아카엘의 기억으로 저장한다. 사실 하나당 한 문장, 이미 아는 내용은 넣지 않는다. 한 번에 최대 $MAX_ITEMS 개.")
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("memories") {
                        put("type", "array")
                        putJsonObject("items") {
                            put("type", "object")
                            putJsonObject("properties") {
                                putJsonObject("content") { put("type", "string"); put("description", "루인에 대한 사실 한 문장") }
                                putJsonObject("category") { put("type", "string"); put("description", "선호|가치관|경험|목표|관계|일|습관|생활|관심|기타") }
                                putJsonObject("importance") { put("type", "integer"); put("description", "1~5") }
                            }
                            putJsonArray("required") { add("content") }
                        }
                    }
                }
                putJsonArray("required") { add("memories") }
            }
        }
    }

    private fun world(): World = app.repo.allWorlds().first()
    private fun norm(s: String) = s.trim().replace(Regex("\\s+"), " ")

    private fun callTool(name: String, args: JsonObject): String {
        val w = world()
        val repo = app.repo
        return when (name) {
            "akael_status" -> {
                val last = repo.lastSync(w.id, SOURCE)
                "마지막 동기화: ${last?.let { Instant.ofEpochMilli(it.first).toString() + " (저장 ${it.second}개)" } ?: "아직 없음 (첫 동기화)"}\n" +
                    "아카엘의 기억: 총 ${repo.memories(w.id).size}개 (Claude 가 넘겨준 것 ${repo.memoryCountBySource(w.id, SOURCE)}개)"
            }
            "akael_get_updates" -> {
                val days = (args["days"] as? JsonPrimitive)?.intOrNull?.coerceIn(1, 60) ?: 7
                val since = System.currentTimeMillis() - days * 86_400_000L
                val journals = repo.journals(w.id, 60).filter { it.createdAt >= since }.reversed()
                // Claude 가 넘겨준 기억은 빼고, 아카엘 안에서 생긴 것만
                val mems = repo.memoriesSince(w.id, since).filter { it.source != SOURCE }
                val reports = repo.projects(worldId = w.id).filter { it.status == "DONE" && it.updatedAt >= since }
                buildString {
                    appendLine("# 최근 ${days}일 아카엘 소식")
                    appendLine("\n## 아카엘의 일지 (${journals.size}일치)")
                    if (journals.isEmpty()) appendLine("(아직 없음)")
                    journals.forEach { appendLine("### ${it.day}\n${it.content}\n") }
                    appendLine("## 아카엘 안에서 새로 쌓인 기억 (${mems.size}개)")
                    mems.take(150).forEach { appendLine("- [${it.category}] ${it.content}") }
                    appendLine("\n## 끝난 주민 프로젝트 (${reports.size}개)")
                    reports.forEach { p ->
                        appendLine("### ${p.title} (리더 ${p.leadName})")
                        repo.projectEntries(p.id).lastOrNull { it.kind == "REPORT" }?.let { appendLine(it.body.take(1500)) }
                    }
                }.take(60_000)
            }
            "akael_list_memories" -> {
                val limit = (args["limit"] as? JsonPrimitive)?.intOrNull?.coerceIn(1, 500) ?: 200
                val ms = repo.memories(w.id).take(limit)
                if (ms.isEmpty()) "아직 기억이 없어요." else ms.joinToString("\n") { "- [${it.category}] ${it.content}" }
            }
            "akael_save_memories" -> {
                val items = (args["memories"] as? JsonArray) ?: throw IllegalArgumentException("memories 배열이 필요합니다")
                require(items.size <= MAX_ITEMS) { "한 번에 최대 $MAX_ITEMS 개까지 저장할 수 있어요" }
                val known = repo.memories(w.id).map { norm(it.content) }.toMutableSet()
                var saved = 0; var skipped = 0
                for (el in items) {
                    val o = el as? JsonObject ?: continue
                    val content = (o["content"] as? JsonPrimitive)?.contentOrNull?.let { norm(it).take(500) }.orEmpty()
                    if (content.isEmpty() || !known.add(content)) { skipped++; continue }
                    val category = (o["category"] as? JsonPrimitive)?.contentOrNull?.take(10)?.ifBlank { null } ?: "기타"
                    val importance = (o["importance"] as? JsonPrimitive)?.intOrNull ?: 3
                    repo.addMemory(w.id, category, content, SOURCE, importance)
                    saved++
                }
                repo.logSync(w.id, SOURCE, saved, skipped)
                if (saved > 0) {
                    repo.addNotice(w.id, "IMPORT", "🔗 Claude 가 새 기억 ${saved}개를 넘겨줬어요", "'나' 탭의 기억에서 확인할 수 있어요.", null, "", null)
                    // 기억이 충분히 늘었으면 아카엘이 나를 다시 이해한다 (백그라운드)
                    app.background.launch { runCatching { if (app.growth.needsReflection(w)) app.growth.reflect(w) } }
                }
                "저장 ${saved}개, 건너뜀 ${skipped}개 (이미 아는 내용이거나 빈 항목)"
            }
            else -> throw NoSuchElementException("알 수 없는 도구: $name")
        }
    }

    /** JSON-RPC 요청 하나를 처리한다. 알림(id 없음)이면 null. */
    fun handle(body: String): JsonObject? {
        val req = runCatching { LooinJson.parseToJsonElement(body) as JsonObject }.getOrNull()
            ?: return error(JsonNull, -32700, "Parse error")
        val id = req["id"] ?: return null
        val params = req["params"] as? JsonObject ?: JsonObject(emptyMap())
        fun result(r: JsonObject) = buildJsonObject { put("jsonrpc", "2.0"); put("id", id); put("result", r) }
        return when ((req["method"] as? JsonPrimitive)?.contentOrNull) {
            "initialize" -> result(buildJsonObject {
                val asked = (params["protocolVersion"] as? JsonPrimitive)?.contentOrNull
                put("protocolVersion", asked?.takeIf { it in VERSIONS } ?: VERSIONS.first())
                putJsonObject("capabilities") { putJsonObject("tools") {} }
                putJsonObject("serverInfo") { put("name", "akael"); put("title", "아카엘 (aka eL)"); put("version", "1.0.0") }
                put("instructions", "루인의 개인 AI '아카엘'의 기억 저장소. 루인에 대해 새로 알게 된 사실을 넘겨줄 때 쓴다: akael_status → akael_list_memories → akael_save_memories.")
            })
            "ping" -> result(JsonObject(emptyMap()))
            "tools/list" -> result(buildJsonObject { put("tools", tools) })
            "tools/call" -> {
                val name = (params["name"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                val args = params["arguments"] as? JsonObject ?: JsonObject(emptyMap())
                try {
                    val text = callTool(name, args)
                    result(toolText(text, false))
                } catch (e: NoSuchElementException) {
                    error(id, -32602, e.message ?: "unknown tool")
                } catch (e: Exception) {
                    result(toolText(e.message ?: "실패", true))
                }
            }
            else -> error(id, -32601, "Method not found")
        }
    }

    private fun toolText(text: String, isError: Boolean) = buildJsonObject {
        putJsonArray("content") { addJsonObject { put("type", "text"); put("text", text) } }
        put("isError", isError)
    }

    private fun error(id: JsonElement, code: Int, message: String) = buildJsonObject {
        put("jsonrpc", "2.0"); put("id", id)
        putJsonObject("error") { put("code", code); put("message", message) }
    }
}

fun Route.mcpRoutes(app: App) {
    post("/mcp/{key}") {
        if (!app.connector.matches(call.parameters["key"].orEmpty())) return@post call.respond(HttpStatusCode.NotFound)
        val out = app.connector.handle(call.receiveText())
        if (out == null) call.respond(HttpStatusCode.Accepted)
        else call.respondText(LooinJson.encodeToString(JsonObject.serializer(), out), ContentType.Application.Json)
    }
    // 서버가 먼저 보내는 스트림은 쓰지 않는다
    get("/mcp/{key}") { call.respond(HttpStatusCode.MethodNotAllowed) }
}
