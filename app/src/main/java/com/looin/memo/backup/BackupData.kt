package com.looin.memo.backup

import com.looin.memo.data.Folder
import com.looin.memo.data.Note
import com.looin.memo.data.NoteVersion
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/*
 * 백업 파일 = zip 하나.
 *   looin-backup.json  메모·폴더·버전 기록 전부(휴지통 포함)
 *   attachments/<ref>  첨부 이미지·파일 원본
 * 사람이 열어볼 수 있는 JSON으로 두어, 앱이 없어도 내용을 꺼낼 수 있게 한다.
 * 나중에 PC·iOS 앱도 같은 형식을 읽고 쓴다.
 */
const val BACKUP_FORMAT = 1
const val BACKUP_JSON = "looin-backup.json"
const val BACKUP_ATTACH_DIR = "attachments/"
private const val APP_TAG = "PeneNote"

/** 이름을 바꾸기 전(Looin 메모)에 만든 백업도 읽는다. */
private val KNOWN_TAGS = setOf(APP_TAG, "LooinMemo")

/** 사용자에게 그대로 보여줄 수 있는 메시지를 담은 오류. */
class BackupException(message: String) : Exception(message)

data class BackupData(
    val createdAt: Long,
    val appVersion: String,
    val deviceId: String,
    val notes: List<Note>,
    val folders: List<Folder>,
    val versions: List<NoteVersion>,
)

private val SAFE_REF = Regex("""[A-Za-z0-9._-]+""")

/** 첨부 저장 이름으로 쓸 수 있는지(경로 문자 없음). 백업 파일 속 이름도 이것으로 거른다. */
fun isSafeRef(ref: String): Boolean = SAFE_REF.matches(ref) && ref != "." && ref != ".."

object BackupJson {
    fun encode(d: BackupData): String {
        val root = JSONObject()
        root.put("app", APP_TAG)
        root.put("format", BACKUP_FORMAT)
        root.put("appVersion", d.appVersion)
        root.put("deviceId", d.deviceId)
        root.put("createdAt", d.createdAt)
        root.put("notes", JSONArray().apply {
            d.notes.forEach { n ->
                put(JSONObject().apply {
                    put("id", n.id)
                    put("title", n.title)
                    put("body", n.body)
                    put("folderId", n.folderId ?: JSONObject.NULL)
                    put("parentId", n.parentId ?: JSONObject.NULL)
                    put("pinned", n.pinned)
                    put("createdAt", n.createdAt)
                    put("updatedAt", n.updatedAt)
                    put("deletedAt", n.deletedAt ?: JSONObject.NULL)
                })
            }
        })
        root.put("folders", JSONArray().apply {
            d.folders.forEach { f ->
                put(JSONObject().apply {
                    put("id", f.id)
                    put("name", f.name)
                    put("parentId", f.parentId ?: JSONObject.NULL)
                    put("createdAt", f.createdAt)
                })
            }
        })
        root.put("versions", JSONArray().apply {
            d.versions.forEach { v ->
                put(JSONObject().apply {
                    put("noteId", v.noteId)
                    put("title", v.title)
                    put("body", v.body)
                    put("savedAt", v.savedAt)
                })
            }
        })
        return root.toString()
    }

    fun decode(text: String): BackupData {
        val root = try {
            JSONObject(text)
        } catch (e: JSONException) {
            throw BackupException("백업 파일이 손상됐어요")
        }
        if (root.optString("app") !in KNOWN_TAGS) throw BackupException("페네노트 백업 파일이 아니에요")
        val format = root.optInt("format", -1)
        if (format < 1) throw BackupException("백업 파일이 손상됐어요")
        if (format > BACKUP_FORMAT) throw BackupException("더 새 버전의 앱에서 만든 백업이에요. 앱을 업데이트한 뒤 복원해 주세요")
        try {
            val notes = root.getJSONArray("notes").objects().map { o ->
                Note(
                    id = o.getString("id").also { require(it.isNotBlank()) },
                    title = o.getString("title"),
                    body = o.getString("body"),
                    folderId = o.str("folderId"),
                    pinned = o.optBoolean("pinned", false),
                    createdAt = o.getLong("createdAt"),
                    updatedAt = o.getLong("updatedAt"),
                    deletedAt = if (o.isNull("deletedAt")) null else o.getLong("deletedAt"),
                    parentId = o.str("parentId"),
                )
            }
            val folders = root.optJSONArray("folders")?.objects().orEmpty().map { o ->
                Folder(
                    id = o.getString("id").also { require(it.isNotBlank()) },
                    name = o.getString("name"),
                    parentId = o.str("parentId"),
                    createdAt = o.optLong("createdAt", 0),
                )
            }
            val versions = root.optJSONArray("versions")?.objects().orEmpty().map { o ->
                NoteVersion(noteId = o.getString("noteId"), title = o.getString("title"), body = o.getString("body"), savedAt = o.getLong("savedAt"))
            }
            return BackupData(
                createdAt = root.optLong("createdAt", 0),
                appVersion = root.optString("appVersion"),
                deviceId = root.optString("deviceId"),
                notes = notes,
                folders = folders,
                versions = versions,
            )
        } catch (e: JSONException) {
            throw BackupException("백업 파일이 손상됐어요")
        } catch (e: IllegalArgumentException) {
            throw BackupException("백업 파일이 손상됐어요")
        }
    }

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
    private fun JSONObject.str(key: String): String? = if (isNull(key)) null else getString(key)
}
