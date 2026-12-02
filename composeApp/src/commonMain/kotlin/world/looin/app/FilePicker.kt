package world.looin.app

import androidx.compose.runtime.Composable

/** 기기에서 고른 파일. */
class PickedFile(val name: String, val mime: String, val bytes: ByteArray)

/** 파일 고르기 창을 여는 함수를 돌려준다. 고르지 않으면 null. */
@Composable
expect fun rememberFilePicker(onPicked: (PickedFile?) -> Unit): () -> Unit

/**
 * 큰 파일(수백 MB): 내용을 메모리에 다 올리지 않고, 올릴 때 조금씩 읽는다.
 * @param size 원본 크기 (진행률 계산용)
 * @param open 올릴 내용을 여는 함수. zip 이면 대화 글만 골라 다시 압축한 내용이 흘러나온다. onProgress = 원본에서 읽은 바이트
 */
class LargeFile(val name: String, val size: Long, val open: (onProgress: (Long) -> Unit) -> io.ktor.utils.io.ByteReadChannel)

@Composable
expect fun rememberLargeFilePicker(onPicked: (LargeFile?) -> Unit): () -> Unit
