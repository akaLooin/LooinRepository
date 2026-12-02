package world.looin.app.debug

import io.ktor.utils.io.jvm.javaio.toByteReadChannel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import world.looin.shared.LooinApi
import java.io.File

/** 개발용: 앱과 같은 코드로 큰 가져오기 파일을 흘려 올리고 진행 상황을 지켜본다. */
fun main(args: Array<String>) = runBlocking {
    val (url, token, path) = args
    val f = File(path)
    val api = LooinApi(url, token)
    val t0 = System.currentTimeMillis()
    val job = api.importChatGpt(f.name, f.length()) { f.inputStream().toByteReadChannel() }
    println("uploaded ${f.length() / 1_000_000}MB in ${(System.currentTimeMillis() - t0) / 1000.0}s → ${job.phase}")
    repeat(120) {
        val j = api.importStatus() ?: return@repeat
        println("${j.phase} conversations=${j.conversations} userMessages=${j.userMessages} chunks=${j.done}/${j.total} err=${j.error}")
        if (j.phase == "DONE" || j.phase == "FAILED") { api.close(); return@runBlocking }
        delay(1000)
    }
    api.close()
}
