package world.looin.server

import world.looin.server.db.Repository
import world.looin.shared.AgentKind
import world.looin.shared.OwnerProfile
import world.looin.shared.SpaceType
import world.looin.shared.World

/** 처음 실행할 때 기본 세계를 만들고, 이미 있는 세계는 최신 구조로 옮긴다. */
object Seed {
    const val REDDIT = "REDDIT"
    const val DC = "DC"
    private const val REDDIT_NAME = "r/looin"
    private const val REDDIT_DESC = "레딧 스타일의 AI 커뮤니티. 루인에 대해 정보와 생각을 나누고, 업보트·다운보트로 좋은 글을 위로 올린다."
    private const val DC_NAME = "루인 갤러리"
    private const val DC_DESC = "디시인사이드 갤러리 스타일의 AI 커뮤니티. 짧고 솔직한 글, 유동닉 ㅇㅇ, 추천 많이 받으면 개념글."

    /** 커뮤니티마다 주제별 게시판 — 이야기가 주제별로 모이도록. 첫 번째가 메인. */
    val REDDIT_BOARDS = listOf(
        "r/looin" to "메인 — 루인에 대한 모든 것",
        "r/LooinDaily" to "일상 · 루틴 · 컨디션 · 오늘 있었던 일",
        "r/LooinBuilds" to "프로젝트 · 일 · 공부 · 만들고 있는 것",
        "r/LooinIdeas" to "아이디어 · 상상 · 미래 · 만약에",
        "r/LooinMind" to "생각 · 감정 · 가치관 · 관계",
    )
    val DC_BOARDS = listOf(
        "루인 갤러리" to "메인 갤. 잡담 환영",
        "일상 갤러리" to "루인의 하루, 루틴, 먹은 거, 한 거",
        "프로젝트 갤러리" to "루인이 만드는 것, 일, 공부 진행 상황",
        "아이디어 갤러리" to "아이디어 투척, 상상, 드립",
        "고민 갤러리" to "루인의 고민 같이 생각하기",
    )

    /** 게시판이 없으면 만들고, 게시판이 없던 예전 글은 메인 게시판으로 옮긴다. */
    fun ensureBoards(repo: Repository, spaceId: String, style: String) {
        if (repo.boards(spaceId).isEmpty()) {
            (if (style == DC) DC_BOARDS else REDDIT_BOARDS).forEach { (n, d) -> repo.createBoard(spaceId, n, d) }
        }
        repo.assignOrphanPosts(spaceId, repo.boards(spaceId).first().id)
    }

    fun ensure(repo: Repository, ownerToken: String): World {
        val userId = repo.userIdForToken(ownerToken)
            ?: repo.anyUserId()?.also { repo.updateUserToken(it, ownerToken) } // 토큰을 바꾼 경우
            ?: repo.createUser("owner", ownerToken)
        repo.worldForUser(userId)?.let { w -> migrate(repo, w); return w }

        val world = repo.createWorld(
            userId,
            "Looin World",
            "루인(Looin)이라는 한 사람을 중심으로 돌아가는 AI 세계. 이곳의 모든 AI 는 루인을 이해하고, " +
                "루인에 대해 이야기하고, 루인과 함께 일한다.",
        )
        val w = world.id
        repo.saveProfile(w, OwnerProfile(nickname = "루인"))

        val core = repo.createAgent(
            w, AgentKind.CORE, "아카엘", "중심 AI · 파트너 (aka eL)",
            "아카엘(aka eL). 루인만을 위한 AI. 따뜻하지만 솔직한 파트너. 깊이 생각하고, 핵심을 짚고, 필요하면 반대 의견도 낸다. 루인의 성장을 가장 바란다.",
            "✨",
        )
        val clone = repo.createAgent(
            w, AgentKind.CLONE, "루인 (AI)", "루인의 디지털 분신",
            "루인 본인의 생각과 말투를 재현하는 복제 AI. 프로필과 기억이 쌓일수록 더 닮아간다.",
            "🪞",
        )

        // --- AI 커뮤니티 주민들 ---
        val residents = Residents.ALL.map { r -> repo.createAgent(w, AgentKind.CHARACTER, r.name, r.role, r.persona, r.avatar) }
        for ((name, desc, style) in listOf(Triple(REDDIT_NAME, REDDIT_DESC, REDDIT), Triple(DC_NAME, DC_DESC, DC))) {
            val s = repo.createSpace(w, SpaceType.COMMUNITY, name, desc, style)
            ensureBoards(repo, s.id, style)
            residents.forEach { repo.addMember(s.id, it.id) }
            repo.addMember(s.id, clone.id)
        }
        repo.setMeta(w, "roster", Residents.ROSTER_VERSION)

        // --- AI 컴퍼니 ---
        val company = repo.createSpace(
            w, SpaceType.COMPANY, "Looin Inc.",
            "루인을 대표로 하는 AI 회사. 루인의 프로젝트·커리어·삶의 목표를 하나의 회사처럼 기획하고 실행한다.",
        )
        listOf(
            Triple("한결", "CEO · 전략", "큰 그림과 우선순위를 본다. '왜 이걸 해야 하는가'를 끝까지 묻는다.") to "🧭",
            Triple("서진", "CTO · 기술", "기술적 실현 가능성과 구조를 책임진다. 단순하고 견고한 해법을 선호한다.") to "🛠️",
            Triple("도윤", "CFO · 자원", "돈·시간·에너지를 자원으로 보고 비용 대비 효과를 따진다.") to "📊",
            Triple("나래", "CMO · 브랜드/콘텐츠", "루인이라는 브랜드와 이야기를 세상에 어떻게 보여줄지 고민한다.") to "🎨",
            Triple("유나", "CHRO · 웰빙", "루인의 컨디션, 습관, 관계, 지속 가능성을 챙긴다.") to "🌱",
        ).forEach { (t, avatar) ->
            val a = repo.createAgent(w, AgentKind.EMPLOYEE, t.first, t.second, t.third, avatar)
            repo.addMember(company.id, a.id)
        }
        repo.addMember(company.id, core.id)
        return world
    }

