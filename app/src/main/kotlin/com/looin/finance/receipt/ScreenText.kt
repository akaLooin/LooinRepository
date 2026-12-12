package com.looin.finance.receipt

import android.content.ActivityNotFoundException
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.looin.finance.core.statement.OcrLine
import com.looin.finance.core.statement.OcrPage
import com.looin.finance.ui.platform.ScreenTextReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/** 은행 앱 스크린샷 글자 읽기: 줄마다 글자와 위치. 사진은 메모리에서만 쓰고 저장하지 않는다. */
object ScreenOcr {
    private val recognizer by lazy { TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build()) }
    private const val MIN_WIDTH = 1080

    fun decode(context: Context, uri: Uri): Bitmap {
        val cr = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
        require(bounds.outWidth > 0) { "사진을 읽을 수 없어요" }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= MIN_WIDTH) sample *= 2
        return cr.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
            ?: error("사진을 읽을 수 없어요")
    }

    suspend fun read(bitmap: Bitmap): OcrPage {
        val text: Text? = suspendCancellableCoroutine { cont ->
            recognizer.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener { cont.resume(it) }
                .addOnFailureListener { cont.resume(null) }
        }
        val lines = text?.textBlocks.orEmpty().flatMap { b -> b.lines }.flatMap { l -> split(l) }
        return OcrPage(bitmap.width, bitmap.height, lines)
    }
}

/** 한 줄로 읽혔어도 단어 사이가 크게 벌어져 있으면(왼쪽 이름 ↔ 오른쪽 금액) 나눈다. */
private fun split(l: Text.Line): List<OcrLine> {
    val r = l.boundingBox ?: return emptyList()
    val els = l.elements.filter { it.boundingBox != null }
    if (els.size < 2) return listOf(OcrLine(l.text, r.left, r.top, r.right, r.bottom))
    val gap = (r.bottom - r.top).coerceAtLeast(1) * 2
    val groups = mutableListOf(mutableListOf(els.first()))
    for (e in els.drop(1)) {
        if (e.boundingBox!!.left - groups.last().last().boundingBox!!.right > gap) groups += mutableListOf(e) else groups.last() += e
    }
    return groups.map { g ->
        OcrLine(g.joinToString(" ") { it.text }, g.minOf { it.boundingBox!!.left }, g.minOf { it.boundingBox!!.top },
            g.maxOf { it.boundingBox!!.right }, g.maxOf { it.boundingBox!!.bottom })
    }
}

@Composable
fun rememberAndroidScreenTextReader(): ScreenTextReader {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val holder = remember { arrayOfNulls<(List<OcrPage>, String?) -> Unit>(1) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris ->
        val cb = holder[0] ?: return@rememberLauncherForActivityResult
        if (uris.isEmpty()) return@rememberLauncherForActivityResult // 취소
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    uris.map { uri ->
                        val bmp = ScreenOcr.decode(context, uri)
                        try { ScreenOcr.read(bmp) } finally { bmp.recycle() }
                    }
                }
            }
            result.fold(
                { pages -> cb(pages, if (pages.all { it.lines.isEmpty() }) "글자를 읽지 못했어요. 화면이 잘 보이는 스크린샷인지 확인해 주세요." else null) },
                { cb(emptyList(), it.message ?: "스크린샷을 불러오지 못했어요.") },
            )
        }
    }
    return remember {
        object : ScreenTextReader {
            override val supported = true
            override fun pick(onResult: (List<OcrPage>, String?) -> Unit) {
                holder[0] = onResult
                try {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                } catch (e: ActivityNotFoundException) {
                    onResult(emptyList(), "사진을 고를 앱이 없어요.")
                }
            }
        }
    }
}
