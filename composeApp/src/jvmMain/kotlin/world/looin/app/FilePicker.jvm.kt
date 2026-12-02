package world.looin.app

import io.ktor.utils.io.jvm.javaio.toByteReadChannel
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import java.awt.FileDialog
import java.awt.Frame
import java.nio.file.Files

@Composable
actual fun rememberFilePicker(onPicked: (PickedFile?) -> Unit): () -> Unit {
    val callback by rememberUpdatedState(onPicked)
    return remember {
        {
            val dialog = FileDialog(null as Frame?, "파일 첨부", FileDialog.LOAD)
            dialog.isVisible = true
            val f = dialog.files.firstOrNull()
            callback(f?.let { PickedFile(it.name, runCatching { Files.probeContentType(it.toPath()) }.getOrNull() ?: "", it.readBytes()) })
        }
    }
}

@Composable
actual fun rememberLargeFilePicker(onPicked: (LargeFile?) -> Unit): () -> Unit {
    val callback by rememberUpdatedState(onPicked)
    return remember {
        {
            val dialog = FileDialog(null as Frame?, "ChatGPT 내보내기 파일 고르기", FileDialog.LOAD)
            dialog.isVisible = true
            val f = dialog.files.firstOrNull()
            callback(f?.let { file -> LargeFile(file.name, file.length()) { file.inputStream().toByteReadChannel() } })
        }
    }
}
