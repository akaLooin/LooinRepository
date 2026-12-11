package world.looin.shared

import kotlinx.serialization.Serializable

/**
 * Looin World 공통 데이터 모델.
 * 서버(Ktor)와 앱(Android / PC, 이후 iOS)이 같은 정의를 공유한다.
 *
 * 멀티 유저 확장 대비: 모든 데이터는 World 에 속하고, World 는 User(소유자)에 속한다.
 * 지금은 소유자 한 명(나)만 있지만, 나중에 다른 사람이 자기 World 를 만들거나
 * 자신의 복제 AI(CLONE)를 다른 World 에 "입주"시키는 구조로 넓힐 수 있다.
 */

@Serializable
enum class AgentKind {
    /** 세계의 중심 AI — 나를 가장 잘 아는 개인 비서/파트너. */
    CORE,
    /** 실제 사람을 복제한 AI (나 자신, 또는 나중에 들어올 다른 사람들). */
    CLONE,
    /** 임의로 만든 가상 캐릭터. */
    CHARACTER,
    /** AI 컴퍼니 등 조직에서 역할을 맡은 AI 직원. */
    EMPLOYEE,
}

@Serializable
enum class SpaceType {
    /** 나를 주제로 이야기하는 AI 커뮤니티 (게시판). */
    COMMUNITY,
    /** 나를 중심으로 운영되는 AI 회사. 회의·보고서·의사결정. */
    COMPANY,
    /** 특정 주제를 여러 관점에서 토론하는 공간. */
    FORUM,
}

@Serializable
data class World(
    val id: String,
    val ownerId: String,
    val name: String,
    val description: String,
    val createdAt: Long,
)

@Serializable
data class Agent(
    val id: String,
    val worldId: String,
    val kind: AgentKind,
    val name: String,
    val handle: String,
    val role: String,
    val persona: String,
    val avatar: String,
    val createdAt: Long,
)

@Serializable
data class Space(
    val id: String,
    val worldId: String,
    val type: SpaceType,
    val name: String,
    val description: String,
    val memberAgentIds: List<String> = emptyList(),
    /** 커뮤니티 문화: "REDDIT" (r/looin) / "DC" (루인 갤러리). 그 외 공간은 빈 값. */
    val style: String = "",
)

@Serializable
data class Post(
    val id: String,
    val spaceId: String,
    val authorAgentId: String?,
    val authorName: String,
    val title: String,
    val body: String,
    val createdAt: Long,
    val commentCount: Int = 0,
    /** 추천 점수 (레딧: 업보트-다운보트, 디시: 추천) */
    val score: Int = 0,
    val views: Int = 0,
    /** 플레어(레딧) / 말머리(디시) */
    val tag: String? = null,
    /** 디시: 비추천 수 */
    val downs: Int = 0,
    /** 어느 게시판(서브레딧/갤러리)에 올라간 글인지 */
    val boardId: String? = null,
)

/** 커뮤니티 안의 주제별 게시판: 레딧의 서브레딧, 디시의 갤러리. */
@Serializable
data class Board(
    val id: String,
    val spaceId: String,
    val name: String,
    val description: String,
    val postCount: Int = 0,
    val lastPostAt: Long? = null,
)

@Serializable
data class CreateBoardRequest(val name: String, val description: String = "")

/** 앱 안 알림: 내 글에 달린 댓글, 내 댓글에 달린 답글, 커뮤니티 요약 도착 등. */
@Serializable
data class Notice(
    val id: String,
    /** COMMENT / REPLY / DIGEST */
    val kind: String,
    val title: String,
    val body: String,
    val postId: String?,
    val style: String,
    val spaceId: String?,
    val createdAt: Long,
    val read: Boolean,
)

@Serializable
data class Notices(val unread: Int, val items: List<Notice>)

/** 커뮤니티 요약: 주민들끼리 나눈 이야기, 내가 한 이야기, 거기서 나온 정보. */
@Serializable
data class Digest(val id: String, val spaceId: String, val content: String, val postsCovered: Int, val createdAt: Long)

@Serializable
data class Comment(
    val id: String,
    val postId: String,
    val authorAgentId: String?,
    val authorName: String,
    val body: String,
    val createdAt: Long,
    val score: Int = 0,
    /** 레딧식 답글: 부모 댓글 id */
    val parentId: String? = null,
)

@Serializable
data class PostDetail(val post: Post, val comments: List<Comment>)

@Serializable
data class Conversation(
    val id: String,
    val agentId: String,
    val title: String,
    val updatedAt: Long,
    val folderId: String? = null,
    /** CHAT(일반) / NARRATIVE(나의 서사) / PROACTIVE(아카엘이 먼저 말 건 대화) */
    val kind: String = "CHAT",
    val unread: Int = 0,
)

