package com.looin.memo.export

import android.content.Context
import android.graphics.Bitmap
import com.looin.memo.data.Attachments
import com.looin.memo.data.BlockType
import com.looin.memo.data.parseBlocks
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class ExportFormat(val label: String, val description: String) {
    Pdf("PDF", "어디서나 같은 모양으로 열리는 문서"),
    Docx("문서 (Word)", "제목·목록·표·이미지를 그대로, 이어서 편집 가능"),
    Xlsx("시트 (Excel)", "메모의 표마다 시트 하나, 나머지는 '본문' 시트"),
    Markdown("마크다운", "다른 메모 앱으로 옮길 때. 첨부가 있으면 zip으로 묶어요"),
    Text("텍스트", "꾸밈 없이 글자만"),
}

/** 지금 편집 중인 메모 한 개를 내보낼 때 필요한 것. */
class ExportRequest(val format: ExportFormat, val title: String, val body: String) {
    private val blocks by lazy { parseBlocks(body) }
    private val zipped get() = format == ExportFormat.Markdown && hasAttachments(blocks)

    val fileName: String
        get() = safeFileName(title, body) + "." + when (format) {
            ExportFormat.Pdf -> "pdf"
            ExportFormat.Docx -> "docx"
            ExportFormat.Xlsx -> "xlsx"
            ExportFormat.Markdown -> if (zipped) "zip" else "md"
            ExportFormat.Text -> "txt"
        }

    val mime: String
        get() = when (format) {
            ExportFormat.Pdf -> "application/pdf"
            ExportFormat.Docx -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            ExportFormat.Xlsx -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            ExportFormat.Markdown -> if (zipped) "application/zip" else "text/markdown"
            ExportFormat.Text -> "text/plain"
        }

    fun write(ctx: Context, out: OutputStream) {
        when (format) {
            ExportFormat.Pdf -> PdfWriter(ctx).write(out, title, blocks)
            ExportFormat.Docx -> Docx.write(out, title, blocks) { ref -> Exporter.image(ctx, ref) }
            ExportFormat.Xlsx -> Xlsx.write(out, title, blocks)
            ExportFormat.Text -> out.write(toPlainText(title, blocks).toByteArray(Charsets.UTF_8))
            ExportFormat.Markdown -> {
                val md = toMarkdown(title, body).toByteArray(Charsets.UTF_8)
                if (!zipped) return out.write(md)
                ZipOutputStream(out).apply {
                    putNextEntry(ZipEntry(safeFileName(title, body) + ".md"))
                    write(md)
                    closeEntry()
                    blocks.filter { it.type == BlockType.Image || it.type == BlockType.File }.map { it.ref }.distinct().forEach { ref ->
                        val f = Attachments.file(ctx, ref)?.takeIf { it.exists() } ?: return@forEach
                        putNextEntry(ZipEntry("attachments/$ref"))
                        f.inputStream().use { it.copyTo(this) }
                        closeEntry()
                    }
                    finish()
                }
            }
        }
    }
}

object Exporter {
    /** 앱 캐시에 파일을 다 만든 뒤 돌려준다. 실패하면 반쯤 만든 파일은 남기지 않는다. */
    fun writeToCache(ctx: Context, req: ExportRequest): File {
        val dir = File(ctx.cacheDir, "exports")
        dir.deleteRecursively() // 지난 내보내기 파일은 지운다(원본 메모와는 무관)
        dir.mkdirs()
        val target = File(dir, req.fileName)
        try {
            FileOutputStream(target).use { req.write(ctx, it) }
        } catch (e: Throwable) {
            target.delete()
            throw e
        }
        return target
    }

    /** Word에 넣을 이미지: 회전을 바로잡고 jpeg(투명하면 png)로. */
    fun image(ctx: Context, ref: String): ExportImage? {
        val bmp = Attachments.loadBitmap(ctx, ref, 2000) ?: return null
        val png = bmp.hasAlpha()
        val bytes = ByteArrayOutputStream().use {
            bmp.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 90, it)
            it.toByteArray()
        }
        return ExportImage(bytes, if (png) "png" else "jpeg", bmp.width, bmp.height)
    }
}
