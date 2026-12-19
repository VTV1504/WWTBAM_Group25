package vn.group25.dinhtrithuc

import android.app.Service
import android.content.*
import android.os.*
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.Executors

private const val LOAD = 1
private const val GENERATE = 2
private const val CANCEL = 3
private const val FAILURE = 4
private const val REMARK = 5
private const val DISCUSS = 6

/** The native runtime lives only in :gemma. A failed worker must never take down the board. */
class GemmaService : Service() {
    private val executor = Executors.newSingleThreadExecutor()
    @Volatile private var engine: QuizAI? = null
    @Volatile private var active = 0
    @Volatile private var cancelledThrough = 0

    private val endpoint = Messenger(Handler(Looper.getMainLooper()) { message ->
        // Copy fields now. Android recycles the message after this callback.
        val id = message.arg1
        val operation = message.what
        val target = message.replyTo
        val prompt = message.data.getString("text").orEmpty()
        if (operation == CANCEL) {
            cancelledThrough = maxOf(cancelledThrough, id)
            if (active == id) engine?.stop()
        } else if (target != null && !executor.isShutdown) {
            executor.execute {
                active = id
                try {
                    if (id <= cancelledThrough) return@execute
                    try {
                        Process.setThreadPriority(if (operation == REMARK || operation == DISCUSS) Process.THREAD_PRIORITY_DEFAULT
                            else Process.THREAD_PRIORITY_BACKGROUND)
                    } catch (_: SecurityException) {
                        // Devices that restrict priority changes can still run inference.
                    }
                    val result = if (operation == LOAD) {
                        if (engine == null) {
                            val threads = if (Build.SUPPORTED_ABIS.firstOrNull() == "x86_64") 1 else 2
                            engine = QuizAI(ModelFile(this).file.absolutePath, cacheDir.absolutePath, threads)
                            engine!!.start()
                            Log.i("GemmaService", "Model ready on $threads CPU thread(s)")
                        }
                        "ready"
                    } else checkNotNull(engine).reply(prompt, when (operation) {
                        REMARK -> 32
                        DISCUSS -> 52
                        else -> 128
                    })
                    if (id > cancelledThrough) respond(target, id, operation, result)
                } catch (error: Throwable) {
                    if (id > cancelledThrough) {
                        Log.e("GemmaService", "Model operation failed", error)
                        respond(target, id, FAILURE, "")
                    }
                } finally {
                    active = 0
                }
            }
        }
        true
    })

    private fun respond(target: Messenger, id: Int, operation: Int, result: String) {
        try {
            target.send(Message.obtain(null, operation, id, 0).apply {
                data = Bundle().apply { putString("text", result) }
            })
        } catch (_: RemoteException) { /* The activity has gone away. */ }
    }

    override fun onBind(intent: Intent) = endpoint.binder

    override fun onDestroy() {
        cancelledThrough = Int.MAX_VALUE
        engine?.stop()
        executor.execute { runCatching { engine?.close() }; engine = null }
        executor.shutdown()
        super.onDestroy()
    }
}

/** Main-thread client. Only one generation is in flight, with matching request IDs for late replies. */
class GemmaClient(private val context: Context, private val unavailable: () -> Unit) : ServiceConnection {
    private var bound = false
    private val connected = CompletableDeferred<Messenger?>()
    private var remote: Messenger? = null
    private var serial = 0
    private var pending: CompletableDeferred<String?>? = null
    private val callback = Messenger(Handler(Looper.getMainLooper()) { response ->
        if (response.arg1 == serial && pending != null) {
            if (response.what == FAILURE) fail()
            else pending?.complete(response.data.getString("text"))
        }
        true
    })

    override fun onServiceConnected(name: ComponentName, binder: IBinder) {
        if (!bound) return
        remote = Messenger(binder)
        connected.complete(remote)
    }
    override fun onServiceDisconnected(name: ComponentName) = fail()
    override fun onBindingDied(name: ComponentName) = fail()
    override fun onNullBinding(name: ComponentName) = fail()

    suspend fun start(): Boolean {
        bound = runCatching {
            context.bindService(Intent(context,GemmaService::class.java), this, Context.BIND_AUTO_CREATE)
        }.getOrDefault(false)
        if (!bound || withTimeoutOrNull(15000) { connected.await() } == null) return false
        // The first load may also build the on-device weights cache.
        return request(LOAD, "", 240000L) == "ready"
    }

    suspend fun reply(prompt: String) = request(GENERATE,prompt,90000L).orEmpty()
    suspend fun remark(prompt: String, discuss: Boolean = false) = request(if (discuss) DISCUSS else REMARK,prompt,90000L).orEmpty()

    private suspend fun request(op: Int, prompt: String, timeout: Long): String? {
        val server = remote ?: return null
        val id = ++serial
        val result = CompletableDeferred<String?>()
        pending = result
        try {
            server.send(Message.obtain(null, op, id, 0).apply {
                replyTo = this@GemmaClient.callback
                data = Bundle().apply { putString("text",prompt) }
            })
            val answer = withTimeoutOrNull(timeout) { result.await() }
            if (answer == null) fail()
            return answer
        } catch (_: RemoteException) {
            fail()
            return null
        } finally {
            if (!result.isCompleted) {
                runCatching { server.send(Message.obtain(null,CANCEL,id,0)) }
            }
            if (pending === result) pending = null
        }
    }

    private fun fail() {
        if (!bound) return
        Log.w("GemmaClient","Gemma unavailable. Continuing with local questions.")
        close()
        unavailable()
    }

    fun close() {
        if (bound) {
            bound = false
            context.unbindService(this)
        }
        remote = null
        connected.complete(null)
        pending?.complete(null)
        pending = null
    }
}
