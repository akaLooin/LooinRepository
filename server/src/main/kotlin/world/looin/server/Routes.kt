package world.looin.server

import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.launch
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.UserIdPrincipal
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.principal
import io.ktor.server.request.receive
import io.ktor.server.request.receiveChannel
import io.ktor.server.request.receiveStream
import io.ktor.utils.io.toByteArray
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytesWriter
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import io.ktor.utils.io.writeStringUtf8
import world.looin.server.service.FileService
import world.looin.server.service.ImportService
import world.looin.server.service.NotFound
import world.looin.shared.AddMemoryRequest
import world.looin.shared.BrainSettingsUpdate
import world.looin.shared.BrainSettingsView
import world.looin.shared.PauseState
import world.looin.shared.ChatStreamEvent
import world.looin.shared.CreateAgentRequest
import world.looin.shared.ConnectorInfo
import world.looin.shared.CreateBoardRequest
import world.looin.shared.ImportTextRequest
import world.looin.shared.CreateCommentRequest
import world.looin.shared.Notices
import world.looin.shared.CreateFolderRequest
import world.looin.shared.UpdateConversationRequest
import world.looin.shared.VoteRequest
import world.looin.shared.CreatePostRequest
import world.looin.shared.LooinJson
import world.looin.shared.MeetingRequest
import world.looin.shared.OwnerProfile
import world.looin.shared.PostDetail
import world.looin.shared.ProjectDetail
import world.looin.shared.SendMessageRequest
import world.looin.shared.SpaceType
import world.looin.shared.TickRequest
import world.looin.shared.World
import world.looin.shared.WorldOverview

/** 내가 커뮤니티에 쓴 글·댓글도 아카엘의 기억이 된다 (백그라운드). */
private fun learnFrom(app: App, world: World, text: String) {
    app.background.launch { runCatching { app.memory.extractFromExchange(world, text, "") } }
}

private fun connectorInfo(app: App, call: ApplicationCall): ConnectorInfo {
    val userId = call.principal<UserIdPrincipal>()!!.name
    val w = app.repo.worldForUser(userId) ?: throw NotFound("world not found")
    // Caddy 뒤에 있으므로 바깥에서 본 주소(https)를 헤더에서 읽는다
    val scheme = call.request.headers["X-Forwarded-Proto"] ?: "http"
    val host = call.request.headers["X-Forwarded-Host"] ?: call.request.headers["Host"] ?: "localhost"
    val last = app.repo.lastSync(w.id, Connector.SOURCE)
    return ConnectorInfo(
        url = "$scheme://$host/mcp/${app.connector.currentKey()}",
        lastSyncAt = last?.first, lastSaved = last?.second ?: 0,
        totalFromClaude = app.repo.memoryCountBySource(w.id, Connector.SOURCE),
        weeklyPrompt = Connector.WEEKLY_PROMPT,
    )
}

