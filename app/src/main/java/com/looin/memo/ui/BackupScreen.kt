package com.looin.memo.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.looin.memo.MemoViewModel
import com.looin.memo.backup.AutoBackup

/** 복원할 대상: 사용자가 고른 파일 또는 앱 안의 자동 백업. */
private sealed interface RestoreSource {
    data class FromUri(val uri: Uri) : RestoreSource
    data class FromAuto(val item: AutoBackup) : RestoreSource
}

@Composable
fun BackupScreen(vm: MemoViewModel) {
    val ctx = LocalContext.current
    var confirm by remember { mutableStateOf<RestoreSource?>(null) }

    val saveFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) vm.exportBackup(uri)
    }
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) confirm = RestoreSource.FromUri(uri)
    }
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) vm.setBackupFolder(uri)
    }

    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = vm::back) { Text("‹ 내 메모", color = Ink) }
        }
        LazyColumn(
            Modifier.fillMaxSize().navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text("백업 및 복원", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Ink)
                Text(
                    "메모는 쓰는 즉시 이 휴대폰에 저장돼요. 백업은 휴대폰을 잃어버리거나 바꿀 때를 위한 사본이에요.",
                    color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp),
                )
            }

            item {
                vm.backupBusy?.let { busy ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(Modifier.height(18.dp), strokeWidth = 2.dp, color = AccentDark)
                        Text(busy, color = Ink)
                    }
                }
                vm.backupMessage?.let { msg ->
                    Surface(color = AccentSoft, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(msg, color = Ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
                            TextButton(onClick = { vm.backupMessage = null }) { Text("닫기", color = AccentText) }
                        }
                    }
                }
            }

            item {
                Card("자동 백업") {
                    Text(
                        "내용이 바뀐 뒤 앱을 나가면 자동으로 백업해요. 최근 5개와 최근 14일 동안 하루에 하나씩 보관해요.",
                        color = Muted, fontSize = 13.sp,
                    )
                    Text(
                        if (vm.lastBackupAt > 0) "마지막 백업: ${formatWhen(vm.lastBackupAt)}" else "아직 백업이 없어요",
                        color = Ink, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp),
                    )
                    PrimaryButton("지금 백업하기", enabled = vm.backupBusy == null) { vm.backupNow() }
                    HorizontalDivider(color = Line, modifier = Modifier.padding(vertical = 12.dp))
                    Text("사본을 둘 폴더", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text(
                        "앱을 지우거나 휴대폰이 고장 나면 앱 안의 백업도 사라져요. 폴더를 고르면 자동 백업할 때마다 그곳에도 사본을 둬요. " +
                            "SD카드나 클라우드와 동기화되는 폴더를 고르면 더 안전해요.",
                        color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp),
                    )
                    Text(
                        vm.backupFolderName?.let { "지금 폴더: $it" } ?: "고른 폴더 없음",
                        color = if (vm.backupFolderName != null) AccentText else Muted,
                        fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp),
                    )
                    vm.backupFolderError?.let { Text(it, color = Color(0xFFC62828), fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp)) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                        SecondaryButton(if (vm.backupFolderName == null) "폴더 고르기" else "폴더 바꾸기", vm.backupBusy == null) {
                            pickFolder.launch(null)
                        }
                        if (vm.backupFolderName != null) {
                            SecondaryButton("사용 안 함", vm.backupBusy == null) { vm.setBackupFolder(null) }
                        }
                    }
                }
            }

            item {
                Card("백업 파일") {
                    Text(
                        "첨부 이미지와 파일까지 모두 담은 백업 파일(.zip) 하나를 만들어요. 새 휴대폰이나 나중에 나올 PC·iPhone 앱에서 그대로 복원할 수 있어요.",
                        color = Muted, fontSize = 13.sp,
                    )
                    PrimaryButton("백업 파일로 저장", enabled = vm.backupBusy == null) { saveFile.launch(vm.exportBackupName()) }
                    SecondaryButton("백업 파일에서 복원", vm.backupBusy == null, Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        openFile.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
                    }
                }
            }

            item {
                Text("앱 안의 자동 백업", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.padding(top = 8.dp))
                if (vm.autoBackupList.isEmpty()) {
                    Text("아직 없어요.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
                }
            }
            items(vm.autoBackupList, key = { it.name }) { item ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(formatWhen(item.time), color = Ink, fontSize = 15.sp)
                        Text(sizeText(item.size), color = Muted, fontSize = 12.sp)
                    }
                    TextButton(enabled = vm.backupBusy == null, onClick = { shareBackup(ctx, item) }) { Text("보내기", color = Muted) }
                    TextButton(enabled = vm.backupBusy == null, onClick = { confirm = RestoreSource.FromAuto(item) }) { Text("복원", color = AccentText) }
                }
                HorizontalDivider(color = Line)
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    confirm?.let { source ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("이 백업에서 복원할까요?") },
            text = {
                Text(
                    "지금 있는 메모는 지우지 않아요.\n" +
                        "• 백업에만 있는 메모는 다시 추가해요.\n" +
                        "• 양쪽에 다 있으면 더 최근 내용을 남기고, 다른 쪽 내용은 버전 기록에 보관해요.\n" +
                        "• 복원하기 직전에 지금 상태를 자동으로 백업해 둬요.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    when (source) {
                        is RestoreSource.FromUri -> vm.restoreFromUri(source.uri)
                        is RestoreSource.FromAuto -> vm.restoreFromAuto(source.item)
                    }
                }) { Text("복원", color = AccentText) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("취소") } },
        )
    }
}

@Composable
private fun Card(title: String, content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, Line), color = Color.White, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.padding(bottom = 6.dp))
            content()
        }
    }
}

@Composable
private fun PrimaryButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Ink),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
    ) { Text(label, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun SecondaryButton(label: String, enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, Line),
        modifier = modifier,
    ) { Text(label, color = Ink) }
}

private fun sizeText(bytes: Long): String = when {
    bytes >= 1024L * 1024 -> String.format("%.1f MB", bytes / 1024.0 / 1024.0)
    bytes >= 1024 -> "${bytes / 1024} KB"
    else -> "$bytes B"
}

/** 자동 백업 파일을 다른 앱(드라이브, 메일 등)으로 보낸다. */
private fun shareBackup(ctx: android.content.Context, item: AutoBackup) {
    val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", item.file)
    val send = Intent(Intent.ACTION_SEND)
        .setType("application/zip")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(item.name, uri)
    try {
        ctx.startActivity(Intent.createChooser(send, "백업 보내기"))
    } catch (_: ActivityNotFoundException) {
    }
}
