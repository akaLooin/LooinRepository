package com.looin.memo.data

/*
 * 폴더와 하위 페이지의 트리 계산. 부모가 사라졌거나 순환이 생긴 데이터에서도
 * 어떤 폴더나 메모도 화면에서 사라지지 않도록, 이상한 경우는 최상위로 본다.
 */

/** [rootId]와 그 아래 모든 자손의 id. [parentOf]는 (id, 부모 id) 쌍. */
fun descendantIds(rootId: String, parentOf: List<Pair<String, String?>>): Set<String> {
    val children = parentOf.filter { it.second != null }.groupBy({ it.second!! }, { it.first })
    val out = linkedSetOf(rootId)
    val queue = ArrayDeque(listOf(rootId))
    while (queue.isNotEmpty()) {
        children[queue.removeFirst()].orEmpty().forEach { if (out.add(it)) queue.addLast(it) }
    }
    return out
}

/** [id]의 조상들, 가까운 쪽부터. 순환하면 거기서 멈춘다. */
fun ancestorIds(id: String, parentOf: Map<String, String?>): List<String> {
    val out = mutableListOf<String>()
    val seen = hashSetOf(id)
    var cur = parentOf[id]
    while (cur != null && seen.add(cur) && cur in parentOf) {
        out += cur
        cur = parentOf[cur]
    }
    return out
}

/** 폴더들을 트리 순서로 펼친다(깊이 포함). 이름순, 부모가 없거나 순환하면 최상위. */
fun flattenFolders(folders: List<Folder>): List<Pair<Folder, Int>> {
    val ids = folders.map { it.id }.toSet()
    val byParent = folders.groupBy { f -> f.parentId?.takeIf { it in ids && it != f.id } }
    val out = mutableListOf<Pair<Folder, Int>>()
    val seen = hashSetOf<String>()
    fun walk(parent: String?, depth: Int) {
        byParent[parent].orEmpty().sortedBy { it.name.lowercase() }.forEach { f ->
            if (seen.add(f.id)) {
                out += f to depth
                walk(f.id, depth + 1)
            }
        }
    }
    walk(null, 0)
    folders.filter { it.id !in seen }.sortedBy { it.name.lowercase() }.forEach { f ->
        if (seen.add(f.id)) {
            out += f to 0
            walk(f.id, 1)
        }
    }
    return out
}

/** 화면에서 바로 아래 폴더들. [parentId]가 null이면 최상위. */
fun childFolders(folders: List<Folder>, parentId: String?): List<Folder> {
    val ids = folders.map { it.id }.toSet()
    return folders
        .filter { f -> f.parentId?.takeIf { it in ids && it != f.id } == parentId }
        .sortedBy { it.name.lowercase() }
}

/** 최상위부터 [id]까지의 폴더 경로. */
fun folderPath(folders: List<Folder>, id: String?): List<Folder> {
    if (id == null) return emptyList()
    val byId = folders.associateBy { it.id }
    val me = byId[id] ?: return emptyList()
    val ancestors = ancestorIds(id, folders.associate { it.id to it.parentId })
    return (ancestors.reversed().mapNotNull { byId[it] }) + me
}

/** 목록에 함께 보이는 메모 중, 상위 페이지가 같이 보이지 않는 것만(나머지는 상위 페이지 안에서 연다). */
fun topLevel(notes: List<Note>): List<Note> {
    val ids = notes.map { it.id }.toSet()
    return notes.filter { it.parentId == null || it.parentId !in ids || it.parentId == it.id }
}
