package vn.group25.dinhtrithuc

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.*
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*

class Studio(app: Application) : AndroidViewModel(app) {
    private val bank = app.assets.open("questions.txt").bufferedReader().use { it.readLines() }
    private val model = ModelFile(app)
    private val prefs = app.getSharedPreferences("studio", 0)
    private var ai: GemmaClient? = null
    private var drafting: Job? = null
    private var answering: Job? = null
    private var transfer: Job? = null
    private var drafted = 0
    var game by mutableStateOf(Game(newDeck(bank)))
        private set
    var muted by mutableStateOf(prefs.getBoolean("mute", false))
        private set
    var ready by mutableStateOf(false)
        private set
    var busy by mutableStateOf(false)
        private set
    var message by mutableStateOf(if (model.installed) "Model installed" else "Model not installed")
        private set
    val installed get() = model.installed
    val supported = android.os.Build.SUPPORTED_ABIS.any { it == "arm64-v8a" || it == "x86_64" }
    val downloading get() = transfer?.isActive == true

    var tutorial by mutableStateOf(prefs.getBoolean("tutorial", true))
        private set
    var online by mutableStateOf(false)
        private set
    var elapsed by mutableIntStateOf(0)
        private set
    var loadingProgress by mutableFloatStateOf(0f)
        private set
    var dialogue by mutableStateOf(listOf<Remark>())
        private set
    fun toggle() {
        tutorial = !tutorial
        prefs.edit { putBoolean("tutorial", tutorial) }
    }
    fun play(web: Boolean) {
        if (game.phase != Phase.HOME || (web && !ready)) return
        loadingProgress = 0f
        online = web
        game = game.copy(phase = if (tutorial) Phase.RULES else Phase.LOADING)
        draft()
    }

    fun mute() {
        muted = !muted
        prefs.edit { putBoolean("mute", muted) }
    }