fun Route.apiRoutes(app: App) {
    val repo = app.repo

    suspend fun ApplicationCall.world(): World {
        val userId = principal<UserIdPrincipal>()!!.name
        return repo.worldForUser(userId) ?: throw NotFound("world not found")
    }

    authenticate("owner") {
        route("/api") {
            get("/world") {
                val w = call.world()
                call.respond(
                    WorldOverview(w, repo.profile(w.id), repo.agents(w.id), repo.spaces(w.id), repo.stats(w.id), app.brain.info),
                )
            }

            // ---- 프로필 & 기억 ----
            get("/profile") { call.respond(repo.profile(call.world().id)) }
            put("/profile") {
                val w = call.world()
                val p = call.receive<OwnerProfile>()
                repo.saveProfile(w.id, p)
                call.respond(p)
            }
            get("/memories") { call.respond(repo.memories(call.world().id)) }
            post("/memories") {
                val w = call.world()
                val r = call.receive<AddMemoryRequest>()
                require(r.content.isNotBlank()) { "content 가 비어 있습니다" }
                call.respond(repo.addMemory(w.id, r.category.ifBlank { "기타" }, r.content.trim(), "manual", r.importance))
            }
            delete("/memories/{id}") {
                call.respond(mapOf("deleted" to repo.deleteMemory(call.world().id, call.parameters["id"]!!)))
            }

            // ---- 에이전트 ----
            get("/agents") { call.respond(repo.agents(call.world().id)) }
            post("/agents") {
                val w = call.world()
                val r = call.receive<CreateAgentRequest>()
                require(r.name.isNotBlank()) { "이름이 비어 있습니다" }
                val a = repo.createAgent(w.id, r.kind, r.name.trim(), r.role.trim(), r.persona.trim(), r.avatar.ifBlank { "🙂" })
                r.spaceIds.forEach { sid -> repo.space(w.id, sid)?.let { repo.addMember(it.id, a.id) } }
                call.respond(a)
            }
            delete("/agents/{id}") {
                call.respond(mapOf("deleted" to repo.deleteAgent(call.world().id, call.parameters["id"]!!)))
            }

            // ---- 채팅 ----
            get("/agents/{id}/conversations") {
                call.respond(repo.conversations(call.world().id, call.parameters["id"]!!))
            }
            get("/conversations/{id}/messages") {
                val w = call.world()
                val c = repo.conversation(w.id, call.parameters["id"]!!) ?: throw NotFound("conversation not found")
                repo.markRead(c.id)
                call.respond(repo.messages(c.id))
            }
            get("/conversations") { call.respond(repo.allConversations(call.world().id)) }
            put("/conversations/{id}") {
                val w = call.world()
                val id = call.parameters["id"]!!
                val r = call.receive<UpdateConversationRequest>()
                r.folderId?.takeIf { it.isNotBlank() }?.let { fid -> require(repo.folders(w.id).any { it.id == fid }) { "폴더가 없습니다" } }
                repo.updateConversation(w.id, id, r.title, r.folderId)
                call.respond(repo.conversation(w.id, id) ?: throw NotFound("conversation not found"))
            }
            delete("/conversations/{id}") {
                call.respond(mapOf("deleted" to repo.deleteConversation(call.world().id, call.parameters["id"]!!)))
            }

            // ---- 나의 서사 / 아카엘이 먼저 ----
            post("/narrative/next") { call.respond(app.story.nextQuestion(call.world())) }
            get("/inbox") { call.respond(app.story.inbox(call.world())) }
            post("/inbox/now") {
                // 시험용: 지금 바로 아카엘이 먼저 말을 걸게 한다
                call.respond(app.story.maybeReachOut(call.world(), force = true) ?: throw IllegalArgumentException("지금은 두뇌가 꺼져 있어요"))
            }

            // ---- 폴더 ----
            get("/folders") { call.respond(repo.folders(call.world().id)) }
            post("/folders") {
                val r = call.receive<CreateFolderRequest>()
                require(r.name.isNotBlank()) { "폴더 이름이 비어 있습니다" }
                call.respond(repo.createFolder(call.world().id, r.name))
            }
            put("/folders/{id}") {
                val r = call.receive<CreateFolderRequest>()
                require(r.name.isNotBlank()) { "폴더 이름이 비어 있습니다" }
                call.respond(repo.renameFolder(call.world().id, call.parameters["id"]!!, r.name) ?: throw NotFound("folder not found"))
            }
            delete("/folders/{id}") {
                call.respond(mapOf("deleted" to repo.deleteFolder(call.world().id, call.parameters["id"]!!)))
            }
            post("/chat/stream") {
                val w = call.world()
                val req = call.receive<SendMessageRequest>()
                require(req.text.isNotBlank()) { "메시지가 비어 있습니다" }
                call.respondBytesWriter(contentType = ContentType.Text.EventStream) {
                    try {
                        app.chat.stream(w, req).collect { ev ->
                            writeStringUtf8("data: " + LooinJson.encodeToString(ChatStreamEvent.serializer(), ev) + "\n\n")
                            flush()
                        }
                    } catch (e: NotFound) {
                        val ev = ChatStreamEvent(ChatStreamEvent.Type.ERROR, text = e.message)
                        writeStringUtf8("data: " + LooinJson.encodeToString(ChatStreamEvent.serializer(), ev) + "\n\n")
                        flush()
                    }
                }
            }

            // ---- 첨부 파일 ----
            post("/files") {
                val w = call.world()
                val name = call.request.queryParameters["name"] ?: "file"
                val mime = call.request.queryParameters["mime"] ?: ""
                val len = call.request.headers["Content-Length"]?.toLongOrNull()
                require(len == null || len <= FileService.MAX_BYTES) { "파일이 너무 커요 (최대 25MB)" }
                val bytes = call.receiveChannel().toByteArray()
                call.respond(app.files.save(w, name, mime, bytes))
            }

            // ---- 다른 AI(ChatGPT) 기록 가져오기 ----
            post("/import/chatgpt") {
                val w = call.world()
                val len = call.request.headers["Content-Length"]?.toLongOrNull()
                require(len == null || len <= ImportService.MAX_UPLOAD) { "파일이 너무 커요 (최대 1GB)" }
                val name = call.request.queryParameters["name"] ?: "export.zip"
                call.respond(app.imports.startFile(w, name, call.receiveStream()))
            }
            post("/import/text") {
                val r = call.receive<ImportTextRequest>()
                call.respond(app.imports.startText(call.world(), r.text, r.source))
            }
            get("/import/status") {
                app.imports.status(call.world())?.let { call.respond(it) } ?: call.respond(HttpStatusCode.NoContent)
            }

            // ---- 아카엘 일지 / 주민 프로젝트 ----
            get("/journals") { call.respond(repo.journals(call.world().id)) }
            post("/journals/now") { call.respond(app.pulse.writeJournal(call.world())) }
            get("/projects") { call.respond(repo.projects(worldId = call.world().id)) }
            get("/projects/{id}") {
                val w = call.world()
                val p = repo.project(w.id, call.parameters["id"]!!) ?: throw NotFound("project not found")
                call.respond(ProjectDetail(p, repo.projectEntries(p.id)))
            }

            // ---- Claude 커넥터 ----
            get("/connector") { call.respond(connectorInfo(app, call)) }
            post("/connector/rotate") { call.world(); app.connector.rotate(); call.respond(connectorInfo(app, call)) }

            // ---- 두뇌 설정 (앱에서 API 키 입력) ----
            get("/settings/brain") {
                call.world()
                call.respond(BrainSettingsView(app.brainSettings.view(app.envForView()), app.brain.info))
            }
            put("/settings/brain") {
                call.world()
                app.updateBrainSettings(call.receive<BrainSettingsUpdate>().values)
                call.respond(BrainSettingsView(app.brainSettings.view(app.envForView()), app.brain.info))
            }

            // ---- 일시정지 ----
            get("/settings/pause") {
                val w = call.world()
                val since = repo.meta(w.id, "paused_since")
                call.respond(PauseState(since != null, since))
            }
            put("/settings/pause") {
                val w = call.world()
                val want = call.receive<PauseState>().paused
                if (want && !repo.isPaused(w.id)) repo.setMeta(w.id, "paused_since", java.time.Instant.now().toString())
                if (!want) repo.deleteMeta(w.id, "paused_since")
                val since = repo.meta(w.id, "paused_since")
                call.respond(PauseState(since != null, since))
            }

            // ---- 성장 ----
            get("/growth") { call.respond(app.growth.status(call.world())) }
            get("/growth/insights") { call.respond(repo.insights(call.world().id)) }
            post("/growth/reflect") { call.respond(app.growth.reflect(call.world())) }
            get("/growth/training.jsonl") {
                call.respondText(app.growth.exportTrainingJsonl(call.world()), ContentType.parse("application/jsonl"))
            }

            // ---- 공간 ----
            get("/spaces") { call.respond(repo.spaces(call.world().id)) }
            get("/spaces/{id}/posts") {
                val w = call.world()
                val s = repo.space(w.id, call.parameters["id"]!!) ?: throw NotFound("space not found")
                call.respond(repo.sortedPosts(s.id, call.request.queryParameters["sort"] ?: "new", call.request.queryParameters["board"]))
            }
            post("/spaces/{id}/posts") {
                val w = call.world()
                val s = repo.space(w.id, call.parameters["id"]!!) ?: throw NotFound("space not found")
                val r = call.receive<CreatePostRequest>()
                require(r.title.isNotBlank() && r.body.isNotBlank()) { "제목과 본문이 필요합니다" }
                val ownerName = repo.profile(w.id).let { it.nickname.ifBlank { it.name }.ifBlank { "나" } }
                val boards = repo.boards(s.id)
                val boardId = r.boardId?.takeIf { id -> boards.any { it.id == id } } ?: boards.firstOrNull()?.id
                val p = repo.createPost(s.id, null, ownerName, r.title.trim(), r.body.trim(), r.tag?.takeIf { it.isNotBlank() }, boardId)
                if (s.type == SpaceType.COMMUNITY) {
                    // 반응은 바로가 아니라 몇 분~한 시간 사이에 띄엄띄엄 온다
                    app.sim.ownerPosted(w, s, p)
                    learnFrom(app, w, "[커뮤니티 ${s.name}에 쓴 글] ${p.title}\n${p.body}")
                }
                call.respond(repo.post(w.id, p.id)!!)
            }
            get("/posts/{id}") {
                val w = call.world()
                val found = repo.post(w.id, call.parameters["id"]!!) ?: throw NotFound("post not found")
                repo.addViews(found.id, 1)
                val p = repo.post(w.id, found.id)!!
                call.respond(PostDetail(p, repo.comments(p.id)))
            }
            post("/posts/{id}/comments") {
                val w = call.world()
                val p = repo.post(w.id, call.parameters["id"]!!) ?: throw NotFound("post not found")
                val r = call.receive<CreateCommentRequest>()
                require(r.body.isNotBlank()) { "댓글이 비어 있습니다" }
                val ownerName = repo.profile(w.id).let { it.nickname.ifBlank { it.name }.ifBlank { "나" } }
                r.parentId?.let { pid -> require(repo.comments(p.id).any { it.id == pid }) { "답글 대상이 없습니다" } }
                val mine = repo.createComment(p.id, null, ownerName, r.body.trim(), r.parentId)
                val s = repo.space(w.id, p.spaceId)
                if (s != null && s.type == SpaceType.COMMUNITY) {
                    app.sim.ownerCommented(w, s, p, mine)
                    learnFrom(app, w, "[커뮤니티 ${s.name}, 글 '${p.title}'에 단 댓글] ${mine.body}")
                }
                call.respond(PostDetail(repo.post(w.id, p.id)!!, repo.comments(p.id)))
            }
            get("/spaces/{id}/boards") {
                val w = call.world()
                val s = repo.space(w.id, call.parameters["id"]!!) ?: throw NotFound("space not found")
                call.respond(repo.boards(s.id))
            }
            post("/spaces/{id}/boards") {
                val w = call.world()
                val s = repo.space(w.id, call.parameters["id"]!!) ?: throw NotFound("space not found")
                val r = call.receive<CreateBoardRequest>()
                require(r.name.isNotBlank()) { "게시판 이름이 비어 있습니다" }
                val name = if (s.style == "REDDIT" && !r.name.startsWith("r/")) "r/" + r.name.trim().replace(" ", "") else r.name.trim()
                call.respond(repo.createBoard(s.id, name, r.description.ifBlank { "${r.name} 이야기" }))
            }
            get("/spaces/{id}/digest") {
                val w = call.world()
                val s = repo.space(w.id, call.parameters["id"]!!) ?: throw NotFound("space not found")
                repo.latestDigest(s.id)?.let { call.respond(it) } ?: call.respond(HttpStatusCode.NoContent)
            }
            post("/spaces/{id}/digest") {
                val w = call.world()
                val s = repo.space(w.id, call.parameters["id"]!!) ?: throw NotFound("space not found")
                call.respond(app.pulse.makeDigest(w, s, notify = false))
            }
            get("/notifications") {
                val w = call.world()
                call.respond(Notices(repo.unreadNotices(w.id), repo.notices(w.id)))
            }
            post("/notifications/read") {
                repo.readNotices(call.world().id, call.request.queryParameters["id"])
                call.respond(mapOf("ok" to true))
            }
            post("/posts/{id}/vote") {
                val w = call.world()
                val p = repo.post(w.id, call.parameters["id"]!!) ?: throw NotFound("post not found")
                repo.votePost(p.id, call.receive<VoteRequest>().delta.coerceIn(-1, 1))
                call.respond(repo.post(w.id, p.id)!!)
            }
            post("/comments/{id}/vote") {
                val w = call.world()
                val c = repo.comment(w.id, call.parameters["id"]!!) ?: throw NotFound("comment not found")
                repo.voteComment(c.id, call.receive<VoteRequest>().delta.coerceIn(-1, 1))
                call.respond(repo.comment(w.id, c.id)!!)
            }
            post("/spaces/{id}/tick") {
                val w = call.world()
                val s = repo.space(w.id, call.parameters["id"]!!) ?: throw NotFound("space not found")
                val r = call.receive<TickRequest>()
                call.respond(app.sim.tick(w, s, r.actions))
            }
            get("/spaces/{id}/meetings") {
                val w = call.world()
                val s = repo.space(w.id, call.parameters["id"]!!) ?: throw NotFound("space not found")
                call.respond(repo.meetings(s.id))
            }
            post("/spaces/{id}/meetings") {
                val w = call.world()
                val s = repo.space(w.id, call.parameters["id"]!!) ?: throw NotFound("space not found")
                val r = call.receive<MeetingRequest>()
                require(r.topic.isNotBlank()) { "안건이 비어 있습니다" }
                // 회의에 올린 안건도 나에 대한 정보다
                learnFrom(app, w, "[${s.name} 회의에 올린 안건] ${r.topic}")
                call.respond(app.sim.meeting(w, s, r.topic.trim(), r.rounds))
            }
        }
    }
}
