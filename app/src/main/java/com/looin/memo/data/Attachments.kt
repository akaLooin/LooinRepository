package com.looin.memo.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.provider.OpenableColumns
import android.util.LruCache
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.looin.memo.backup.isSafeRef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID

/**
 * 첨부한 이미지·파일은 앱 저장소(files/attachments)에 복사해 둔다.
 * 원본을 지우거나 옮겨도 메모의 첨부는 그대로 남는다.
 * 메모에서 블록을 지워도 파일은 지우지 않는다(버전 기록과 되돌리기가 계속 가리킬 수 있게).
 */
object Attachments {
    private val cache = LruCache<String, ImageBitmap>(24)

    private fun dir(ctx: Context) = File(ctx.filesDir, "attachments").apply { mkdirs() }

    fun file(ctx: Context, ref: String): File? =
        if (isSafeRef(ref)) File(dir(ctx), ref) else null

    /** 첨부 폴더 안의 완성된 파일들(쓰는 중인 .part 제외). */
    fun all(ctx: Context): List<File> =
        dir(ctx).listFiles().orEmpty().filter { it.isFile && isSafeRef(it.name) && !it.name.endsWith(".part") }

    /** 앱이 만든 첨부(그림 등)를 쓴다. 다 쓰고 디스크에 기록한 뒤에야 제 이름을 붙인다. */
    fun write(ctx: Context, ref: String, writer: (java.io.OutputStream) -> Unit) {
        val target = file(ctx, ref) ?: throw IOException("잘못된 이름")
        val part = File(dir(ctx), "$ref.part")
        try {
            FileOutputStream(part).use { out ->
                val buffered = java.io.BufferedOutputStream(out)
                writer(buffered)
                buffered.flush()
                out.fd.sync()
            }
            if (!part.renameTo(target)) throw IOException("저장 실패")
        } finally {
            part.delete()
        }
    }

    /** 다른 곳(백업)의 파일을 첨부 폴더로 들인다. 같은 이름이 이미 있으면 그대로 둔다. */
    fun adopt(ctx: Context, ref: String, source: File) {
        val target = file(ctx, ref) ?: return
        if (target.exists()) return
        val part = File(dir(ctx), "$ref.part")
        try {
            source.inputStream().use { src ->
                FileOutputStream(part).use { out ->
                    src.copyTo(out)
                    out.fd.sync()
                }
            }
            if (!part.renameTo(target)) throw IOException("저장 실패")
        } finally {
            part.delete()
        }
    }

    /** [uri]의 내용을 앱 저장소로 복사하고 (표시 이름, 저장 이름)을 돌려준다. */
    suspend fun import(ctx: Context, uri: Uri): Pair<String, String> = withContext(Dispatchers.IO) {
        val resolver = ctx.contentResolver
        val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }?.let(::cleanName)?.ifEmpty { null } ?: "첨부 파일"
        val ext = name.substringAfterLast('.', "").lowercase().filter { it in 'a'..'z' || it in '0'..'9' }.take(10)
            .ifEmpty { MimeTypeMap.getSingleton().getExtensionFromMimeType(resolver.getType(uri)) ?: "" }
        val ref = UUID.randomUUID().toString() + if (ext.isNotEmpty()) ".$ext" else ""
        val target = File(dir(ctx), ref)
        val part = File(dir(ctx), "$ref.part")
        try {
            val input = resolver.openInputStream(uri) ?: throw IOException("열 수 없는 파일")
            input.use { src ->
                FileOutputStream(part).use { out ->
                    src.copyTo(out)
                    out.fd.sync() // 디스크에 다 쓴 뒤에야 메모에 넣는다
                }
            }
            if (!part.renameTo(target)) throw IOException("저장 실패")
        } finally {
            part.delete()
        }
        name to ref
    }

    fun mime(ref: String): String =
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(ref.substringAfterLast('.', "").lowercase()) ?: "*/*"

    fun open(ctx: Context, ref: String) {
        val f = file(ctx, ref)
        if (f == null || !f.exists()) {
            Toast.makeText(ctx, "파일을 찾을 수 없어요", Toast.LENGTH_SHORT).show()
            return
        }
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, mime(ref))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try {
            ctx.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(ctx, "이 파일을 열 수 있는 앱이 없어요", Toast.LENGTH_SHORT).show()
        }
    }

    fun cached(ref: String): ImageBitmap? = cache.get(ref)

    /** 화면에 맞게 줄이고 사진의 회전 정보를 반영해 읽는다. 없거나 깨진 파일이면 null. */
    fun loadImage(ctx: Context, ref: String, maxSide: Int = 1600): ImageBitmap? {
        cache.get(ref)?.let { return it }
        return loadBitmap(ctx, ref, maxSide)?.asImageBitmap()?.also { cache.put(ref, it) }
    }

    /** [loadImage]와 같지만 안드로이드 Bitmap으로(PDF·문서 내보내기용). */
    fun loadBitmap(ctx: Context, ref: String, maxSide: Int): Bitmap? {
        val f = file(ctx, ref)?.takeIf { it.exists() } ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        val bmp = BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return null
        val rotation = runCatching { ExifInterface(f).rotationDegrees }.getOrDefault(0)
        return if (rotation == 0) bmp else
            Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(rotation.toFloat()) }, true)
    }

    fun sizeText(ctx: Context, ref: String): String? {
        val f = file(ctx, ref)?.takeIf { it.exists() } ?: return null
        val b = f.length()
        return when {
            b >= 1024L * 1024 -> String.format("%.1f MB", b / 1024.0 / 1024.0)
            b >= 1024 -> "${b / 1024} KB"
            else -> "$b B"
        }
    }
}
