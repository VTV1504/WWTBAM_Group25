package vn.group25.dinhtrithuc

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.IOException
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

class ModelFile(private val context: Context) {
    companion object {
        const val NAME = "gemma-4-E2B-it.litertlm"
        const val BYTES = 2481831936L
        const val SHA256 = "3bbd6af6e175fec302cf1a0ebbbf13a0dd15a446215e20abec980042d9f27415"
        const val SOURCE = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/ee5aff3ceb300961612fa38b314dd4ff8dfabea0/$NAME"
    }

    val file = File(context.noBackupFilesDir, NAME)
    val installed get() = file.length() == BYTES

    suspend fun install(uri: Uri?, progress: suspend (Int) -> Unit) {
        val tmp = File(context.noBackupFilesDir, "$NAME.part")
        tmp.delete()
        if (context.noBackupFilesDir.usableSpace < BYTES + 1_000_000_000L)
            throw IOException("Free space required is at least 3.5 GB.")
        val digest = MessageDigest.getInstance("SHA-256")
        try {
            val stream = if (uri != null) context.contentResolver.openInputStream(uri)
                else URL(SOURCE).openConnection().apply {
                    connectTimeout = 20_000
                    readTimeout = 60_000
                }.getInputStream()
            requireNotNull(stream).use { input ->
                tmp.outputStream().buffered().use { out ->
                    val buffer = ByteArray(256 * 1024)
                    var total = 0L
                    var previous = 0
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = input.read(buffer)
                        if (n == -1) break
                        total += n
                        require(total <= BYTES)
                        digest.update(buffer, 0, n)
                        out.write(buffer, 0, n)
                        val percent = (total * 100 / BYTES).toInt()
                        if (percent != previous) {
                            previous = percent
                            progress(percent)
                        }
                    }
                }
            }
            val hex = digest.digest().joinToString("") { "%02x".format(it) }
            require(hex == SHA256 && tmp.length() == BYTES)
            check(tmp.renameTo(file))
        } finally {
            tmp.delete()
        }
    }
}