    fun install(uri: Uri? = null) {
        if (busy || installed || !supported) return
        busy = true
        message = "Preparing…"
        transfer = viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    model.install(uri) { withContext(Dispatchers.Main) { message = "Installing · $it%" } }
                }
            } catch (e: CancellationException) {
                message = "Download cancelled"
                throw e
            } catch (e: Exception) {
                message = when {
                    e.message?.startsWith("Free space") == true -> e.message!!
                    e is IllegalArgumentException -> "The file does not match this version of Gemma."
                    else -> "Installation failed. Check your connection and storage or import the model file."
                }
                return@launch
            } finally {
                busy = false
            }
            enable()
        }
    }

    fun cancelDownload() = transfer?.cancel()

    fun enable() {
        if (!installed || busy || ready || !supported) return
        busy = true
        message = "Starting Gemma…"
        val client = GemmaClient(getApplication()) { modelFailed() }
        ai = client
        viewModelScope.launch {
            val started = client.start()
            if (ai !== client) return@launch
            if (!started) {
                modelFailed()
                return@launch
            }
            ready = true
            busy = false
            message = "Gemma is ready"
            prefs.edit { putBoolean("enabled", true) }
            draft()
        }
    }

    private fun modelFailed() {
        ready = false
        busy = false
        drafting?.cancel()
        answering?.cancel()
        ai?.close()
        ai = null
        online = false
        message = "Gemma stopped. Using the question bank. You can retry from the main menu."
        prefs.edit { putBoolean("enabled", false) }
    }

    fun disable() {
        if (!ready) return
        ready = false
        drafting?.cancel()
        ai?.close()
        ai = null
        prefs.edit { putBoolean("enabled", false) }
        message = "Gemma is off"
        reset()
    }

    private suspend fun reply(prompt: String) = ai?.reply(prompt).orEmpty()

    // Only update unseen questions. A late completion may never change a visible prompt.
    private fun draft() {
        if (!ready || (game.phase == Phase.HELP && !canClose) || game.phase in listOf(Phase.INTRO,Phase.HOME,Phase.END) || drafting?.isActive == true) return
        drafting = viewModelScope.launch {
            while (ready && drafted < minOf(15,game.number + 1) && game.phase != Phase.END) {
                val visible = game.phase !in listOf(Phase.INTRO, Phase.HOME, Phase.RULES, Phase.LOADING, Phase.MOVE)
                if (drafted + 1 < game.number || (visible && drafted + 1 == game.number)) {
                    drafted++
                    continue
                }
                val index = drafted
                val seed = game.deck[index]
                val page = if (online) {
                    val query = reply(Research.queryPrompt(seed))
                    withContext(Dispatchers.IO) { runCatching { Research.search(seed,query) }.getOrNull() }
                } else null
                val prompt = page?.prompt(seed,index+1) ?: Prompts.compose(seed,index+1)
                val raw = reply(prompt)
                val result = Prompts.parseQuestion(seed, raw, if (page == null) index + 1 else 0)
                    ?.takeIf { Prompts.verified(it, reply(Prompts.verify(it))) }
                val unseen = game.phase in listOf(Phase.INTRO, Phase.HOME, Phase.RULES, Phase.LOADING, Phase.MOVE)
                if (result != null && (index + 1 > game.number || (unseen && index + 1 == game.number)) &&
                    game.deck.none { it.text.equals(result.text, true) }) {
                    game = game.copy(deck = game.deck.toMutableList().apply { set(index, result) })
                }
                drafted++
                yield()
            }
        }
    }

    fun reset() {
        drafting?.cancel()
        answering?.cancel()
        online = false
        drafted = 0
        game = Game(newDeck(bank), Phase.HOME)
        draft()
    }

    fun next() {
        if (game.phase == Phase.END) return reset()
        if (game.phase == Phase.HELP && !canClose) return
        if (game.phase == Phase.HELP) {
            answering?.cancel()
            draft()
        }
        val leavingIntro = game.phase == Phase.INTRO
        val previous = game.number
        game = game.next()
        // Avoid competing with the video decoder during cold model initialization.
        if (leavingIntro && installed && prefs.getBoolean("enabled", true)) enable()
        if (game.phase == Phase.END) drafting?.cancel()
        else if (game.number != previous) draft()
    }

    fun cancel() {
        if (game.phase == Phase.RULES) return reset()
        if (game.phase == Phase.HELP && !canClose) return
        if (game.phase == Phase.HELP) {
            answering?.cancel()
            draft()
        }
        game = game.cancel()
    }
    fun choose(i: Int) { game = game.select(i) }
    fun walk() { game = game.walk() }

    fun use(h: Help) {
        val request = game.use(h)
        if (request == game) return
        elapsed = 0
        dialogue = emptyList()
        game = request
        pending = null
        if (h != Help.HALF) drafting?.cancel()
        preparedRemarks.clear()
        if (h == Help.FRIEND || h == Help.WISE) prepareRemarks()
    }

    fun updateLoading(position: Int, duration: Int) {
        if (duration > 0) loadingProgress = (position.toFloat() / duration).coerceIn(0f,1f)
    }

    val canClose get() = game.help == Help.HALF || game.advice != null

    private var pending: Advice? = null
    private val preparedRemarks = mutableMapOf<Int, String>()

    // A slow response can still be useful at the next boundary. Never change a published line.
    private fun prepareRemarks() {
        val client = ai?.takeIf { ready } ?: return
        val request = game
        answering = viewModelScope.launch {
            for (turn in 0..2) {
                if (turn < dialogue.size || turn in preparedRemarks) continue
                val prior = dialogue.map { it.words } + preparedRemarks.values
                val start = android.os.SystemClock.elapsedRealtime()
                val raw = client.remark(request.dialoguePrompt(turn, prior))
                ensureActive()
                if (game.help != request.help || canClose || dialogue.size >= 3) return@launch
                val line = request.validRemark(raw, turn)?.takeUnless { text ->
                    prior.any { it.equals(text, ignoreCase = true) }
                }
                // Never move the answer-bearing third turn forward, even if a clue was rejected.
                if (line != null) preparedRemarks[maxOf(turn, dialogue.size)] = line
                android.util.Log.d("QuizCall", "${request.help} request=${turn+1} " +
                    "generationMs=${android.os.SystemClock.elapsedRealtime()-start} accepted=${line != null}")
            }
        }
    }

    fun tick(ms: Int, finished: Boolean = false) {
        val h = game.help ?: return
        if (h == Help.HALF || canClose) return
        val before = elapsed
        elapsed = maxOf(elapsed, ms)
        val time = elapsed - h.delayMs
        val poll = h == Help.POLL
        val ending = finished || (!poll && time >= 30000)
        if (!poll) {
            while (dialogue.size < 3 && (ending || time >= dialogue.size * 10000)) {
                val turn = dialogue.size
                val line = preparedRemarks.remove(turn)
                if (line != null) pending = game.fallback().copy(ai = true)
                dialogue = dialogue + Remark(line ?: game.hintLine(turn), turn * 10000)
                android.util.Log.d("QuizCall", "$h turn=${turn+1} at=${time}ms model=${line != null}")
                if (dialogue.size == 3) answering?.cancel()
            }
        }
        if (ending) {
            answering?.cancel()
            game = game.copy(advice = pending ?: game.fallback())
            pending = null
            draft()
        } else if (poll && before < h.delayMs && time >= 0 && ready) {
            val request = game
            answering = viewModelScope.launch {
                pending = Prompts.parseAdvice(request, reply(Prompts.ask(request)))
            }
        }
    }

    override fun onCleared() {
        ai?.close()
    }
}
