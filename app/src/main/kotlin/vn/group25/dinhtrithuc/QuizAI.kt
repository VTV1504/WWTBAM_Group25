package vn.group25.dinhtrithuc

import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import java.io.Closeable

class QuizAI(path: String, cache: String, threads: Int? = null) : Closeable {
    private val engine = Engine(EngineConfig(modelPath = path, backend = Backend.CPU(threadCount = threads),
        maxNumTokens = 1024, cacheDir = cache))

    fun start() = engine.initialize()

    @Volatile private var interrupt: (() -> Unit)? = null
    fun stop() { runCatching { interrupt?.invoke() } }

    fun reply(prompt: String, maxTokens: Int = 128): String = engine.createConversation(
        ConversationConfig(maxOutputToken = maxTokens)
    ).use { conversation ->
        interrupt = { conversation.cancelProcess() }
        try { conversation.sendMessage(prompt).toString().trim() }
        finally { interrupt = null }
    }

    override fun close() = engine.close()
}
