package com.looin.memo.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.looin.memo.data.Attachments
import com.looin.memo.data.NoteRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

class AutoBackup(val name: String, val file: File, val time: Long, val size: Long)

class RestoreResult(val added: Int, val updated: Int, val keptInHistory: Int, val attachments: Int)

/**
 * 백업 만들기·자동 백업·복원.
 * - 자동 백업: 내용이 바뀐 뒤 앱을 나가면 앱 저장소(files/backups)에 만든다. 사용자가 폴더를 골랐으면 거기에도 사본을 둔다.
 * - 모든 백업은 임시 파일에 다 쓰고 디스크에 확실히 기록한 뒤, 다시 열어 확인하고 나서야 제 이름을 붙인다.
 * - 복원은 지금 상태를 먼저 자동 백업한 다음 합친다(지우지 않음).
 */
class BackupManager(private val ctx: Context, private val repo: NoteRepository) {
    private val prefs = ctx.getSharedPreferences("backup", Context.MODE_PRIVATE)

    /** 백업과 복원이 동시에 돌지 않게 한다. */
    private val lock = Mutex()

    private val dir get() = File(ctx.filesDir, "backups").apply { mkdirs() }

    val deviceId: String
        get() = prefs.getString(KEY_DEVICE, null) ?: UUID.randomUUID().toString().also {
            prefs.edit().putString(KEY_DEVICE, it).apply()
        }

    private val appVersion: String
        get() = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: ""

    val lastBackupAt: Long get() = prefs.getLong(KEY_LAST_AT, 0)

    /** 고른 폴더에 사본을 두지 못했을 때의 안내. 잘 되면 지운다. */
    val folderError: String? get() = prefs.getString(KEY_FOLDER_ERROR, null)

    val folderUri: Uri? get() = prefs.getString(KEY_FOLDER, null)?.let(Uri::parse)

    fun folderName(): String? = folderUri?.let { uri ->
        runCatching { DocumentFile.fromTreeUri(ctx, uri)?.name }.getOrNull() ?: uri.lastPathSegment
    }

