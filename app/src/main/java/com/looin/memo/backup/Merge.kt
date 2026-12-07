package com.looin.memo.backup

import com.looin.memo.data.Folder
import com.looin.memo.data.Note
import com.looin.memo.data.NoteVersion

/*
 * 백업 복원과 앞으로의 기기 간 동기화가 함께 쓰는 병합 규칙.
 * 원칙: 아무것도 지우지 않는다.
 *  - 이 기기에만 있는 메모·폴더는 그대로 둔다.
 *  - 들어온 쪽에만 있는 메모·폴더는 추가한다(30일 지난 휴지통 메모는 빼고).
 *  - 같은 메모가 양쪽에서 다르면 더 최근 것을 남기고, 진 쪽 내용은 버전 기록에 보관한다.
 *  - 버전 기록은 합친다(같은 내용은 한 번만).
 */
class MergePlan(
    val notes: List<Note>,
    val folders: List<Folder>,
    val versions: List<NoteVersion>,
    /** 새로 생긴 메모 수. */
    val added: Int,
    /** 들어온 쪽이 더 최근이라 바뀐 메모 수. */
    val updated: Int,
    /** 겹친 내용 중 버전 기록으로 보관한 수. */
    val keptInHistory: Int,
) {
    val isEmpty get() = notes.isEmpty() && folders.isEmpty() && versions.isEmpty()
}

/** 내용이든 휴지통 이동이든 마지막으로 바뀐 때. */
private fun Note.stamp() = maxOf(updatedAt, deletedAt ?: 0L)

private fun Note.sameState(o: Note) =
    title == o.title && body == o.body && folderId == o.folderId && parentId == o.parentId &&
        pinned == o.pinned && deletedAt == o.deletedAt

private fun versionKey(noteId: String, title: String, body: String) = Triple(noteId, title, body)

fun planMerge(
    localNotes: List<Note>,
    localFolders: List<Folder>,
    localVersions: List<NoteVersion>,
    incoming: BackupData,
    skipTrashedBefore: Long,
): MergePlan {
    val local = localNotes.associateBy { it.id }
    val notes = mutableListOf<Note>()
    val versions = mutableListOf<NoteVersion>()
    var added = 0
    var updated = 0
    var kept = 0

    // 현재 내용과 이미 있는 버전은 다시 보관하지 않는다
    val known = hashSetOf<Triple<String, String, String>>()
    localVersions.forEach { known += versionKey(it.noteId, it.title, it.body) }

    fun keep(noteId: String, title: String, body: String, at: Long): Boolean {
        if (title.isEmpty() && body.isEmpty()) return false
        if (!known.add(versionKey(noteId, title, body))) return false
        versions += NoteVersion(noteId = noteId, title = title, body = body, savedAt = at)
        return true
    }

    for (inc in incoming.notes.associateBy { it.id }.values) {
        val cur = local[inc.id]
        if (cur == null) {
            val trashedLongAgo = inc.deletedAt != null && inc.deletedAt < skipTrashedBefore
            if (!trashedLongAgo) {
                notes += inc
                added++
            }
            continue
        }
        if (cur.sameState(inc)) continue
        val contentDiffers = cur.title != inc.title || cur.body != inc.body
        if (inc.stamp() > cur.stamp()) {
            notes += inc.copy(createdAt = minOf(cur.createdAt, inc.createdAt))
            updated++
            if (contentDiffers && keep(cur.id, cur.title, cur.body, cur.updatedAt)) kept++
        } else if (contentDiffers) {
            if (keep(inc.id, inc.title, inc.body, inc.updatedAt)) kept++
        }
    }

    // 최종 내용과 같은 버전은 굳이 넣지 않는다
    val finalContent = (local + notes.associateBy { it.id }).values
    finalContent.forEach { known += versionKey(it.id, it.title, it.body) }
    val existingIds = finalContent.map { it.id }.toSet()
    incoming.versions.forEach { v ->
        if (v.noteId in existingIds && known.add(versionKey(v.noteId, v.title, v.body))) {
            versions += v.copy(id = 0)
        }
    }

    val localFolderIds = localFolders.map { it.id }.toSet()
    val folders = incoming.folders.associateBy { it.id }.values.filter { it.id !in localFolderIds }

    return MergePlan(notes, folders, versions, added, updated, kept)
}

/**
 * 자동 백업 중 지울 것. 최근 [keepRecent]개와, 최근 [keepDays]일 동안 하루에 하나(그날의 마지막)는 남긴다.
 * [dayOf]는 시각을 날짜 번호로 바꾼다(시간대 반영).
 */
fun backupsToDelete(
    times: Map<String, Long>,
    keepRecent: Int = 5,
    keepDays: Int = 14,
    dayOf: (Long) -> Long,
): Set<String> {
    val sorted = times.entries.sortedByDescending { it.value }
    val keep = sorted.take(keepRecent).map { it.key }.toMutableSet()
    sorted.groupBy { dayOf(it.value) }.entries
        .sortedByDescending { it.key }
        .take(keepDays)
        .forEach { (_, items) -> keep += items.first().key }
    return times.keys - keep
}
