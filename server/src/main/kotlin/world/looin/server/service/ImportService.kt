package world.looin.server.service

import com.fasterxml.jackson.core.JsonToken
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import org.slf4j.LoggerFactory
import world.looin.server.ai.Brain
import world.looin.server.ai.BrainRequest
import world.looin.server.ai.Effort
import world.looin.server.ai.JsonExtract
import world.looin.server.ai.Prompts
import world.looin.server.ai.Task
import world.looin.server.ai.Turn
import world.looin.server.ai.str
import world.looin.server.db.Repository
import world.looin.server.db.newId
import world.looin.shared.ChatRole
import world.looin.shared.ImportJob
import world.looin.shared.World
import java.io.File
import java.io.InputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipFile

/**
 * 다른 AI(ChatGPT)와 나눈 기록을 아카엘의 기억으로 옮긴다.
 *  1) 읽기   : 데이터 내보내기 zip 의 conversations*.json 을 한 대화씩 흘려 읽는다 (큰 파일도 메모리 적게)
 *              → 각 대화의 실제 줄기(current_node)를 따라 "내가 한 말"만 모은다. 맞춤 설정의 '나에 대해'도 포함.
 *  2) 뽑기   : 내 말들을 약 2만 자씩 묶어 가벼운 모델(Haiku)이 나에 대한 사실을 뽑는다 (3개씩 동시에)
 *  3) 정리   : 뽑은 사실들의 중복·변화를 Sonnet 이 정리해 기억으로 저장 (source = chatgpt)
 *  4) 성찰   : 내 실제 말투 샘플과 함께 성찰 → "아카엘이 이해한 나" + 프로필까지 새로 정리
 * ChatGPT 의 답변은 사실을 뽑을 때조차 쓰지 않는다 — 내 말만 쓴다. 원본 파일은 data/imports 에 남겨 나중에 다시 처리할 수 있다.
 */
