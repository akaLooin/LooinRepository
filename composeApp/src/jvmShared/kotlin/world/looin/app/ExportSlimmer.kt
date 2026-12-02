package world.looin.app

import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.jvm.javaio.toOutputStream
import io.ktor.utils.io.writer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import java.io.FilterInputStream
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * ChatGPT 데이터 내보내기 zip 은 사진·음성·첨부 때문에 수백 MB 가 되지만, 필요한 건 대화 글(conversations*.json) 뿐이다.
 * zip 을 읽으면서 대화 글만 골라 새 zip 으로 다시 압축해 바로 흘려보낸다 — 원본 전체를 메모리나 디스크에 올리지 않는다.
 * (Android 와 PC 앱이 같은 코드를 쓴다: build.gradle.kts 에서 이 폴더를 두 플랫폼에 함께 넣는다.)
 */
object ExportSlimmer {
    fun isConversationFile(entryName: String): Boolean {
        val n = entryName.substringAfterLast('/')
        return n.startsWith("conversations") && n.endsWith(".json")
    }

    /**
     * @param name 원본 파일 이름 (.zip 이면 골라내기, .json 이면 그대로)
     * @param open 원본 파일을 여는 함수
     * @param onProgress 원본에서 지금까지 읽은 바이트 수
     */
    fun channel(name: String, open: () -> InputStream, onProgress: (Long) -> Unit): ByteReadChannel =
        CoroutineScope(Dispatchers.IO).writer {
            val src = CountingStream(open(), onProgress)
            channel.toOutputStream().use { out ->
                if (name.endsWith(".json", ignoreCase = true)) {
                    src.use { it.copyTo(out, 256 * 1024) }
                } else {
                    var found = false
                    ZipInputStream(src).use { zin ->
                        ZipOutputStream(out).use { zout ->
                            while (true) {
                                val e = zin.nextEntry ?: break
                                if (!e.isDirectory && isConversationFile(e.name)) {
                                    found = true
                                    zout.putNextEntry(ZipEntry(e.name.substringAfterLast('/')))
                                    zin.copyTo(zout, 256 * 1024)
                                    zout.closeEntry()
                                }
                            }
                        }
                    }
                    require(found) { "zip 안에 conversations.json 이 없어요. ChatGPT '데이터 내보내기' 파일이 맞는지 확인해 주세요" }
                }
            }
        }.channel

    private class CountingStream(input: InputStream, private val onProgress: (Long) -> Unit) : FilterInputStream(input) {
        private var total = 0L
        private var lastReport = 0L
        private fun count(n: Int) {
            if (n <= 0) return
            total += n
            if (total - lastReport >= 512 * 1024) { lastReport = total; onProgress(total) }
        }
        override fun read(): Int = super.read().also { if (it >= 0) count(1) }
        override fun read(b: ByteArray, off: Int, len: Int): Int = super.read(b, off, len).also { count(it) }
    }
}
