package world.looin.app

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext

@Composable
actual fun rememberFilePicker(onPicked: (PickedFile?) -> Unit): () -> Unit {
    val context = LocalContext.current
    val callback by rememberUpdatedState(onPicked)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) { callback(null); return@rememberLauncherForActivityResult }
        val cr = context.contentResolver
        var name = "file"
        cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) name = c.getString(0) ?: name
        }
        val bytes = runCatching { cr.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
        callback(bytes?.let { PickedFile(name, cr.getType(uri) ?: "", it) })
    }
    return { launcher.launch(arrayOf("*/*")) }
}

@Composable
actual fun rememberLargeFilePicker(onPicked: (LargeFile?) -> Unit): () -> Unit {
    val context = LocalContext.current
    val callback by rememberUpdatedState(onPicked)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) { callback(null); return@rememberLauncherForActivityResult }
        val cr = context.contentResolver
        var name = "export.zip"
        var size = -1L
        cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                name = c.getString(0) ?: name
                if (!c.isNull(1)) size = c.getLong(1)
            }
        }
        callback(LargeFile(name, size) { progress ->
            ExportSlimmer.channel(name, { cr.openInputStream(uri) ?: error("파일을 열 수 없어요") }, progress)
        })
    }
    return { launcher.launch(arrayOf("application/zip", "application/json", "application/octet-stream", "*/*")) }
}
