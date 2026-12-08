package com.looin.memo

import com.looin.memo.ui.TextPrefs
import com.looin.memo.ui.TextPrefsStore
import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.looin.memo.backup.AutoBackup
import com.looin.memo.backup.BackupException
import com.looin.memo.backup.BackupManager
import com.looin.memo.data.Attachments
import com.looin.memo.data.Block
import com.looin.memo.data.BlockType
import com.looin.memo.data.MemoDb
import com.looin.memo.data.Note
import com.looin.memo.data.NoteRepository
import com.looin.memo.data.Discard
import com.looin.memo.data.NoteVersion
import com.looin.memo.data.displayTitle
import com.looin.memo.data.normalizeTag
import com.looin.memo.draw.DRAWING_PREFIX
import com.looin.memo.draw.DrawingSession
import com.looin.memo.draw.Ink
import com.looin.memo.draw.InkJson
import com.looin.memo.draw.inkRefFor
import com.looin.memo.draw.renderInk
import com.looin.memo.editor.BlockEditor
import android.graphics.Bitmap
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.looin.memo.export.ExportFormat
import com.looin.memo.export.ExportRequest
import com.looin.memo.export.Exporter
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class MemoApp : Application() {
    val repo by lazy { NoteRepository(MemoDb.open(this)) }
    val backup by lazy { BackupManager(this, repo) }

    override fun onCreate() {
        super.onCreate()
        repo.scope.launch {
            // 오래된 휴지통을 비우기 전에, 바뀐 것이 있으면 먼저 백업해 둔다
            runCatching { backup.autoBackup(force = false) }
            repo.purgeOldTrash()
            repo.cleanBlankNotes()
        }
    }
}

/** 화면 아래 잠깐 뜨는 안내. [undo]면 편집 되돌리기, [restoreId]가 있으면 그 메모를 휴지통에서 되살리는 버튼. */
data class Notice(val text: String, val undo: Boolean = false, val restoreId: String? = null)

sealed interface Screen {
    data object Home : Screen
    data class Editor(val noteId: String) : Screen
    data object Trash : Screen
    data object Backup : Screen
}

private const val SAVE_DELAY_MS = 300L

class MemoViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as MemoApp).repo
    private val backups = (app as MemoApp).backup

    var screen by mutableStateOf<Screen>(Screen.Home)
        private set
    var query by mutableStateOf("")
    var folderFilter by mutableStateOf<String?>(null)

    /** 홈에서 이 태그가 붙은 메모만 본다(폴더와 상관없이 전체에서). */
    var tagFilter by mutableStateOf<String?>(null)

    val notes = repo.activeNotes().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val trash = repo.trashedNotes().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val folders = repo.folders().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // 편집 중인 메모
    var editTitle by mutableStateOf("")
        private set
    val editor = BlockEditor { scheduleSave() }
    var editFolderId by mutableStateOf<String?>(null)
        private set
    var editParentId by mutableStateOf<String?>(null)
        private set
    var saved by mutableStateOf(true)
        private set
    var notice by mutableStateOf<Notice?>(null)

    /** 읽기 모드: 글을 고치지 않고 보기만(키보드가 뜨지 않는다). 다른 메모를 열면 쓰기 모드로. */
    var readMode by mutableStateOf(false)

    // ── 글꼴 설정 ─────────────────────────────────────────
    private val textStore = TextPrefsStore(app)
    var textPrefs by mutableStateOf(textStore.load())
        private set

    fun updateTextPrefs(p: TextPrefs) {
        val fixed = p.copy(size = p.size.coerceIn(TextPrefs.MIN, TextPrefs.MAX))
        textPrefs = fixed
        textStore.save(fixed)
    }
    private var saveJob: Job? = null

    /** 마지막 즉시 저장 뒤에 바뀐 것이 있는지. 열어보기만 한 메모는 다시 쓰지 않는다. */
    private var dirty = false

    private val editId: String? get() = (screen as? Screen.Editor)?.noteId

    /** 페이지에서 페이지로 옮겨 다닌 기록. 뒤로 가면 직전 페이지로 돌아간다. */
    private val backStack = ArrayDeque<String>()

    private fun pushCurrent() {
        editId?.let { if (backStack.lastOrNull() != it) backStack.addLast(it) }
    }

    fun openNote(note: Note, push: Boolean = true) {
        if (note.id == editId) return
        if (push) pushCurrent()
        flush(snapshot = true, discardBlank = true)
        editTitle = note.title
        editor.load(note.body)
        editFolderId = note.folderId
        editParentId = note.parentId
        readMode = false
        saved = true
        dirty = false
        screen = Screen.Editor(note.id)
    }

    fun newNote(
        title: String = "",
        parentId: String? = null,
        folderId: String? = folderFilter,
        discardCurrent: Boolean = true,
    ) {
        pushCurrent()
        flush(snapshot = true, discardBlank = discardCurrent)
        editTitle = title
        editor.load("")
        editFolderId = folderId
        editParentId = parentId
        readMode = false
        saved = true
        dirty = false
        screen = Screen.Editor(UUID.randomUUID().toString())
        editor.focusFirst()
        if (title.isNotBlank()) scheduleSave()
    }

    /** [[제목]] 링크를 눌렀을 때: 있으면 열고, 없으면 그 제목으로 새로 만든다. */
    fun openLink(title: String) {
        val target = notes.value.firstOrNull { it.displayTitle.equals(title, ignoreCase = true) }
        if (target != null) openNote(target) else newNote(title)
    }

    fun onTitleChange(value: String) {
        if (value == editTitle) return
        editTitle = value
        scheduleSave()
    }

    /** 고른 이미지·파일을 앱 저장소로 복사한 뒤, 입력 중인 자리 아래에 넣는다. */
    fun attach(uri: Uri, image: Boolean) {
        val noteId = editId ?: return
        viewModelScope.launch {
            try {
                val (name, ref) = Attachments.import(getApplication(), uri)
                if (editId != noteId) {
                    notice = Notice("메모가 닫혀서 첨부를 넣지 못했어요")
                    return@launch
                }
                editor.insertBlocks(listOf(Block(if (image) BlockType.Image else BlockType.File, name, ref = ref)))
                flush(snapshot = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                notice = Notice("파일을 가져오지 못했어요")
            }
        }
    }

    /** 입력이 잠깐 멈추면 저장한다. */
    private fun scheduleSave() {
        val id = editId ?: return
        val title = editTitle
        val body = editor.body()
        val folder = editFolderId
        val parent = editParentId
        dirty = true
        saved = false
        saveJob?.cancel()
        saveJob = repo.scope.launch {
            delay(SAVE_DELAY_MS)
            repo.save(id, title, body, folder, parent)
            withContext(Dispatchers.Main) { markSaved(title, body) }
        }
    }

    /** 그 사이 더 입력했다면 아직 저장된 것이 아니다. */
    private fun markSaved(title: String, body: String) {
        if (editTitle == title && editor.body() == body) saved = true
    }

    /**
     * 기다리지 않고 지금 저장한다. 화면을 떠나거나 앱이 가려질 때 부른다.
     * [discardBlank]: 이 메모를 닫는 중이면, 내용이 없을 때 남기지 않는다(앱이 잠깐 가려질 때는 그대로 둔다).
     */
    fun flush(snapshot: Boolean, discardBlank: Boolean = false) {
        val id = editId ?: return
        val title = editTitle
        val body = editor.body()
        val folder = editFolderId
        val parent = editParentId
        val needSave = dirty
        dirty = false
        saveJob?.cancel() // 대기 중인 지연 저장은 이 저장이 대신한다
        repo.scope.launch {
            if (needSave) repo.save(id, title, body, folder, parent)
            if (snapshot) repo.snapshot(id)
            // 같은 흐름에서 저장이 끝난 뒤에 확인한다(순서가 뒤바뀌지 않게)
            val discarded = if (discardBlank) repo.discardIfBlank(id) else Discard.Kept
            withContext(Dispatchers.Main) {
                markSaved(title, body)
                if (discarded == Discard.Trashed) notice = Notice("내용이 없어 휴지통으로 옮겼어요", restoreId = id)
            }
        }
    }

    fun back() {
        if (drawing != null) {
            finishDrawing()
            return
        }
        if (screen !is Screen.Editor) {
            screen = Screen.Home
            return
        }
        val active = notes.value.associateBy { it.id }
        while (backStack.isNotEmpty()) {
            val prev = active[backStack.removeLast()] ?: continue
            openNote(prev, push = false)
            return
        }
        goHome()
    }

    private fun goHome() {
        flush(snapshot = true, discardBlank = true)
        backStack.clear()
        screen = Screen.Home
    }

    /** 이 페이지 아래에 하위 페이지를 만들고 연다. 상위 페이지가 비어 있어도 먼저 만들어 둔다. */
    fun newChildPage() {
        val parentId = editId ?: return
        val title = editTitle
        val body = editor.body()
        val folder = editFolderId
        val grand = editParentId
        repo.scope.launch { repo.save(parentId, title, body, folder, grand, force = true) }
        // 상위 페이지는 비어 있어도 하위 페이지를 담으려고 남겨 둔다. 하위 페이지도 비면 닫을 때 함께 정리된다.
        newNote(parentId = parentId, folderId = folder, discardCurrent = false)
    }

    /** 다른 페이지 아래로(또는 null이면 최상위로) 옮긴다. */
    fun moveCurrentUnder(parentId: String?) {
        val id = editId ?: return
        flush(snapshot = false)
        viewModelScope.launch {
            val title = editTitle
            val body = editor.body()
            val folder = editFolderId
            val oldParent = editParentId
            val ok = withContext(Dispatchers.IO) {
                repo.save(id, title, body, folder, oldParent, force = true)
                repo.setParent(id, parentId)
            }
            if (ok) editParentId = parentId else notice = Notice("자기 하위 페이지 아래로는 옮길 수 없어요")
        }
    }

    fun openFolder(folderId: String?) {
        folderFilter = folderId
        goHome()
    }

    fun addFolder(name: String) {
        if (name.isBlank()) return
        val parent = folderFilter
        repo.scope.launch { repo.addFolder(name, parent) }
    }

    fun renameFolder(id: String, name: String) {
        if (name.isBlank()) return
        repo.scope.launch { repo.renameFolder(id, name) }
    }

    /** 폴더만 지우고, 안의 메모와 하위 폴더는 한 단계 위로 옮긴다. */
    fun deleteFolder(id: String) {
        val up = folders.value.firstOrNull { it.id == id }?.parentId
        if (folderFilter == id) folderFilter = up
        repo.scope.launch { repo.deleteFolder(id) }
    }

    fun openTag(tag: String?) {
        tagFilter = tag
        if (screen is Screen.Editor) goHome()
    }

    /** 지금 메모에 태그를 붙인다. 쓸 수 없는 이름이면 false. */
    fun addTag(input: String): Boolean {
        val tag = normalizeTag(input) ?: return false
        editor.addTag(tag)
        return true
    }

    /** 모든 메모에서 태그 이름을 바꾼다. */
    fun renameTag(from: String, input: String): Boolean {
        val to = normalizeTag(input) ?: return false
        if (to == from) return true
        if (tagFilter == from) tagFilter = to
        repo.scope.launch { repo.renameTag(from, to) }
        return true
    }

    fun openTrash() {
        screen = Screen.Trash
    }

    /** 홈 화면 입력줄에서 바로 저장하는 빠른 메모. */
    fun togglePin(note: Note) {
        repo.scope.launch { repo.setPinned(note.id, !note.pinned) }
    }

    fun moveCurrentToFolder(folderId: String?) {
        val id = editId ?: return
        editFolderId = folderId
        repo.scope.launch { repo.setFolder(id, folderId) }
    }

    fun trashCurrent() {
        val id = editId ?: return
        goHome()
        repo.scope.launch {
            val children = repo.moveToTrash(id)
            if (children > 0) withContext(Dispatchers.Main) { notice = Notice("하위 페이지 ${children}개도 함께 휴지통으로 옮겼어요") }
        }
    }

    fun restoreById(id: String) {
        repo.scope.launch { repo.restore(id) }
    }

    fun restore(note: Note) {
        repo.scope.launch { repo.restore(note.id) }
    }

    /** 저장 위치를 고르는 동안 기다리는 내보내기. 화면이 다시 만들어져도 남도록 여기에 둔다. */
    var pendingExport: ExportRequest? = null

    /** 지금 화면에 보이는 그대로(아직 저장 전인 입력까지) 내보낸다. */
    fun exportRequest(format: ExportFormat): ExportRequest {
        flush(snapshot = false)
        return ExportRequest(format, editTitle, editor.body())
    }

    /** 사용자가 고른 위치(uri)에 저장한다. 파일을 먼저 다 만든 뒤 한 번에 복사한다. */
    fun saveExport(req: ExportRequest, uri: Uri) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val file = Exporter.writeToCache(app, req)
                    val out = runCatching { app.contentResolver.openOutputStream(uri, "wt") }.getOrNull()
                        ?: app.contentResolver.openOutputStream(uri)
                        ?: error("저장 위치를 열 수 없음")
                    out.use { o -> file.inputStream().use { it.copyTo(o) } }
                }.isSuccess
            }
            notice = Notice(if (ok) "${req.fileName} 저장했어요" else "내보내지 못했어요. 다시 시도해 주세요")
        }
    }

    /** 공유할 파일을 만들어 돌려준다. 실패하면 null. */
    suspend fun exportForShare(req: ExportRequest): File? {
        val app = getApplication<Application>()
        val file = withContext(Dispatchers.IO) { runCatching { Exporter.writeToCache(app, req) }.getOrNull() }
        if (file == null) notice = Notice("내보내지 못했어요. 다시 시도해 주세요")
        return file
    }

    fun versions(noteId: String): Flow<List<NoteVersion>> = repo.versions(noteId)

    /** 지금 내용을 먼저 버전으로 남긴 뒤 되돌린다. */
    fun restoreVersion(version: NoteVersion) {
        flush(snapshot = true)
        editTitle = version.title
        editor.load(version.body)
        dirty = true
        flush(snapshot = true)
    }

    // ── 백업 ──

    /** 진행 중인 작업 안내(예: "백업하는 중…"). null이면 한가함. */
    var backupBusy by mutableStateOf<String?>(null)
        private set
    var backupMessage by mutableStateOf<String?>(null)
    var autoBackupList by mutableStateOf<List<AutoBackup>>(emptyList())
        private set
    var lastBackupAt by mutableStateOf(0L)
        private set
    var backupFolderName by mutableStateOf<String?>(null)
        private set
    var backupFolderError by mutableStateOf<String?>(null)
        private set

    fun openBackup() {
        flush(snapshot = true)
        screen = Screen.Backup
        refreshBackups()
    }

    fun refreshBackups() {
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) { backups.autoBackups() }
            autoBackupList = list
            lastBackupAt = backups.lastBackupAt
            backupFolderName = withContext(Dispatchers.IO) { backups.folderName() }
            backupFolderError = backups.folderError
        }
    }

    /** 앱이 가려질 때: 그리던 그림과 편집 내용을 저장하고, 바뀐 것이 있으면 자동 백업. */
    fun onLeaveApp() {
        drawing?.let { s -> viewModelScope.launch { commitDrawing(s) } }
        flush(snapshot = true)
        backups.autoBackupSoon()
    }

    private fun runBackupTask(busy: String, task: suspend () -> String) {
        if (backupBusy != null) return
        backupBusy = busy
        viewModelScope.launch {
            backupMessage = try {
                task()
            } catch (e: CancellationException) {
                throw e
            } catch (e: BackupException) {
                e.message
            } catch (e: Exception) {
                "작업을 끝내지 못했어요. 저장 공간을 확인하고 다시 시도해 주세요"
            } finally {
                backupBusy = null
            }
            refreshBackups()
        }
    }

    fun backupNow() = runBackupTask("백업하는 중…") {
        backups.autoBackup(force = true)
        "지금 상태를 백업했어요"
    }

    fun exportBackup(uri: Uri) = runBackupTask("백업 파일을 만드는 중…") {
        backups.exportTo(uri)
        "백업 파일을 저장했어요"
    }

    fun restoreFromUri(uri: Uri) = restore {
        getApplication<Application>().contentResolver.openInputStream(uri) ?: throw BackupException("파일을 열 수 없어요")
    }

    fun restoreFromAuto(item: AutoBackup) = restore { item.file.inputStream() }

    private fun restore(open: () -> java.io.InputStream) = runBackupTask("복원하는 중…") {
        val r = backups.restore(open)
        buildList {
            if (r.added == 0 && r.updated == 0 && r.keptInHistory == 0) add("이미 모두 들어 있어서 바꾼 것이 없어요")
            if (r.added > 0) add("메모 ${r.added}개를 되살렸어요")
            if (r.updated > 0) add("${r.updated}개는 백업 쪽이 더 최근이라 바꿨어요")
            if (r.keptInHistory > 0) add("서로 다른 내용 ${r.keptInHistory}개는 버전 기록에 보관했어요")
        }.joinToString("\n")
    }

    fun setBackupFolder(uri: Uri?) {
        runCatching { backups.setFolder(uri) }
            .onFailure { backupMessage = "이 폴더는 쓸 수 없어요. 다른 폴더를 골라 주세요" }
            .onSuccess { if (uri != null) backupNow() }
        refreshBackups()
    }

    fun exportBackupName() = BackupManager.exportName()

    // ── 그리기 ──

    /** 그리는 중이면 그림 화면을 메모 위에 띄운다. */
    var drawing by mutableStateOf<DrawingSession?>(null)
        private set
    private val drawingLock = Mutex()

    /** 새 그림을 그리거나, [blockId]의 그림을 이어서 고친다. */
    fun startDrawing(blockId: Long? = null) {
        val noteId = editId ?: return
        if (blockId == null) {
            drawing = DrawingSession(noteId, null, null)
            return
        }
        val inkRef = editor.blockById(blockId)?.ref?.let(::inkRefFor) ?: return
        val app = getApplication<Application>()
        viewModelScope.launch {
            val ink = withContext(Dispatchers.IO) {
                runCatching { Attachments.file(app, inkRef)?.takeIf { it.exists() }?.readText()?.let(InkJson::decode) }.getOrNull()
            }
            if (ink == null) notice = Notice("이 그림은 고칠 수 없어요") else drawing = DrawingSession(noteId, blockId, ink)
        }
    }

    /** 그림을 저장하고 닫는다. 저장하지 못하면 닫지 않는다(그린 것을 잃지 않게). */
    fun finishDrawing() {
        val s = drawing ?: return
        viewModelScope.launch { if (commitDrawing(s)) drawing = null }
    }

    /**
     * 그림을 첨부로 저장하고 메모에 넣는다(처음이면 새 블록, 고치는 중이면 그 블록이 새 그림을 가리키게).
     * 바뀐 것이 없으면 아무것도 하지 않는다. 성공하면 true.
     */
    private suspend fun commitDrawing(s: DrawingSession): Boolean = drawingLock.withLock {
        if (!s.dirty) return@withLock true
        val strokes = s.strokes
        if (strokes.isEmpty()) return@withLock true // 모두 지웠으면 메모 속 예전 그림은 그대로 둔다
        s.dirty = false
        val app = getApplication<Application>()
        val id = DRAWING_PREFIX + UUID.randomUUID().toString()
        val ok = withContext(Dispatchers.IO) {
            runCatching {
                Attachments.write(app, "$id.ink") { it.write(InkJson.encode(Ink(strokes, s.canvasWidth, s.canvasHeight)).toByteArray()) }
                val bmp = renderInk(strokes) ?: error("빈 그림")
                Attachments.write(app, "$id.png") { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                bmp.recycle()
            }.isSuccess
        }
        if (!ok) {
            s.dirty = true
            s.message = "그림을 저장하지 못했어요. 저장 공간을 확인해 주세요"
            return@withLock false
        }
        s.message = null
        if (editId != s.noteId) return@withLock true
        val bid = s.blockId
        if (bid == null || !editor.replaceRef(bid, "$id.png")) {
            s.blockId = editor.insertBlocks(listOf(Block(BlockType.Image, "그림", ref = "$id.png"))).firstOrNull()
        }
        flush(snapshot = false)
        true
    }
}