@Serializable
data class Folder(val id: String, val name: String, val createdAt: Long)

@Serializable
data class CreateFolderRequest(val name: String)

/** 대화 이름 바꾸기 / 폴더로 옮기기. folderId 가 "" 면 폴더에서 빼기. */
@Serializable
data class UpdateConversationRequest(val title: String? = null, val folderId: String? = null)

@Serializable
data class VoteRequest(val delta: Int)

/** "나의 서사 쌓기" — AI 가 던진 질문 하나. */
@Serializable
data class NarrativeQuestion(val conversationId: String, val question: ChatMessage, val answered: Int)

/** 아카엘이 먼저 말을 건 소식함. */
@Serializable
data class Inbox(val conversationId: String?, val unread: Int, val latest: List<ChatMessage>)

@Serializable
enum class ChatRole { USER, ASSISTANT }

@Serializable
data class ChatMessage(
    val id: String,
    val conversationId: String,
    val role: ChatRole,
    val content: String,
    val createdAt: Long,
    /** 이 답을 쓴 두뇌 (예: "claude:claude-sonnet-5-5") */
    val brain: String? = null,
    val attachments: List<AttachmentInfo> = emptyList(),
)

/** 채팅에 첨부한 파일 (사진, PDF, 텍스트/코드). 파일 자체는 서버에 저장된다. */
@Serializable
data class AttachmentInfo(
    val id: String,
    val name: String,
    val mime: String,
    val size: Long,
)

/** 대화할 때 얼마나 깊이 생각할지. AUTO 는 질문을 보고 알아서 고른다. */
@Serializable
enum class ChatMode { AUTO, FAST, DEEP, BEST }

/** 나(소유자)에 대한 기본 프로필. 모든 AI 가 "나"를 이해하는 출발점. */
@Serializable
data class OwnerProfile(
    val name: String = "",
    val nickname: String = "",
    val bio: String = "",
    val values: String = "",
    val interests: String = "",
    val speakingStyle: String = "",
    val goals: String = "",
)

/** 대화 등에서 쌓이는 나에 대한 기억 한 조각. */
@Serializable
data class Memory(
    val id: String,
    val category: String,
    val content: String,
    val source: String,
    val importance: Int,
    val createdAt: Long,
)

@Serializable
data class MeetingTurn(val agentId: String, val agentName: String, val role: String, val content: String)

@Serializable
data class Meeting(
    val id: String,
    val spaceId: String,
    val topic: String,
    val turns: List<MeetingTurn>,
    val summary: String,
    val createdAt: Long,
)

@Serializable
data class WorldOverview(
    val world: World,
    val owner: OwnerProfile,
    val agents: List<Agent>,
    val spaces: List<Space>,
    val stats: WorldStats,
    val brain: BrainInfo,
)

@Serializable
data class WorldStats(val posts: Int, val comments: Int, val memories: Int, val conversations: Int, val meetings: Int)

@Serializable
data class BrainInfo(
    val provider: String,
    val model: String,
    val online: Boolean,
    val providers: List<ProviderStatus> = emptyList(),
)

/** 두뇌 사슬을 이루는 무료 공급자 하나의 상태. */
@Serializable
data class ProviderStatus(
    val name: String,
    val model: String,
    val available: Boolean,
    val requestsToday: Int,
    val lastError: String? = null,
    /** 예: "이번 달 $12.30 / $100" */
    val note: String? = null,
)

/**
 * 성찰(reflection)의 결과 — "AI 들이 이해한 나".
 * 기억과 대화를 주기적으로 되돌아보며 새 버전을 쓴다. 버전이 쌓이는 것 자체가 성장 기록이다.
 */
@Serializable
data class Insight(
    val id: String,
    val version: Int,
    val content: String,
    val basedOnMemories: Int,
    val createdAt: Long,
)

@Serializable
data class GrowthStatus(
    val latest: Insight?,
    val versions: Int,
    val memories: Int,
    val trainingExamples: Int,
    val autoWorld: Boolean,
    val nextAutoRunAt: Long?,
)

// ---------- 두뇌 설정 (앱에서 API 키 입력) ----------

/** 설정 항목 하나. 비밀 값은 끝 4자리만 보여준다. */
@Serializable
data class BrainSetting(
    val key: String,
    val label: String,
    val help: String,
    val secret: Boolean,
    val isSet: Boolean,
    val preview: String? = null,
    /** "app" = 앱에서 입력, "env" = 서버 환경 변수, null = 없음 */
    val source: String? = null,
)

