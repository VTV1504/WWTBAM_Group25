package vn.group25.dinhtrithuc

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import androidx.compose.runtime.*
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*

class Studio(app: Application) : AndroidViewModel(app) {
    private val bank = app.assets.open("questions.txt").bufferedReader().use { QuestionBank(it.readLines()) }
    private val model = ModelFile(app)
    private val prefs = app.getSharedPreferences("studio", 0)
    private var ai: GemmaClient? = null
    private var drafting: Job? = null
    private var answering: Job? = null
    private var transfer: Job? = null
    private var drafted = 0
    private var welcomeEnded = false
    private var webDeck = WebDeck(bank = bank)
    var prepared by mutableIntStateOf(0)
        private set
    var preparationError by mutableStateOf<String?>(null)
        private set
    var game by mutableStateOf(Game(bank.draw()))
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
    private val moveLight = mutableFloatStateOf(0f)
    internal val moveProgress: State<Float> get() = moveLight

    // The five Move To clips share a two-second opening hit followed by a quieter tail.
    internal fun updateMove(number: Int, positionMs: Long) {
        if (game.phase != Phase.MOVE || game.number != number) return
        moveLight.floatValue = (positionMs / 2000f).coerceIn(moveLight.floatValue, 1f)
    }
    var dialogue by mutableStateOf(listOf<Remark>())
        private set
    fun toggle() {
        tutorial = !tutorial
        prefs.edit { putBoolean("tutorial", tutorial) }
    }
    fun play(web: Boolean) {
        if (game.phase != Phase.HOME || (web && !ready)) return
        loadingProgress = 0f
        welcomeEnded = false
        online = web
        game = game.copy(phase = if (tutorial) Phase.RULES else Phase.LOADING)
        if (web) {
            prepareOnline()
        } else draft()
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
        if (online && prepared < 15) preparationError = "Gemma stopped. Return to the menu to restart it."
        else online = false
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

    // The music and the question generator finish independently, in either order.
    fun prepareOnline() {
        if (!online || !ready || drafting?.isActive == true || prepared == 15) return
        preparationError = null
        drafting = viewModelScope.launch {
            val deck = webDeck
            val problem = deck.prepare(
                fetch = { topic -> withContext(Dispatchers.IO) {
                    runCatching { Research.lookup(topic) }.getOrNull()
                } },
                generate = { prompt -> reply(prompt).also { ensureActive() } }
            ) { count ->
                prepared = count
                loadingProgress = count / 15f
            }
            ensureActive()
            preparationError = problem
            if (problem == null) {
                game = game.copy(deck = checkNotNull(deck.complete()))
                drafted = 15
                if (welcomeEnded && game.phase == Phase.LOADING) next()
            }
        }
    }

    // Only update unseen questions. A late completion may never change a visible prompt.
    private fun draft() {
        if (online || !ready || (game.phase == Phase.HELP && !canClose) || game.phase in listOf(Phase.INTRO,Phase.HOME,Phase.PING,Phase.END) || drafting?.isActive == true) return
        drafting = viewModelScope.launch {
            while (ready && drafted < minOf(15,game.number + 1) && game.phase != Phase.END) {
                val visible = game.phase !in listOf(Phase.INTRO, Phase.HOME, Phase.RULES, Phase.LOADING, Phase.MOVE)
                if (drafted + 1 < game.number || (visible && drafted + 1 == game.number)) {
                    drafted++
                    continue
                }
                val index = drafted
                val seed = game.deck[index]
                val raw = reply(Prompts.compose(seed,index+1))
                val result = Prompts.parseQuestion(seed, raw, index + 1)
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
        lifelineJob?.cancel()
        drafting?.cancel()
        answering?.cancel()
        online = false
        drafted = 0
        prepared = 0
        webDeck = WebDeck(bank = bank)
        preparationError = null
        welcomeEnded = false
        game = Game(bank.draw(), Phase.HOME)
        draft()
    }

    fun next() {
        if (game.phase == Phase.LOADING && online && prepared < 15) {
            welcomeEnded = true
            return
        }
        if (game.phase == Phase.END) return reset()
        if (game.phase == Phase.HELP && !canClose) return
        if (game.phase == Phase.HELP) {
            lifelineJob?.cancel()
            answering?.cancel()
            draft()
        }
        val leavingIntro = game.phase == Phase.INTRO
        val previous = game.number
        game = game.next()
        if (game.phase == Phase.MOVE) moveLight.floatValue = 0f
        // Avoid competing with the video decoder during cold model initialization.
        if (leavingIntro && installed && prefs.getBoolean("enabled", true)) enable()
        if (game.phase == Phase.END) drafting?.cancel()
        else if (game.number != previous) draft()
    }

    fun cancel() {
        if (game.phase == Phase.RULES) return reset()
        if (game.phase == Phase.HELP) return next()
        game = game.cancel()
    }

    // Back and End call both spend the lifeline, even during dialing.
    fun backFromHelp() {
        if (game.phase != Phase.HELP) return
        if (canClose || game.help !in listOf(Help.FRIEND, Help.WISE)) return cancel()
        lifelineJob?.cancel()
        answering?.cancel()
        game = game.cancel()
        draft()
    }
    fun choose(i: Int) { game = game.select(i) }
    fun walk() { game = game.walk() }

    fun use(h: Help) {
        val request = game.ping(h)
        if (request == game) return
        elapsed = 0
        dialogue = emptyList()
        game = request
        startLifelinePhase()
        pending = null
        if (h != Help.HALF) drafting?.cancel()
        preparedRemarks.clear()
        if (h == Help.FRIEND || h == Help.WISE) prepareRemarks()
    }

    fun resolvePing() {
        if (game.phase != Phase.PING) return
        game = game.resolvePing()
        startLifelinePhase()
    }

    // Own the deadline in the ViewModel. An absent player, a stalled decoder or
    // a recreated Composable must never prevent the next line or final answer.
    private var visible = false
    private var lifelineJob: Job? = null
    private var phaseStart = 0L
    private var savedMs = 0L

    fun setVisible(value: Boolean) {
        if (visible == value) return
        visible = value
        if (value) resumeLifeline() else {
            if (lifelineJob?.isActive == true) savedMs = SystemClock.elapsedRealtime() - phaseStart
            lifelineJob?.cancel()
        }
    }

    private fun startLifelinePhase() {
        savedMs = 0
        phaseStart = SystemClock.elapsedRealtime()
        lifelineJob?.cancel()
        if (visible) resumeLifeline()
    }

    private fun resumeLifeline() {
        val phase = game.phase
        val help = game.help ?: return
        if (phase != Phase.PING && (phase != Phase.HELP || game.advice != null)) return
        phaseStart = SystemClock.elapsedRealtime() - savedMs
        lifelineJob = viewModelScope.launch(start = CoroutineStart.LAZY) {
            while (isActive && game.phase == phase && game.help == help && game.advice == null) {
                advanceLifeline((SystemClock.elapsedRealtime() - phaseStart).toInt())
                // Only animate text and the clock at 25 Hz during an actual call.
                val time = SystemClock.elapsedRealtime() - phaseStart
                val untilSpeech = help.delayMs - time
                delay(when {
                    phase == Phase.PING || help == Help.HALF -> 100L
                    untilSpeech > 0 -> minOf(250L, untilSpeech)
                    help == Help.POLL -> 100L
                    else -> 40L
                })
            }
        }
        lifelineJob?.start()
    }

    internal fun advanceLifeline(ms: Int) {
        when {
            game.phase == Phase.PING -> if (ms >= 3000) resolvePing()
            game.phase != Phase.HELP -> return
            game.help == Help.HALF -> if (ms >= 6500) next()
            else -> tick(ms)
        }
    }

    // A foreground playback observer can recover an interrupted timer. Use monotonic
    // time, never the decoder's position or an inference completion as a deadline.
    internal fun checkCallClock(number: Int, help: Help) {
        if (!visible || game.phase != Phase.HELP || game.number != number ||
            game.help != help || canClose || (help != Help.FRIEND && help != Help.WISE)) return
        val now = (SystemClock.elapsedRealtime() - phaseStart).toInt()
        if (now - elapsed >= 500) advanceLifeline(now)
        if (!canClose && lifelineJob?.isActive != true) {
            savedMs = maxOf(elapsed, now).toLong()
            resumeLifeline()
        }
    }

    internal fun effectEnded(phase: Phase, number: Int, help: Help?) {
        if (game.phase != phase || game.number != number || game.help != help) return
        when (phase) {
            Phase.PING -> resolvePing()
            Phase.HELP -> if (help == Help.HALF) next()
            Phase.INTRO, Phase.LOADING, Phase.MOVE, Phase.LOCKED, Phase.REVEAL, Phase.WALK_REVEAL -> next()
            else -> Unit
        }
    }

    fun updateLoading(position: Int, duration: Int) {
        if (!online && duration > 0) loadingProgress = (position.toFloat() / duration).coerceIn(0f,1f)
    }

    val canClose get() = game.phase == Phase.HELP && (game.help == Help.HALF || game.advice != null)

    private var pending: Advice? = null
    private val preparedRemarks = mutableMapOf<Int, String>()

    // A slow response can still be useful at the next boundary. Never change a published line.
    private fun prepareRemarks() {
        val client = ai?.takeIf { ready } ?: return
        val request = game
        answering = viewModelScope.launch {
            val evidence = webDeck.article(request.number-1)
            for (turn in 0..2) {
                if (turn < dialogue.size || turn in preparedRemarks) continue
                val prior = dialogue.map { it.words } + preparedRemarks.values
                val start = android.os.SystemClock.elapsedRealtime()
                val raw = client.remark(request.dialoguePrompt(turn, prior,evidence), evidence != null)
                ensureActive()
                if (game.help != request.help || canClose || dialogue.size >= 3) return@launch
                val line = request.webRemark(raw,turn)?.takeUnless { text ->
                    prior.any { it.equals(text, ignoreCase = true) }
                }
                // Never move the answer-bearing third turn forward, even if a clue was rejected.
                if (line != null) preparedRemarks[maxOf(turn, dialogue.size)] = line
                android.util.Log.d("QuizCall", "${request.help} request=${turn+1} " +
                    "generationMs=${android.os.SystemClock.elapsedRealtime()-start} accepted=${line != null}")
            }
        }
    }

    fun tick(ms: Int) {
        val h = game.help ?: return
        if (game.phase != Phase.HELP || h == Help.HALF || canClose) return
        val before = elapsed
        elapsed = maxOf(elapsed, ms)
        val time = elapsed - h.delayMs
        val poll = h == Help.POLL
        val ending = elapsed >= h.reportMs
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