    /** 자동 백업 사본을 둘 폴더. null이면 해제. */
    fun setFolder(uri: Uri?) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        folderUri?.let { old -> if (old != uri) runCatching { ctx.contentResolver.releasePersistableUriPermission(old, flags) } }
        if (uri != null) ctx.contentResolver.takePersistableUriPermission(uri, flags)
        prefs.edit().putString(KEY_FOLDER, uri?.toString()).remove(KEY_FOLDER_ERROR).apply()
    }

    fun autoBackups(): List<AutoBackup> =
        dir.listFiles().orEmpty().mapNotNull { f ->
            val t = timeOf(f.name) ?: return@mapNotNull null
            AutoBackup(f.name, f, t, f.length())
        }.sortedByDescending { it.time }

    /** 앱을 나갈 때 부른다. 편집 중이던 내용이 먼저 저장되도록 조금 기다린다. */
    fun autoBackupSoon() {
        repo.scope.launch {
            delay(1500)
            runCatching { autoBackup(force = false) }
        }
    }

    /** 바뀐 것이 있으면(또는 [force]면) 자동 백업을 만든다. 만들었으면 true. */
    suspend fun autoBackup(force: Boolean): Boolean = withContext(Dispatchers.IO + NonCancellable) {
        lock.withLock { autoBackupLocked(force) }
    }

    private suspend fun autoBackupLocked(force: Boolean): Boolean {
        cleanParts()
        val fingerprint = repo.fingerprint()
        val now = System.currentTimeMillis()
        if (!force) {
            if (fingerprint == prefs.getString(KEY_FINGERPRINT, null)) return false
            if (now - lastBackupAt < MIN_INTERVAL_MS) return false
        }
        val name = autoName(now)
        val file = File(dir, name)
        val data = write(file) ?: return false
        if (data.notes.isEmpty() && data.folders.isEmpty()) {
            file.delete() // 아직 메모가 없으면 남길 것도 없다
            return false
        }
        prefs.edit().putString(KEY_FINGERPRINT, fingerprint).putLong(KEY_LAST_AT, now).apply()
        prune(autoBackups().associate { it.name to it.time }) { File(dir, it).delete() }
        copyToFolder(file)
        return true
    }

    /** [uri]에 백업 파일을 만든다(사용자가 고른 위치). */
    suspend fun exportTo(uri: Uri) = withContext(Dispatchers.IO + NonCancellable) {
        lock.withLock {
            val tmp = File(ctx.cacheDir, "backup-export.zip")
            try {
                write(tmp) ?: throw IOException()
                val out = runCatching { ctx.contentResolver.openOutputStream(uri, "wt") }.getOrNull()
                    ?: ctx.contentResolver.openOutputStream(uri)
                    ?: throw IOException("저장 위치를 열 수 없음")
                out.use { o -> tmp.inputStream().use { it.copyTo(o) } }
                prefs.edit().putLong(KEY_LAST_AT, System.currentTimeMillis()).apply()
            } finally {
                tmp.delete()
            }
        }
    }

    /** 백업에서 복원한다. 실패하면 [BackupException](보여줄 메시지)이나 IOException. */
    suspend fun restore(open: () -> InputStream): RestoreResult = withContext(Dispatchers.IO + NonCancellable) {
        lock.withLock {
            val staging = File(ctx.cacheDir, "restore")
            try {
                val contents = (open()).use { BackupZip.read(it, staging) }
                // 복원 전에 지금 상태를 남겨 둔다. 만들지 못하면 복원하지 않는다.
                val hasData = repo.fingerprint().substringBefore(':') != "0"
                if (hasData) {
                    try {
                        autoBackupLocked(force = true)
                    } catch (e: Exception) {
                        throw BackupException("복원 전에 지금 상태를 백업하지 못해서 복원을 멈췄어요")
                    }
                }
                // 첨부를 먼저 들여놓아야 메모가 들어왔을 때 바로 보인다
                var copied = 0
                contents.staged.forEach { (ref, f) ->
                    if (Attachments.file(ctx, ref)?.exists() == false) {
                        Attachments.adopt(ctx, ref, f)
                        copied++
                    }
                }
                val plan = repo.merge(contents.data)
                RestoreResult(plan.added, plan.updated, plan.keptInHistory, copied)
            } finally {
                staging.deleteRecursively()
            }
        }
    }

    /** 지금 상태 전체를 [target]에 쓴다. 다 쓴 뒤 다시 열어 확인하고, 확인되면 제 이름을 붙인다. */
    private suspend fun write(target: File): BackupData? {
        val (notes, folders, versions) = repo.readAll()
        val data = BackupData(System.currentTimeMillis(), appVersion, deviceId, notes, folders, versions)
        val attachments = Attachments.all(ctx).map { it.name to it }
        val part = File(target.path + ".part")
        try {
            FileOutputStream(part).use { out ->
                BackupZip.write(out, BackupJson.encode(data), attachments)
                out.fd.sync()
            }
            val check = part.inputStream().use { BackupZip.read(it, stagingDir = null) }
            if (check.data.notes.size != notes.size || check.attachmentRefs.size != attachments.size) {
                throw IOException("백업 확인 실패")
            }
            target.delete()
            if (!part.renameTo(target)) throw IOException("백업 이름 바꾸기 실패")
        } finally {
            part.delete()
        }
        return data
    }

    /** 사용자가 고른 폴더에도 같은 파일을 둔다. 실패해도 앱 안의 백업은 그대로 있다. */
    private fun copyToFolder(file: File) {
        val uri = folderUri ?: return
        val error = runCatching {
            val tree = DocumentFile.fromTreeUri(ctx, uri)?.takeIf { it.canWrite() } ?: error("폴더 권한 없음")
            val doc = tree.createFile("application/zip", file.name) ?: error("파일을 만들 수 없음")
            try {
                (ctx.contentResolver.openOutputStream(doc.uri) ?: error("열 수 없음")).use { o ->
                    file.inputStream().use { it.copyTo(o) }
                }
            } catch (e: Exception) {
                doc.delete() // 반쯤 쓴 사본은 남기지 않는다
                throw e
            }
            val ours = tree.listFiles().mapNotNull { f -> f.name?.let { n -> timeOf(n)?.let { t -> n to (f to t) } } }.toMap()
            prune(ours.mapValues { it.value.second }) { ours[it]?.first?.delete() }
        }.exceptionOrNull()
        prefs.edit().apply {
            if (error == null) remove(KEY_FOLDER_ERROR)
            else putString(KEY_FOLDER_ERROR, "고른 폴더에 백업 사본을 저장하지 못했어요. 폴더를 다시 골라 주세요")
        }.apply()
    }

    private fun prune(times: Map<String, Long>, delete: (String) -> Unit) {
        val tz = TimeZone.getDefault()
        backupsToDelete(times) { t -> (t + tz.getOffset(t)) / DAY_MS }.forEach(delete)
    }

    private fun cleanParts() {
        dir.listFiles().orEmpty().filter { it.name.endsWith(".part") }.forEach { it.delete() }
    }

    companion object {
        private const val KEY_DEVICE = "deviceId"
        private const val KEY_LAST_AT = "lastBackupAt"
        private const val KEY_FINGERPRINT = "fingerprint"
        private const val KEY_FOLDER = "folderUri"
        private const val KEY_FOLDER_ERROR = "folderError"
        private const val MIN_INTERVAL_MS = 10 * 60 * 1000L
        private const val DAY_MS = 24 * 60 * 60 * 1000L
        private const val PREFIX = "PeneNote-auto-"
        /** 이름을 바꾸기 전의 자동 백업(LooinMemo-auto-…)도 목록·정리에 포함한다. */
        private val NAME = Regex("""(?:PeneNote|LooinMemo)-auto-(\d{8}-\d{6})\.zip""")

        private fun format() = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US)

        fun autoName(time: Long) = PREFIX + format().format(Date(time)) + ".zip"

        fun timeOf(name: String): Long? =
            NAME.matchEntire(name)?.let { runCatching { format().parse(it.groupValues[1])?.time }.getOrNull() }

        /** 직접 저장할 때 제안하는 파일 이름. */
        fun exportName(time: Long = System.currentTimeMillis()) =
            "페네노트-백업-" + SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US).format(Date(time)) + ".zip"
    }
}
