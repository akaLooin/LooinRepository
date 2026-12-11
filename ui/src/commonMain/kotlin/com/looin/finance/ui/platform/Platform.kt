package com.looin.finance.ui.platform

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap

/**
 * 화면 코드가 플랫폼(Android·PC·iOS)에 따라 달라지는 부분. 각 앱 진입점이 구현을 넣어 준다.
 */

/** 기기별 작은 설정 저장소(화면 테마 등). Android: SharedPreferences, PC: java.util.prefs. */
interface KeyValueStore {
    fun get(key: String): String?
    fun put(key: String, value: String)
}

/** 메모리 저장소(테스트·미리보기용). */
class InMemoryKeyValueStore : KeyValueStore {
    private val map = mutableMapOf<String, String>()
    override fun get(key: String) = map[key]
    override fun put(key: String, value: String) { map[key] = value }
}

/**
 * 백업 파일 저장·열기. 사용자가 위치를 고르면 콜백으로 쓰기/읽기 함수를 넘겨준다(취소하면 호출 안 함).
 * 실제 입출력은 ViewModel 이 IO 스레드에서 호출한다.
 */
interface FileActions {
    fun saveText(suggestedName: String, kind: FileKind = FileKind.JSON, onTarget: (write: (String) -> Unit) -> Unit)
    fun openText(kind: FileKind = FileKind.JSON, onSource: (read: () -> String) -> Unit)
}

/** 파일 종류: 확장자와 MIME. 백업은 JSON, 거래 내보내기·가져오기는 CSV. */
enum class FileKind(val extension: String, val mime: String, val title: String) {
    JSON("json", "application/json", "백업 파일"),
    CSV("csv", "text/csv", "CSV 파일"),
}

object NoFileActions : FileActions {
    override fun saveText(suggestedName: String, kind: FileKind, onTarget: ((String) -> Unit) -> Unit) = Unit
    override fun openText(kind: FileKind, onSource: (() -> String) -> Unit) = Unit
}

/** 예정 거래 알림 켜기/끄기. 지원하지 않는 플랫폼(PC 등)은 [supported] = false 로 설정 항목을 숨긴다. */
interface ReminderControl {
    val supported: Boolean
    /** 켜져 있는지(화면 갱신용 상태). */
    val enabled: Boolean
    /** 권한이 거부되어 켤 수 없었는지. */
    val permissionDenied: Boolean
    fun setEnabled(on: Boolean)
}

object NoReminders : ReminderControl {
    override val supported = false
    override val enabled = false
    override val permissionDenied = false
    override fun setEnabled(on: Boolean) = Unit
}

/**
 * 자동 백업(Android): 사용자가 고른 폴더에 정기적으로 백업 파일을 쓴다. 지원하지 않으면 [supported] = false.
 */
interface AutoBackupControl {
    val supported: Boolean
    /** 고른 폴더 이름. null 이면 꺼짐. */
    val folderLabel: String?
    /** 마지막 실행 결과 문구(없으면 null). */
    val lastResult: String?
    fun chooseFolder()
    fun disable()
    fun runNow()
}

object NoAutoBackup : AutoBackupControl {
    override val supported = false
    override val folderLabel: String? = null
    override val lastResult: String? = null
    override fun chooseFolder() = Unit
    override fun disable() = Unit
    override fun runNow() = Unit
}

/**
 * 영수증 사진(Android): 촬영하거나 앨범에서 골라 앱 안에 저장하고, 기기 안에서 글자를 읽는다(인터넷 전송 없음).
 * 지원하지 않는 플랫폼은 [supported] = false 로 버튼을 숨긴다.
 */
interface ReceiptScanner {
    val supported: Boolean
    /** [fromCamera] 면 카메라, 아니면 앨범. 사용자가 취소하면 [onResult] 를 부르지 않는다. */
    fun scan(fromCamera: Boolean, onResult: (ReceiptScan) -> Unit)
    /** 저장된 사진(첨부 경로)을 화면에 보일 크기로 읽는다. 없으면 null. */
    fun load(path: String, maxSize: Int = 1200): ImageBitmap?
}

/** 저장된 사진 경로(앱 안 저장소 기준)와 읽은 글자. 글자 읽기에 실패하면 [text] 가 비고 [error] 에 이유. */
data class ReceiptScan(val path: String?, val text: String, val error: String? = null)

object NoReceiptScanner : ReceiptScanner {
    override val supported = false
    override fun scan(fromCamera: Boolean, onResult: (ReceiptScan) -> Unit) = Unit
    override fun load(path: String, maxSize: Int): ImageBitmap? = null
}

/**
 * 은행 앱 스크린샷 글자 읽기(Android): 여러 장을 골라 기기 안에서 글자와 위치를 읽는다. 사진은 앱에 저장하지 않는다.
 */
interface ScreenTextReader {
    val supported: Boolean
    /** 사용자가 취소하면 [onResult] 를 부르지 않는다. 실패하면 pages 가 비고 error 에 이유. */
    fun pick(onResult: (pages: List<com.looin.finance.core.statement.OcrPage>, error: String?) -> Unit)
}

object NoScreenTextReader : ScreenTextReader {
    override val supported = false
    override fun pick(onResult: (List<com.looin.finance.core.statement.OcrPage>, String?) -> Unit) = Unit
}

enum class AppPlatform(val label: String) { ANDROID("Android"), DESKTOP("PC"), IOS("iOS") }

data class AppInfo(val versionName: String, val platform: AppPlatform)

val LocalAppInfo = staticCompositionLocalOf { AppInfo("dev", AppPlatform.ANDROID) }
val LocalFileActions = staticCompositionLocalOf<FileActions> { NoFileActions }
val LocalReminderControl = staticCompositionLocalOf<ReminderControl> { NoReminders }
val LocalAutoBackup = staticCompositionLocalOf<AutoBackupControl> { NoAutoBackup }
val LocalScreenTextReader = staticCompositionLocalOf<ScreenTextReader> { NoScreenTextReader }
val LocalReceiptScanner = staticCompositionLocalOf<ReceiptScanner> { NoReceiptScanner }