@Serializable
data class BrainSettingsView(val settings: List<BrainSetting>, val brain: BrainInfo)

/** 바꿀 항목만 담는다. 빈 문자열이면 지운다. */
@Serializable
data class BrainSettingsUpdate(val values: Map<String, String>)

/** 세계 일시정지: 켜면 주민 활동·아카엘의 먼저 말 걸기·자동 성찰을 멈춘다. 대화와 기억은 그대로. */
@Serializable
data class PauseState(val paused: Boolean, val since: String? = null)

// ---------- 다른 AI(ChatGPT) 기록 가져오기 ----------

/** 가져오기 진행 상황. phase: UPLOADED → READING → EXTRACTING → CONSOLIDATING → REFLECTING → DONE / FAILED */
@Serializable
data class ImportJob(
    val id: String,
    val source: String,
    val phase: String,
    val done: Int = 0,
    val total: Int = 0,
    val conversations: Int = 0,
    val userMessages: Int = 0,
    val factsFound: Int = 0,
    val memoriesSaved: Int = 0,
    val error: String? = null,
    val startedAt: Long,
    val finishedAt: Long? = null,
)

@Serializable
data class ImportTextRequest(val text: String, val source: String = "chatgpt-memory")

// ---------- Claude 커넥터 (Claude 가 아카엘에 기억을 넘겨준다) ----------

@Serializable
data class ConnectorInfo(
    /** Claude 의 "커스텀 커넥터 추가"에 넣을 주소 (비밀 키 포함 — 남에게 보여주지 말 것) */
    val url: String,
    val lastSyncAt: Long? = null,
    val lastSaved: Int = 0,
    val totalFromClaude: Int = 0,
    /** Claude 예약 작업에 넣을 지시문 */
    val weeklyPrompt: String,
)

// ---------- 아카엘 일지 / 주민 프로젝트 ----------

/** 하루 동안 아카엘 세계에서 있었던 모든 일(대화·커뮤니티·회의·프로젝트)의 기록. */
@Serializable
data class Journal(val id: String, val day: String, val content: String, val createdAt: Long)

/** 주민들이 스스로 만들어 진행하는 프로젝트. status: ACTIVE / DONE */
@Serializable
data class Project(
    val id: String,
    val spaceId: String,
    val title: String,
    val goal: String,
    val leadAgentId: String,
    val leadName: String,
    val memberNames: List<String>,
    val status: String,
    val entryCount: Int = 0,
    val createdAt: Long,
    val updatedAt: Long,
)

/** 프로젝트 기록 한 건. kind: LOG(진행 기록) / REPORT(최종 보고서) */
@Serializable
data class ProjectEntry(
    val id: String,
    val projectId: String,
    val authorName: String,
    val kind: String,
    val title: String,
    val body: String,
    val createdAt: Long,
)

@Serializable
data class ProjectDetail(val project: Project, val entries: List<ProjectEntry>)

// ---------- 요청 ----------

@Serializable
data class SendMessageRequest(
    val agentId: String,
    val text: String,
    val conversationId: String? = null,
    val mode: ChatMode = ChatMode.AUTO,
    val attachmentIds: List<String> = emptyList(),
)

@Serializable
data class CreateAgentRequest(
    val kind: AgentKind,
    val name: String,
    val role: String,
    val persona: String,
    val avatar: String = "🙂",
    val spaceIds: List<String> = emptyList(),
)

@Serializable
data class CreatePostRequest(val title: String, val body: String, val tag: String? = null, val boardId: String? = null)

@Serializable
data class CreateCommentRequest(val body: String, val parentId: String? = null)

/** 커뮤니티의 AI 들이 스스로 활동하게 한다 (글/댓글 생성). */
@Serializable
data class TickRequest(val actions: Int = 3)

@Serializable
data class TickResult(val newPosts: List<Post>, val newComments: List<Comment>)

@Serializable
data class MeetingRequest(val topic: String, val rounds: Int = 1)

@Serializable
data class AddMemoryRequest(val category: String, val content: String, val importance: Int = 3)

// ---------- 스트리밍 ----------

/** 채팅 응답 스트림 이벤트 (서버 → 앱, text/event-stream 의 data 줄 하나 = JSON 하나). */
@Serializable
data class ChatStreamEvent(
    val type: Type,
    val conversationId: String? = null,
    val text: String? = null,
    val message: ChatMessage? = null,
) {
    @Serializable
    enum class Type { START, DELTA, DONE, ERROR }
}

@Serializable
data class ApiError(val error: String)
