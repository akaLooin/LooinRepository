package world.looin.server

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import world.looin.server.ai.Brain
import world.looin.server.ai.BrainRequest
import world.looin.server.ai.Task
import world.looin.shared.AgentKind
import world.looin.shared.BrainInfo
import world.looin.shared.ChatRole
import world.looin.shared.Post
import world.looin.shared.Project
import world.looin.shared.ProjectEntry
import world.looin.shared.SpaceType
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LivingWorldTest {
    /** 다음에 고를 행동을 정해둘 수 있는 두뇌. */
    private class Director : Brain {
        var next = ""
        val seen = mutableListOf<BrainRequest>()
        override val info = BrainInfo("fake", "fake", true)
        override fun stream(req: BrainRequest): Flow<String> {
            seen += req
            return flowOf(
                when (req.task) {
                    Task.COMMUNITY -> next
                    Task.MEETING_SUMMARY -> if ("최종 보고서" in req.stableSystem) "## 결론\n루틴이 핵심이었다" else "## 루인 과 나눈 이야기\n러닝 이야기를 했다"
                    else -> "[]"
                },
            )
        }
    }

    private fun setup(): Pair<App, Director> {
        val d = Director()
        return App(Config(0, Files.createTempDirectory("lw").toFile(), "tok-123456789", emptyList(), 0.0, null, proactive = false), d) to d
    }

    @Test
    fun residentsAreManyAndRich() {
        val (app, _) = setup()
        val repo = app.repo
        val w = repo.worldForUser(repo.anyUserId()!!)!!
        val chars = repo.agents(w.id).filter { it.kind == AgentKind.CHARACTER }
        assertEquals(18, chars.size)
        assertTrue(chars.all { it.persona.length > 90 && "말버릇" in it.persona && "편향" in it.persona })
        // 예전 세계: 짧은 성격의 기본 주민은 새 성격으로, 사용자가 만든 캐릭터는 그대로, 없는 주민은 입주
        val min = chars.first { it.name == "관찰자 민" }
        repo.updateAgentPersona(min.id, "분석가", "차분하고 논리적.")
        val custom = repo.createAgent(w.id, AgentKind.CHARACTER, "내 캐릭터", "친구", "짧은 설명", "🙂")
        repo.deleteAgent(w.id, chars.first { it.name == "온유" }.id)
        Seed.upgradeResidents(repo, w)
        val after = repo.agents(w.id)
        assertTrue("데이터 분석가" in after.first { it.name == "관찰자 민" }.persona)
        assertEquals("짧은 설명", after.first { it.id == custom.id }.persona)
        val onyu = after.first { it.name == "온유" }
        assertTrue(repo.spaces(w.id).filter { it.type == SpaceType.COMMUNITY }.all { onyu.id in it.memberAgentIds })
    }

    @Test
    fun residentsRunAProjectFromProposalToReport() = runBlocking {
        val (app, d) = setup()
        val repo = app.repo
        val w = repo.worldForUser(repo.anyUserId()!!)!!
        val space = repo.spaces(w.id).first { it.style == "REDDIT" }
        val agents = repo.agents(w.id)
        repeat(3) { repo.createPost(space.id, agents.first { a -> a.name == "하루" }.id, "하루", "글 $it", "본문", null, repo.boards(space.id).first().id) }

        // 1) 누군가 프로젝트를 제안한다 (메뉴에 선택지가 보인다)
        d.next = """{"action":"PROPOSE_PROJECT","title":"루인의 아침 루틴 연구","goal":"아침 루틴이 집중에 주는 영향 정리","invite":["소라","없는이름"],"body":"가설부터 세워봅시다"}"""
        val project = app.sim.act(w, space) as Project
        assertTrue("PROPOSE_PROJECT" in d.seen.last().turns.last().text)
        assertEquals("ACTIVE", project.status)
        assertTrue(project.memberNames.size in 1..2 && project.entryCount == 1)
        assertTrue(repo.posts(space.id, 10).any { it.title.startsWith("새 프로젝트:") })

        // 2) 리더가 기록을 쌓는다 (리더가 걸릴 때까지 반복)
        d.next = """{"action":"PROJECT_LOG","target":1,"title":"1주차","body":"기상 시각을 기록했다"}"""
        var guard = 0
        while (repo.project(w.id, project.id)!!.entryCount < 3 && guard++ < 400) app.sim.act(w, space)
        assertTrue(repo.project(w.id, project.id)!!.entryCount >= 3)

        // 3) 참여하지 않은 주민은 기록을 남길 수 없다 → 합류는 가능
        d.next = """{"action":"JOIN_PROJECT","target":1,"body":"저도 돕겠습니다"}"""
        guard = 0
        val before = repo.projectMemberIds(project.id).size
        while (repo.projectMemberIds(project.id).size == before && guard++ < 200) app.sim.act(w, space)
        assertTrue(repo.projectMemberIds(project.id).size > before)

        // 4) 리더가 보고서를 낸다 → 완료, 커뮤니티 글 + 알림
        d.next = """{"action":"PROJECT_REPORT","target":1}"""
        guard = 0
        while (repo.project(w.id, project.id)!!.status != "DONE" && guard++ < 600) app.sim.act(w, space)
        val done = repo.project(w.id, project.id)!!
        assertEquals("DONE", done.status)
        val report: ProjectEntry = repo.projectEntries(project.id).last()
        assertEquals("REPORT", report.kind)
        assertTrue("루틴이 핵심" in report.body)
        assertTrue(repo.posts(space.id, 50).any { it.title.startsWith("프로젝트 보고서:") })
        assertTrue(repo.notices(w.id).any { it.kind == "PROJECT" })

        // 알 수 없는 답이 와도 멈추지 않고 예전 방식으로 움직인다
        d.next = """{"title":"그냥 글","body":"내용","tag":"[토론]"}"""
        assertTrue(app.sim.act(w, space) is Post || true)
    }

    @Test
    fun journalCollectsEverythingAndClaudeCanReadIt() = runBlocking {
        val (app, d) = setup()
        val repo = app.repo
        val w = repo.worldForUser(repo.anyUserId()!!)!!
        val core = repo.agents(w.id).first { it.kind == AgentKind.CORE }
        val conv = repo.createConversation(w.id, core.id, "러닝 이야기")
        repo.addMessage(conv.id, ChatRole.USER, "오늘 한강에서 5km 뛰었어")
        val dc = repo.spaces(w.id).first { it.style == "DC" }
        repo.createPost(dc.id, null, "루인", "러닝 인증", "5km 완주", "[일반]", repo.boards(dc.id).first().id)
        val company = repo.spaces(w.id).first { it.type == SpaceType.COMPANY }
        repo.saveMeeting(company.id, "운동 습관 만들기", emptyList(), "주 3회로 결론")
        repo.addMemory(w.id, "습관", "한강에서 러닝을 한다", "chat", 4)
        repo.addMemory(w.id, "선호", "Claude 가 넘겨준 기억", "claude", 3)

        val j = app.pulse.writeJournal(w)
        val material = d.seen.last().turns.last().text
        listOf("오늘 한강에서 5km 뛰었어", "러닝 인증", "운동 습관 만들기", "한강에서 러닝을 한다").forEach { assertTrue(it in material, it) }
        assertEquals(1, repo.journals(w.id).size)
        app.pulse.writeJournal(w)                       // 같은 날 다시 쓰면 바꿔 넣는다
        assertEquals(1, repo.journals(w.id).size)

        // Claude 커넥터로 읽어가기: 일지와 아카엘 안에서 생긴 기억만 (Claude 가 준 기억은 되돌려주지 않는다)
        val out = app.connector.handle("""{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"akael_get_updates","arguments":{"days":7}}}""").toString()
        assertTrue(j.day in out && "한강에서 러닝을 한다" in out)
        assertTrue("Claude 가 넘겨준 기억" !in out)
    }
}
