package com.looin.memo.backup

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class BackupContents(
    val data: BackupData,
    /** 백업 속 첨부 이름들. */
    val attachmentRefs: Set<String>,
    /** 꺼내 둔 첨부(ref → 임시 파일). 꺼내지 않고 확인만 했으면 비어 있다. */
    val staged: Map<String, File>,
)

object BackupZip {
    /** [out]에 백업을 쓴다. [out]은 닫지 않는다(호출한 쪽이 디스크에 확실히 쓴 뒤 닫도록). */
    fun write(out: OutputStream, json: String, attachments: List<Pair<String, File>>) {
        val buffered = BufferedOutputStream(out)
        val zip = ZipOutputStream(buffered)
        zip.putNextEntry(ZipEntry(BACKUP_JSON))
        zip.write(json.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
        attachments.forEach { (ref, file) ->
            zip.putNextEntry(ZipEntry(BACKUP_ATTACH_DIR + ref))
            file.inputStream().use { it.copyTo(zip) }
            zip.closeEntry()
        }
        zip.finish()
        buffered.flush()
    }

    /**
     * 백업을 읽는다. [stagingDir]가 있으면 첨부를 거기에 꺼내 두고, null이면 확인만 한다.
     * 이상한 이름의 항목(../ 등)은 건너뛴다.
     */
    fun read(input: InputStream, stagingDir: File?): BackupContents {
        stagingDir?.apply { deleteRecursively(); mkdirs() }
        var json: String? = null
        val refs = linkedSetOf<String>()
        val staged = linkedMapOf<String, File>()
        try {
            ZipInputStream(BufferedInputStream(input)).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    when {
                        entry.isDirectory -> Unit
                        entry.name == BACKUP_JSON -> json = zip.readBytes().toString(Charsets.UTF_8)
                        entry.name.startsWith(BACKUP_ATTACH_DIR) -> {
                            val ref = entry.name.removePrefix(BACKUP_ATTACH_DIR)
                            if (isSafeRef(ref)) {
                                if (stagingDir != null) {
                                    val f = File(stagingDir, ref)
                                    f.outputStream().use { zip.copyTo(it) }
                                    staged[ref] = f
                                } else {
                                    val buf = ByteArray(8192)
                                    while (zip.read(buf) >= 0) Unit // 끝까지 읽어야 손상을 알아챈다
                                }
                                refs += ref
                            }
                        }
                    }
                }
            }
        } catch (e: IOException) {
            throw BackupException("백업 파일이 손상됐거나 끝까지 읽을 수 없어요")
        }
        val text = json ?: throw BackupException("LooinMemo 백업 파일이 아니에요")
        return BackupContents(BackupJson.decode(text), refs, staged)
    }
}
