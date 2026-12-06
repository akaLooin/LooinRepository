package com.looin.memo

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.looin.memo.data.MemoDb
import com.looin.memo.data.Note
import com.looin.memo.data.NoteRepository
import com.looin.memo.data.NoteVersion
import com.looin.memo.data.displayTitle
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class MemoApp : Application() {
    val repo by lazy { NoteRepository(MemoDb.open(this)) }

    override fun onCreate() {
        super.onCreate()
        repo.scope.launch { repo.purgeOldTrash() }
    }
}

sealed interface Screen {
    data object Home : Screen
    data class Editor(val noteId: String) : Screen
    data object Trash : Screen
}

private const val SAVE_DELAY_MS = 300L

class MemoViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as MemoApp).repo

    var screen by mutableStateOf<Screen>(Screen.Home)
        private set
    var query by mutableStateOf("")
    var folderFilter by mutableStateOf<String?>(null)

    val notes = repo.activeNotes().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val trash = repo.trashedNotes().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val folders = repo.folders().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // 편집 중인 메모
    var editTitle by mutableStateOf("")
        private set
    var editBody by mutableStateOf(TextFieldValue(""))
        private set
    var editFolderId by mutableStateOf<String?>(null)
        private set
    var saved by mutableStateOf(true)
        private set
    private var saveJob: Job? = null

    private val editId: String? get() = (screen as? Screen.Editor)?.noteId

    fun openNote(note: Note) {
        flush(snapshot = true)
        editTitle = note.title
        editBody = TextFieldValue(note.body, TextRange(note.body.length))
        editFolderId = note.folderId
        saved = true
        screen = Screen.Editor(note.id)
    }

    fun newNote(title: String = "") {
        flush(snapshot = true)
        editTitle = title
        editBody = TextFieldValue("")
        editFolderId = folderFilter
        saved = true
        screen = Screen.Editor(UUID.randomUUID().toString())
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

    fun onBodyChange(value: TextFieldValue) {
        val textChanged = value.text != editBody.text
        editBody = value
        if (textChanged) scheduleSave()
    }

    /** 커서 위치에 [before][after]를 넣고 커서를 그 사이에 둔다. */
    fun insertAtCursor(before: String, after: String = "") {
        val v = editBody
        val start = v.selection.min
        val end = v.selection.max
        val text = v.text.substring(0, start) + before + after + v.text.substring(end)
        onBodyChange(TextFieldValue(text, TextRange(start + before.length)))
    }

    /** 입력이 잠깐 멈추면 저장한다. */
    private fun scheduleSave() {
        val id = editId ?: return
        val title = editTitle
        val body = editBody.text
        val folder = editFolderId
        saved = false
        saveJob?.cancel()
        saveJob = repo.scope.launch {
            delay(SAVE_DELAY_MS)
            repo.save(id, title, body, folder)
            markSaved(title, body)
        }
    }

    /** 그 사이 더 입력했다면 아직 저장된 것이 아니다. */
    private fun markSaved(title: String, body: String) {
        if (editTitle == title && editBody.text == body) saved = true
    }

    /** 기다리지 않고 지금 저장한다. 화면을 떠나거나 앱이 가려질 때 부른다. */
    fun flush(snapshot: Boolean) {
        val id = editId ?: return
        val title = editTitle
        val body = editBody.text
        val folder = editFolderId
        saveJob?.cancel() // 대기 중인 지연 저장은 이 저장이 대신한다
        repo.scope.launch {
            repo.save(id, title, body, folder)
            if (snapshot) repo.snapshot(id)
            markSaved(title, body)
        }
    }

    fun back() {
        flush(snapshot = true)
        screen = Screen.Home
    }

    fun openTrash() {
        screen = Screen.Trash
    }

    /** 홈 화면 입력줄에서 바로 저장하는 빠른 메모. */
    fun quickSave(text: String) {
        if (text.isBlank()) return
        val folder = folderFilter
        repo.scope.launch { repo.save(UUID.randomUUID().toString(), "", text.trim(), folder) }
    }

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
        flush(snapshot = true)
        repo.scope.launch { repo.moveToTrash(id) }
        screen = Screen.Home
    }

    fun restore(note: Note) {
        repo.scope.launch { repo.restore(note.id) }
    }

    fun addFolder(name: String) {
        if (name.isBlank()) return
        repo.scope.launch { repo.addFolder(name) }
    }

    fun versions(noteId: String): Flow<List<NoteVersion>> = repo.versions(noteId)

    /** 지금 내용을 먼저 버전으로 남긴 뒤 되돌린다. */
    fun restoreVersion(version: NoteVersion) {
        flush(snapshot = true)
        editTitle = version.title
        editBody = TextFieldValue(version.body, TextRange(version.body.length))
        flush(snapshot = true)
    }
}
