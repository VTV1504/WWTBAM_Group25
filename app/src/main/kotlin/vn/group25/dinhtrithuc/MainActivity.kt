package vn.group25.dinhtrithuc

import android.app.ActivityManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

class MainActivity : ComponentActivity() {
    private val studio by viewModels<Studio>()

    override fun onStart() {
        super.onStart()
        studio.setVisible(true)
    }

    override fun onStop() {
        studio.setVisible(false)
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        setContent { App(studio, onQuit = ::quitGame) }
    }

    private fun quitGame() {
        if (isFinishing || isDestroyed) return
        // An older install may have left another game task paused on its intro.
        // Remove those first so Android cannot resume one as this activity closes.
        val manager = getSystemService(ActivityManager::class.java)
        for (task in manager.appTasks) {
            try {
                val info = task.taskInfo
                @Suppress("DEPRECATION")
                val id = if (Build.VERSION.SDK_INT >= 29) info.taskId else info.id
                if (id != taskId && info.baseIntent.component == componentName) {
                    task.finishAndRemoveTask()
                }
            } catch (_: IllegalArgumentException) {
                // The task was already removed from Recents.
            }
        }
        finishAndRemoveTask()
    }
}

@Composable
fun App(studio: Studio, media: Boolean = true, onQuit: () -> Unit) {
    val g = studio.game
    val award = rememberAward(g)
    var settings by remember { mutableStateOf(false) }
    val owner = LocalLifecycleOwner.current
    val resources = androidx.compose.ui.platform.LocalResources.current
    val images = remember(resources) { StageImages(resources) }
    var foreground by remember { mutableStateOf(false) }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, _ ->
            foreground = owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    BackHandler(settings || g.phase != Phase.HOME) {
        if (settings) settings = false
        else when (g.phase) {
            Phase.ASK -> studio.walk()
            Phase.PING -> Unit
            Phase.LOADING -> if (studio.online) studio.reset()
            Phase.REVEAL -> if (!g.correct) studio.next()
            Phase.HELP -> studio.backFromHelp()
            Phase.WALK, Phase.CONFIRM, Phase.RULES -> studio.cancel()
            else -> studio.next()
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black)) {
        val lights = when {
            award?.green == true -> Lighting.EMERALD
            award?.jackpot == true -> Lighting.GOLD
            award != null -> Lighting.at(g.number + 1)
            (g.phase == Phase.REVEAL && !g.correct) || g.finish == Finish.LOST -> Lighting.RED
            else -> Lighting.at(g.number)
        }
        val scale = minOf(maxWidth.value / 800, maxHeight.value / 400).coerceIn(.58f,1.65f)
        CompositionLocalProvider(LocalScale provides scale, LocalLights provides lights,
            LocalStageImages provides images) {
            if (g.phase.scene in listOf(Phase.HOME, Phase.RULES, Phase.LOADING, Phase.END) &&
                g.finish != Finish.JACKPOT) LobbyStage()
            if (media) Playback(studio, foreground)
            // The ladder owns the right inset. Its background and touch targets share
            // the same coordinate system, including in reverse landscape.
            val fullPanel = g.phase.scene == Phase.ASK || g.phase == Phase.RULES || g.finish == Finish.JACKPOT
            val cutout = WindowInsets.displayCutout
            val safeArea = if (fullPanel) cutout.only(WindowInsetsSides.Left + WindowInsetsSides.Vertical) else cutout
            BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(safeArea)
                .enterScene(if (g.finish == Finish.JACKPOT) Phase.ASK else g.phase.scene)) {
                val extra = if (fullPanel) panelInset else 0.u
                val safeScale = minOf(scale, (maxWidth - extra).value / 800)
                CompositionLocalProvider(LocalScale provides safeScale) {
                    Typography {
                        when (g.phase) {
                            Phase.INTRO -> IntroControls(studio)
                            Phase.HOME -> Home(studio, onQuit) { settings = true }
                            Phase.RULES -> Rules(studio)
                            Phase.LOADING -> Column(Modifier.align(androidx.compose.ui.Alignment.Center),
                                horizontalAlignment=androidx.compose.ui.Alignment.CenterHorizontally) {
                                Emblem(Modifier.size(if (studio.online) 134.u else 192.u))
                                Spacer(Modifier.height(20.u))
                                Label("Welcome to the hot seat!",22,Gold,true)
                                if (studio.online) {
                                    Label("Gemma · ${studio.prepared}/15 questions ready",17,Ice,true)
                                    Label(studio.preparationError ?: "Searching Wikipedia and checking three difficulty levels. Allow 1–2 minutes.",13)
                                    Row(horizontalArrangement=Arrangement.spacedBy(10.u)) {
                                        Action("Main menu",onClick=studio::reset)
                                        if (studio.preparationError != null && studio.ready)
                                            Action("Retry",primary=true,onClick=studio::prepareOnline)
                                    }
                                } else Label("Loading questions…")
                                Spacer(Modifier.height(14.u))
                                Box(Modifier.width(256.u).height(5.u).background(Ink)) {
                                    Box(Modifier.fillMaxHeight().fillMaxWidth(studio.loadingProgress).background(Honey))
                                }
                            }
                            Phase.END -> if (g.finish == Finish.JACKPOT) Board(studio, award) else Ending(studio)
                            else -> Board(studio, award)
                        }
                        if (settings) ModelPanel(studio) { settings = false }
                    }
                }
            }
        }
    }
}