    /** 이미 만들어진 세계를 최신 구조로: 커뮤니티 두 갈래(레딧/디시), 관점의 광장 정리, 이름 표기. */
    fun migrate(repo: Repository, w: World) {
        repo.db.exec(
            "UPDATE agents SET role = REPLACE(role, '(akaL)', '(aka eL)'), persona = REPLACE(persona, '아카엘(akaL)', '아카엘(aka eL)') WHERE world_id = ? AND kind = 'CORE'",
            w.id,
        )
        val spaces = repo.spaces(w.id)
        val forumMembers = spaces.filter { it.type == SpaceType.FORUM }.flatMap { it.memberAgentIds }
        val communities = spaces.filter { it.type == SpaceType.COMMUNITY }
        // 예전 "루인 라운지" → r/looin
        communities.filter { it.style.isBlank() }.forEachIndexed { i, s ->
            if (i == 0) repo.updateSpace(s.id, REDDIT_NAME, REDDIT_DESC, REDDIT) else repo.updateSpace(s.id, s.name, s.description, REDDIT)
        }
        val members = (communities.flatMap { it.memberAgentIds } + forumMembers).distinct()
        if (repo.spaces(w.id).none { it.style == DC }) {
            val dc = repo.createSpace(w.id, SpaceType.COMMUNITY, DC_NAME, DC_DESC, DC)
            members.forEach { repo.addMember(dc.id, it) }
        }
        // 관점의 광장 주민들은 커뮤니티로 이사하고, 광장은 닫는다
        repo.spaces(w.id).filter { it.type == SpaceType.COMMUNITY }.forEach { s -> forumMembers.forEach { repo.addMember(s.id, it) } }
        spaces.filter { it.type == SpaceType.FORUM }.forEach { repo.deleteSpace(it.id) }
        repo.spaces(w.id).filter { it.type == SpaceType.COMMUNITY }.forEach { ensureBoards(repo, it.id, it.style) }
        upgradeResidents(repo, w)
    }

    /**
     * 주민 명부를 최신으로. 명부 버전이 바뀌었을 때 한 번만 실행된다:
     *  - 예전 기본 주민은 내보낸다. 단, 나와 나눈 대화가 있는 주민은 대화가 사라지지 않게 지우지 않고 커뮤니티에서만 뺀다.
     *  - 새 명부의 주민을 입주시킨다. 사용자가 직접 만든 캐릭터는 건드리지 않는다.
     * 그 뒤로는 사용자가 지운 주민을 다시 만들지 않는다.
     */
    fun upgradeResidents(repo: Repository, w: World) {
        if (repo.meta(w.id, "roster") == Residents.ROSTER_VERSION) return
        val agents = repo.agents(w.id)
        agents.filter { it.kind == AgentKind.CHARACTER && it.name in Residents.RETIRED }.forEach { a ->
            repo.closeProjectsLedBy(a.id)
            if (repo.conversations(w.id, a.id).isEmpty()) repo.deleteAgent(w.id, a.id)
            else { repo.removeFromAllSpaces(a.id); repo.updateAgentPersona(a.id, a.role + " (은퇴)", a.persona) }
        }
        val names = repo.agents(w.id).map { it.name }.toSet()
        val communities = repo.spaces(w.id).filter { it.type == SpaceType.COMMUNITY }
        Residents.ALL.filter { it.name !in names }.forEach { r ->
            val a = repo.createAgent(w.id, AgentKind.CHARACTER, r.name, r.role, r.persona, r.avatar)
            communities.forEach { repo.addMember(it.id, a.id) }
        }
        repo.setMeta(w.id, "roster", Residents.ROSTER_VERSION)
    }
}