class ImportService(
    private val repo: Repository,
    private val brain: Brain,
    private val growth: GrowthService,
    private val dir: File,
    private val scope: CoroutineScope,
    private val zone: ZoneId,
) {
    private val log = LoggerFactory.getLogger(ImportService::class.java)
    private val jobs = ConcurrentHashMap<String, ImportJob>()   // worldId → 최근 작업
    private val mapper = ObjectMapper()

    companion object {
        const val MAX_UPLOAD = 1024L * 1024 * 1024
        private const val CHUNK_CHARS = 20_000
        private const val MAX_CHUNKS = 300
        private const val MSG_CHARS = 1_200
    }

    data class OwnerLine(val time: Long, val title: String, val text: String)

    init { dir.mkdirs() }

    fun status(world: World): ImportJob? = jobs[world.id]

    private fun update(world: World, f: (ImportJob) -> ImportJob) { jobs.computeIfPresent(world.id) { _, j -> f(j) } }

    private fun begin(world: World, source: String): ImportJob {
        val running = jobs[world.id]
        require(running == null || running.phase in setOf("DONE", "FAILED")) { "이미 가져오는 중이에요. 끝난 뒤에 다시 해주세요" }
        return ImportJob(newId(), source, "UPLOADED", startedAt = System.currentTimeMillis()).also { jobs[world.id] = it }
    }

    /** 업로드 받은 파일을 저장하고 처리를 시작한다. */
    suspend fun startFile(world: World, name: String, input: InputStream): ImportJob {
        val job = begin(world, "chatgpt-export")
        val safe = name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80).ifBlank { "export.zip" }
        val file = File(dir, "${job.id}-$safe")
        try {
            withContext(Dispatchers.IO) {
                file.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        total += n
                        require(total <= MAX_UPLOAD) { "파일이 너무 커요 (최대 1GB)" }
                        out.write(buf, 0, n)
                    }
                }
            }
        } catch (e: Exception) {
            file.delete(); update(world) { it.copy(phase = "FAILED", error = e.message, finishedAt = System.currentTimeMillis()) }
            throw e
        }
        scope.launch { run(world) { readExport(file) } }
        return jobs[world.id]!!
    }

    /** 붙여넣은 글(ChatGPT 의 저장된 메모리, "나에 대해 아는 것" 요약 등). */
    fun startText(world: World, text: String, source: String): ImportJob {
        require(text.isNotBlank()) { "붙여넣은 내용이 비어 있어요" }
        val job = begin(world, source)
        val now = System.currentTimeMillis()
        scope.launch { run(world) { text.lines().filter { it.isNotBlank() }.map { OwnerLine(now, "붙여넣은 기억", it.trim()) } } }
        return job
    }

    private suspend fun run(world: World, read: suspend () -> List<OwnerLine>) {
        try {
            update(world) { it.copy(phase = "READING") }
            val lines = withContext(Dispatchers.IO) { read() }
            require(lines.isNotEmpty()) { "가져올 내 메시지를 찾지 못했어요. ChatGPT 데이터 내보내기 파일(.zip)이 맞는지 확인해 주세요" }
            update(world) { it.copy(userMessages = lines.size, conversations = lines.map { l -> l.title }.distinct().size) }

            // 2) 뽑기
            val chunks = chunk(lines)
            update(world) { it.copy(phase = "EXTRACTING", total = chunks.size, done = 0) }
            val owner = repo.profile(world.id)
            val gate = Semaphore(3)
            val facts = kotlinx.coroutines.coroutineScope {
                chunks.map { text ->
                    async {
                        gate.withPermit {
                            val out = runCatching {
                                brain.complete(
                                    BrainRequest(
                                        stableSystem = Prompts.importExtractionSystem(owner),
                                        turns = listOf(Turn(ChatRole.USER, text)),
                                        task = Task.MEMORY, effort = Effort.LOW, maxTokens = 6_000,
                                    ),
                                )
                            }.onFailure { log.warn("import chunk failed: {}", it.message) }.getOrNull()
                            val found = out?.let { parseFacts(it) }.orEmpty()
                            update(world) { j -> j.copy(done = j.done + 1, factsFound = j.factsFound + found.size) }
                            found
                        }
                    }
                }.awaitAll().flatten()
            }
            require(facts.isNotEmpty()) { "나에 대한 사실을 하나도 찾지 못했어요 (두뇌 연결을 확인해 주세요)" }

            // 3) 정리
            update(world) { it.copy(phase = "CONSOLIDATING") }
            val known = repo.memories(world.id).take(150).joinToString("\n") { "- ${it.content}" }
            val merged = consolidate(owner, facts, known)
            merged.forEach { (cat, content, imp) -> repo.addMemory(world.id, cat, content, "chatgpt", imp) }
            update(world) { it.copy(memoriesSaved = merged.size) }

            // 4) 성찰 + 프로필 (내 실제 말투 샘플을 함께)
            update(world) { it.copy(phase = "REFLECTING") }
            val samples = lines.filter { it.text.length in 8..280 }.let { l -> if (l.size <= 60) l else l.shuffled().take(60).sortedBy { it.time } }
            runCatching {
                growth.reflect(world, extra = "## 소유자가 예전에 다른 AI 에게 한 말 (말투·관심사 참고)\n" + samples.joinToString("\n") { "- ${it.text.replace('\n', ' ')}" })
            }.onFailure { log.warn("import reflect failed: {}", it.message) }

            update(world) { it.copy(phase = "DONE", finishedAt = System.currentTimeMillis()) }
            repo.addNotice(world.id, "IMPORT", "🧳 ChatGPT 기록 가져오기 완료", "기억 ${merged.size}개를 새로 쌓았어요. '나' 탭에서 확인해 보세요.", null, "", null)
        } catch (e: Exception) {
            log.warn("import failed", e)
            update(world) { it.copy(phase = "FAILED", error = e.message ?: e.toString(), finishedAt = System.currentTimeMillis()) }
        }
    }

    // ───────────── 읽기: ChatGPT 데이터 내보내기 ─────────────

    fun readExport(file: File): List<OwnerLine> {
        val out = mutableListOf<OwnerLine>()
        if (file.name.endsWith(".json", ignoreCase = true)) file.inputStream().use { out += readConversations(it) }
        else ZipFile(file).use { zip ->
            val entries = zip.entries().toList().filter { e ->
                val n = e.name.substringAfterLast('/')
                !e.isDirectory && n.startsWith("conversations") && n.endsWith(".json")
            }
            require(entries.isNotEmpty()) { "zip 안에 conversations.json 이 없어요. ChatGPT '데이터 내보내기' 파일이 맞는지 확인해 주세요" }
            entries.forEach { e -> zip.getInputStream(e).use { out += readConversations(it) } }
        }
        return out.sortedBy { it.time }
    }

    /** conversations.json 을 한 대화씩 흘려 읽는다 (전체를 메모리에 올리지 않음). */
    fun readConversations(input: InputStream): List<OwnerLine> {
        val out = mutableListOf<OwnerLine>()
        mapper.factory.createParser(input).use { p ->
            require(p.nextToken() == JsonToken.START_ARRAY) { "conversations.json 형식이 아니에요" }
            while (p.nextToken() == JsonToken.START_OBJECT) {
                val conv: JsonNode = mapper.readTree(p)
                out += ownerLines(conv)
            }
        }
        return out
    }

    /** 한 대화에서 실제로 이어진 줄기(current_node → 부모들)를 따라 내가 한 말만 꺼낸다. */
    fun ownerLines(conv: JsonNode): List<OwnerLine> {
        val title = conv.path("title").asText("").ifBlank { "(제목 없음)" }
        val convTime = (conv.path("create_time").asDouble(0.0) * 1000).toLong()
        val mapping = conv.path("mapping")
        if (!mapping.isObject) return emptyList()
        val chain = mutableListOf<JsonNode>()
        var id: String? = conv.path("current_node").takeIf { it.isTextual }?.asText()
        val seen = HashSet<String>()
        while (id != null && mapping.has(id) && seen.add(id)) {
            val n = mapping.get(id)
            chain.add(n)   // (JsonNode 는 Iterable 이라 += 를 쓰면 안 된다)
            id = n.path("parent").takeIf { it.isTextual }?.asText()
        }
        val nodes = if (chain.isNotEmpty()) chain.asReversed() else mapping.elements().asSequence().toList()
            .sortedBy { it.path("message").path("create_time").asDouble(0.0) }
        return nodes.mapNotNull { n ->
            val msg = n.path("message")
            if (msg.path("author").path("role").asText() != "user") return@mapNotNull null
            val content = msg.path("content")
            val text = when (content.path("content_type").asText()) {
                // 맞춤 설정의 "나에 대해" — 가장 진한 정보
                "user_editable_context" -> listOf(content.path("user_profile").asText(""), content.path("user_instructions").asText(""))
                    .filter { it.isNotBlank() }.joinToString("\n").takeIf { it.isNotBlank() }?.let { "[내가 AI 에게 알려준 나에 대한 설정] $it" }
                else -> content.path("parts").takeIf { it.isArray }?.filter { it.isTextual }?.joinToString("\n") { it.asText() }
            }?.trim()
            if (text.isNullOrBlank()) return@mapNotNull null
            val t = msg.path("create_time").asDouble(0.0).takeIf { it > 0 }?.let { (it * 1000).toLong() } ?: convTime
            OwnerLine(t, title, text)
        }
    }

    // ───────────── 묶기 · 해석 · 정리 ─────────────

    fun chunk(lines: List<OwnerLine>): List<String> {
        val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(zone)
        val chunks = mutableListOf<String>()
        val sb = StringBuilder()
        for (l in lines) {
            val line = "[${if (l.time > 0) fmt.format(Instant.ofEpochMilli(l.time)) else "날짜 모름"} · ${l.title.take(40)}] ${l.text.take(MSG_CHARS).replace('\n', ' ')}\n"
            if (sb.length + line.length > CHUNK_CHARS && sb.isNotEmpty()) { chunks += sb.toString(); sb.clear() }
            sb.append(line)
        }
        if (sb.isNotEmpty()) chunks += sb.toString()
        // 아주 긴 기록은 시간 순서를 고르게 남기며 줄인다
        return if (chunks.size <= MAX_CHUNKS) chunks else List(MAX_CHUNKS) { i -> chunks[i * chunks.size / MAX_CHUNKS] }
    }

    data class Fact(val category: String, val content: String, val importance: Int)

    fun parseFacts(out: String): List<Fact> = JsonExtract.arr(out).orEmpty().mapNotNull { el ->
        val content = el.str("content")?.trim().orEmpty()
        if (content.isEmpty()) return@mapNotNull null
        val imp = ((el as? JsonObject)?.get("importance") as? JsonPrimitive)?.intOrNull ?: 3
        Fact(el.str("category") ?: "기타", content, imp.coerceIn(1, 5))
    }

    /** 사실이 많으면 분류별로 나눠 정리한다. 정리에 실패하면 중요한 것부터 그대로 쓴다. */
    suspend fun consolidate(owner: world.looin.shared.OwnerProfile, facts: List<Fact>, known: String): List<Fact> {
        val distinct = facts.distinctBy { it.content }
        fun render(fs: List<Fact>) = fs.joinToString("\n") { "- [${it.category}] ${it.content} (${it.importance})" }
        val groups: List<List<Fact>> =
            if (render(distinct).length < 50_000) listOf(distinct)
            else distinct.groupBy { it.category }.values.flatMap { g -> g.chunked(400) }
        val perGroup = if (groups.size == 1) 250 else (300 / groups.size).coerceIn(25, 80)
        return groups.flatMap { g ->
            val out = runCatching {
                brain.complete(
                    BrainRequest(
                        stableSystem = Prompts.consolidationSystem(owner, perGroup),
                        dynamicSystem = if (known.isBlank()) "" else "이미 알고 있는 기억:\n$known",
                        turns = listOf(Turn(ChatRole.USER, render(g))),
                        task = Task.CONSOLIDATE, effort = Effort.MEDIUM, maxTokens = 16_000,
                    ),
                )
            }.getOrNull()
            out?.let { parseFacts(it) }?.takeIf { it.isNotEmpty() } ?: g.sortedByDescending { it.importance }.take(perGroup)
        }
    }
}
