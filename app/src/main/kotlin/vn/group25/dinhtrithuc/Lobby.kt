package vn.group25.dinhtrithuc

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp

@Composable
fun SoundButton(studio: Studio) {
    val muted = studio.muted
    Box(Modifier.size(44.u).clip(CircleShape).background(Panel).border(1.dp,Rim,CircleShape)
        .semantics { contentDescription = if (muted) "Unmute" else "Mute" }
        .clickable { studio.mute() }, Alignment.Center) {
        Canvas(Modifier.size(22.u)) {
            val a = size.width
            polygon(White,0f,.34f*a,.2f*a,.34f*a,.47f*a,.1f*a,.47f*a,.9f*a,
                .2f*a,.66f*a,0f,.66f*a)
            if (muted) {
                for (i in listOf(.36f,.64f)) drawLine(Gold,Offset(.62f*a,i*a), Offset(.93f*a,(1-i)*a),a*.09f)
            } else for (r in listOf(.31f,.49f)) {
                drawArc(White,-44f,88f,false,Offset((.44f-r)*a,(.5f-r)*a),Size(2*r*a,2*r*a),style=androidx.compose.ui.graphics.drawscope.Stroke(a*.07f))
            }
        }
    }
}

@Composable
fun BoxScope.IntroControls(studio: Studio) {
    Row(Modifier.align(Alignment.BottomEnd).padding(18.u), horizontalArrangement = Arrangement.spacedBy(12.u)) {
        SoundButton(studio)
        Action("Skip intro", onClick = studio::next)
    }
}

@Composable
fun BoxScope.Home(studio: Studio, onQuit: () -> Unit, settings: () -> Unit) {
    Row(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(18.u), Arrangement.SpaceBetween,
        Alignment.CenterVertically) {
        Action(when {
            studio.ready -> "Gemma 4 · On"
            studio.busy && studio.installed -> "Gemma 4 · Starting…"
            else -> "Gemma 4"
        }, onClick = settings)
        SoundButton(studio)
    }
    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
        Emblem(Modifier.size(168.u))
        Spacer(Modifier.height(6.u))
        Label("Online · Allow 1–2 minutes for Gemma to prepare 15 questions.",12,Ice)
        Spacer(Modifier.height(7.u))
        Action("Play Online", Modifier.width(215.u),true) {
            if (studio.ready) studio.play(true) else settings()
        }
        Spacer(Modifier.height(7.u))
        Action("Play Offline",Modifier.width(215.u)) { studio.play(false) }
        Spacer(Modifier.height(7.u))
        Action("Quit", Modifier.width(215.u), onClick = onQuit)
    }
    Row(Modifier.align(Alignment.BottomEnd).padding(12.u).clickable { studio.toggle() },
        verticalAlignment=Alignment.CenterVertically) {
        androidx.compose.material3.Checkbox(studio.tutorial,{studio.toggle()},
            colors=androidx.compose.material3.CheckboxDefaults.colors(checkedColor=Gold,
                uncheckedColor=White,checkmarkColor=Ink))
        Label("Tutorial",15)
    }
}

@Composable
fun ModelPanel(studio: Studio, dismiss: () -> Unit) {
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        if (it != null) studio.install(it)
    }
    Modal("Gemma 4 E2B", dismiss) {
        if (!studio.supported) {
            Label("Gemma requires 64-bit Android (ARM64 or x86_64). You can still play using the question bank.")
            Action("Close", onClick = dismiss)
            return@Modal
        }
        Label("Play Online requires Gemma and searches English Wikipedia. Gemma creates questions and simulates three lifelines on your device. AI can make mistakes. Online play starts when all 15 questions are ready. Offline play can use the question bank.", 15)
        if (!studio.installed)
            Label("Download 2.48 GB from Hugging Face or import ${ModelFile.NAME}. Allow 4 GB of free space.", 14, Mist)
        Label(studio.message, 15, Ice, true)
        if (studio.busy) {
            CircularProgressIndicator(Modifier.size(22.u), color = Ice)
            if (studio.downloading) Action("Cancel download") { studio.cancelDownload() }
        } else if (!studio.installed) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.u)) {
                Action("Import file") { pick.launch(arrayOf("*/*")) }
                Action("Download", primary = true) { studio.install() }
            }
        } else if (studio.ready) Action("Turn off", onClick = studio::disable)
        else Action("Turn on", primary = true, onClick = studio::enable)
        Action("Close", onClick = dismiss)
    }
}

@Composable
fun Rules(studio: Studio) {
    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 38.u, vertical=12.u),
            verticalArrangement = Arrangement.spacedBy(14.u)) {
            Label("How to play", 26, Gold, true)
            Label("Answer 15 questions to win $1 MILLION.",20,White,true)
            listOf(
                "Choose an answer, then lock it in.",
                "Reach $500 on question 5 and $10,000 on question 10. A wrong answer takes you back to your last Safety Net, or $0 if you haven't reached one.",
                "Walk away to keep your current winnings.",
                "Use each lifeline once. All three advisors should be trustworthy enough for your game."
            ).forEach { Label(it, 15, align = androidx.compose.ui.text.style.TextAlign.Start) }
            Row(horizontalArrangement = Arrangement.spacedBy(12.u)) {
                Action("Back",onClick = studio::cancel)
                Action("Play", Modifier.width(144.u),true,studio::next)
            }
        }
        Ladder(0,studio)
    }
}

@Composable
fun BoxScope.Ending(studio: Studio) {
    val g = studio.game
    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
        Emblem(Modifier.size(148.u))
        Spacer(Modifier.height(12.u))
        Label(when (g.finish) {
            Finish.JACKPOT -> "You did it!"
            Finish.WALKED -> "You walked away on question ${g.number}"
            else -> "${g.number-1} of 15 correct"
        }, 20, White, true)
        Spacer(Modifier.height(12.u))
        TotalWinnings(g)
        Spacer(Modifier.height(18.u))
        Action("Main menu", Modifier.width(192.u), true, studio::next)
    }
}

@Composable
internal fun TotalWinnings(game: Game, modifier: Modifier = Modifier) {
    val insets = stageInsets()
    val bleed = maxOf(insets.left,insets.right) + 1f
    val rail = Modifier.fillMaxWidth().drawBehind { strapRail(-bleed,size.width+bleed) }
    Column(modifier.fillMaxWidth().enterPanel(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(rail,contentAlignment=Alignment.Center) {
            Strap(Modifier.width(228.u).height(33.u)) {
                Label("TOTAL WINNINGS", 15, White, true, spacing = 1f)
            }
        }
        Spacer(Modifier.height(3.u))
        Box(rail,contentAlignment=Alignment.Center) {
            Strap(Modifier.width(470.u).height(72.u)) {
                Label(prizes[game.paid], 39, Gold, true)
            }
        }
    }
}
