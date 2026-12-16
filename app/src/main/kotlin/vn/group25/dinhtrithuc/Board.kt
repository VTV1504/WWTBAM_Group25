package vn.group25.dinhtrithuc

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign

@Composable
internal fun Board(studio: Studio, award: AwardMotion?) {
    val g = studio.game
    val winner = award?.jackpot == true
    val showPrize = award?.showingPrize == true
    Box(Modifier.fillMaxSize()) {
        StudioStage(award)
        if (g.finish != Finish.JACKPOT) {
            Row(Modifier.fillMaxSize().clipToBounds()) {
                Column(Modifier.weight(1f).fillMaxHeight().clipToBounds().padding(vertical=7.u),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    if (g.phase == Phase.MOVE) {
                        Spacer(Modifier.weight(1f))
                        StakesPreview(studio)
                    } else {
                        Box(Modifier.fillMaxWidth().weight(1f)) {
                            if (!showPrize) Controls(studio, Modifier.align(Alignment.Center)
                                .graphicsLayer { alpha = 1f - (award?.exit ?: 0f) })
                        }
                        Box(Modifier.fillMaxWidth().height(31.u).padding(horizontal=28.u),
                            contentAlignment = Alignment.Center) {
                            if (!winner || !showPrize) {
                                Label("Question ${g.number} / 15",13,White,true,
                                    modifier=Modifier.align(Alignment.CenterStart),align=TextAlign.Start)
                                if (award == null) Label(prizes[g.number],21,Gold,true)
                            }
                        }
                        Box(Modifier.fillMaxWidth().height(185.u),contentAlignment=Alignment.Center) {
                            if (!showPrize) QuestionRows(studio, award)
                            else if (!winner) PrizeStrap(g, Modifier.awardZoom(award))
                        }
                        Spacer(Modifier.height(4.u))
                        if (!winner) Footer(g,studio,award?.ready != false)
                        else Spacer(Modifier.height(45.u))
                    }
                }
                if (award?.treeGone != true) {
                    Box(Modifier.graphicsLayer { translationX = size.width * (award?.tree ?: 0f) }) {
                        Ladder(g.number)
                    }
                } else Spacer(Modifier.width(183.u))
            }
        }
        if (winner && showPrize) Victory(studio, award)
    }
    when (g.phase) {
        Phase.CONFIRM -> Modal("Final answer?", studio::cancel) {
            Label("${'A'+g.selected!!}  ·  ${g.question.options[g.selected]}",19, White,true)
            Decisions("Change answer", "Lock in", studio)
        }
        Phase.WALK -> Modal("Walk away?", studio::cancel) {
            Label("You will take home ${prizes[g.number-1]}.",19)
            Decisions("Keep playing","Walk away",studio)
        }
        Phase.HELP -> AdvicePanel(studio)
        else -> Unit
    }
}

@Composable
private fun Controls(studio: Studio, modifier: Modifier) {
    Row(modifier.fillMaxWidth(),horizontalArrangement = Arrangement.SpaceBetween) {
        Row(Modifier.width(160.u), horizontalArrangement=Arrangement.SpaceBetween) {
            Lifeline(Help.HALF,studio)
            Lifeline(Help.FRIEND,studio)
        }
        Row(Modifier.width(160.u), horizontalArrangement=Arrangement.SpaceBetween) {
            Lifeline(Help.POLL,studio)
            Lifeline(Help.WISE,studio)
        }
    }
}

@Composable
private fun QuestionRows(studio: Studio, award: AwardMotion?) {
    val g = studio.game
    val entrance = rememberEntrance(g)
    Column(Modifier.fillMaxSize().retreat(award)) {
        Strap(Modifier.fillMaxWidth().height(77.u).approach(entrance, 0)) {
            key(g.number) {
                Label(g.question.text, if (g.question.text.length > 110) 15 else 18,
                    White, modifier = Modifier.padding(horizontal=46.u,vertical=6.u)
                        .verticalScroll(rememberScrollState()))
            }
        }
        for (row in 0..1) {
            Spacer(Modifier.height(3.u))
            val enabled by remember(entrance, row) {
                derivedStateOf { rowProgress(entrance.value, row + 1) >= 1f }
            }
            Row(Modifier.fillMaxWidth().approach(entrance, row + 1)) {
                for (i in 2*row..2*row+1) Answer(g,i,Modifier.weight(1f),enabled) { studio.choose(i) }
            }
        }
    }
}

private fun Modifier.awardZoom(award: AwardMotion) = graphicsLayer {
    val p = award.prize
    alpha = p
    scaleX = 1f + .72f * (1f-p)
    scaleY = scaleX
}

@Composable
private fun PrizeStrap(g: Game, modifier: Modifier) {
    val jackpot = g.number == 15
    Strap(modifier.fillMaxWidth().height(77.u), if (jackpot) StrapTone.GOLD else StrapTone.NAVY) {
        if (jackpot) Label("MILLIONAIRE",33,Color.Black,true,spacing=1.4f)
        else Label(prizes[g.number],39,Gold,true)
    }
}

@Composable
private fun BoxScope.Victory(studio: Studio, award: AwardMotion) {
    val finished = studio.game.finish == Finish.JACKPOT
    val ladder = 183.u
    val nearY = 36.u
    val farY = 66.u
    val camera = stageInsets()
    if (!finished) {
        // Start with exactly the width of the question. As the camera pulls back,
        // move the banner with the stage centre and leave the floor visible.
        Box(Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal=ladder/2)
            .graphicsLayer {
                translationX = -ladder.toPx()*.5f*(1f-award.wide) + camera.shift*award.wide
                translationY = nearY.toPx() + farY.toPx()*award.wide
                scaleX = 1f - .17f*award.wide
                scaleY = scaleX
            }) {
            PrizeStrap(studio.game, Modifier.awardZoom(award))
        }
    } else {
        Label(prizes[15], 43, Gold, true,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom=64.u)
                .graphicsLayer { translationX = camera.shift })
    }
    if (award.ready) {
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal=16.u,vertical=7.u),
            verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.SpaceBetween) {
            SoundButton(studio)
            Action(if (finished) "Main menu" else "Continue",primary=true,onClick=studio::next)
        }
    }
}

@Composable
private fun StakesPreview(studio: Studio) {
    val n = studio.game.number
    val change = stakes(n)
    Column(Modifier.fillMaxWidth().height(265.u), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement=Arrangement.SpaceEvenly) {
        Label("Question $n of 15", 16, White, true)
        Strap(Modifier.fillMaxWidth().height(68.u)) { Label(prizes[n], 37, Gold, true) }
        Label("You have ${prizes[n-1]}", 15, White)
        Row(Modifier.fillMaxWidth(.82f),verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally) {
                Label("If correct",13,Mist)
                Label("Gain ${dollars(change.gain)}",20,Green,true)
            }
            Spacer(Modifier.height(40.u).width(1.u).background(Rim))
            Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally) {
                Label("If wrong",13,Mist)
                Label("Lose ${dollars(change.loss)}",20,if (change.loss==0) Ice else Color(0xFFFF989D),true)
            }
        }
        Action("Start question", primary = true, onClick = studio::next)
    }
}

@Composable
private fun Decisions(back: String, go: String, studio: Studio) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.u)) {
        Action(back, onClick = studio::cancel)
        Action(go, primary = true, onClick = studio::next)
    }
}

@Composable
private fun Answer(g: Game, i: Int, modifier: Modifier, enabled: Boolean, onClick: () -> Unit) {
    val gone = i in g.removed
    val revealed = g.phase == Phase.REVEAL
    val chosen = i == g.selected
    val good = revealed && i == g.question.correct
    val tone = when {
        good -> StrapTone.RIGHT
        chosen && revealed -> StrapTone.WRONG
        chosen -> StrapTone.LOCKED
        else -> StrapTone.NAVY
    }
    val dark = tone == StrapTone.RIGHT || tone == StrapTone.LOCKED
    val text = g.question.options[i]
    Strap(modifier.height(51.u),tone,if (enabled && !gone && g.phase == Phase.ASK) onClick else null) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 30.u),verticalAlignment = Alignment.CenterVertically) {
            Label("${'A'+i}:",17,if (gone) Rim.copy(.55f) else if (dark) Ink else Gold,true)
            Spacer(Modifier.width(7.u))
            if (!gone) Label(text, if (text.length>20) 14 else 15,if (dark) Ink else White,
                modifier=Modifier.weight(1f),align=TextAlign.Start)
            if (good || chosen && revealed) Label(if (good) "✓" else "×",16,if (good) Ink else White,true)
        }
    }
}

@Composable
private fun Footer(g: Game, studio: Studio, canAdvance: Boolean) {
    Row(Modifier.fillMaxWidth().height(45.u).padding(horizontal=16.u),Arrangement.SpaceBetween,
        Alignment.CenterVertically) {
        SoundButton(studio)
        when (g.phase) {
            Phase.LOCKED -> {
                Label("Final answer locked",15,Gold,true)
                Action("Show answer", onClick = studio::next)
            }
            Phase.REVEAL -> {
                if (g.correct) {
                    Row(verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(12.u)) {
                        Label(if (g.number == 5 || g.number == 10) "Safe haven" else "Correct!",15,Green,true)

                    }
                } else Label("The answer was ${'A'+g.question.correct}",16,White,true)
                if (canAdvance) Action("Continue",primary=true,onClick=studio::next)
                else Spacer(Modifier.width(80.u))
            }
            else -> {
                Row(verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(9.u)) {
                    Label("Safe haven",13,Ice)
                    Label(prizes[guarantee(g.number-1)],17,White,true)
                }
                Action("Walk away  ·  ${prizes[g.number-1]}",onClick=studio::walk)
            }
        }
    }
}

@Composable
private fun AdvicePanel(studio: Studio) {
    val g = studio.game
    val h = g.help!!
    val advice = g.advice
    Modal(h.label, studio::cancel) {
        if (h == Help.HALF) {
            Label("Two wrong answers have been removed.",18)
            Label(g.available.joinToString("     /     ") { ('A'+it).toString() },28,Ice,true)
        } else if (advice == null) {
            val time = studio.elapsed - h.delayMs
            if (time < 0) Label(if (h == Help.POLL) "Feeding the question..." else "Dialing...",19)
            else if (h == Help.POLL) {
                CircularProgressIndicator(Modifier.size(26.u),color=Ice)
                Label("Polling the audience…")
            } else ConversationBox(studio, time)
        } else {
            Label(if (advice.ai) "Gemma simulation" else "Built-in simulation",14,Ice)
            if (h != Help.POLL) ConversationBox(studio,30000)
            when (h) {
                Help.POLL -> advice.votes.forEachIndexed { i, percent ->
                    Row(Modifier.fillMaxWidth(),verticalAlignment = Alignment.CenterVertically) {
                        Label(('A'+i).toString(),16,Gold,true, modifier = Modifier.width(38.u))
                        Box(Modifier.weight(1f).height(12.u).clip(CircleShape).background(Ink)) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth(percent/100f).background(Ice))
                        }
                        Label("$percent%",16,White,true,modifier = Modifier.width(62.u))
                    }
                }
                Help.WISE, Help.FRIEND -> Label("Final answer: ${'A'+g.question.correct} · ${g.question.options[g.question.correct]}",18,Gold,true)
            }
        }
        if (advice != null || h == Help.HALF) Action("Continue",primary = true,onClick = studio::next)
    }
}

@Composable
private fun ConversationBox(studio: Studio,time:Int) {
    Row(verticalAlignment=Alignment.CenterVertically) {
        Label(((30999-time)/1000).coerceAtLeast(0).toString(),27,Gold,true,modifier=Modifier.width(60.u))
        Column(Modifier.weight(1f).background(Ink).padding(10.u),verticalArrangement=Arrangement.spacedBy(6.u)) {
            repeat((1+time/10000).coerceAtMost(3)) { i ->
                val speaker = if (studio.game.help == Help.WISE) "Expert ${i+1}" else "Friend"
                val words = studio.dialogue.getOrNull(i)?.visible(time,(i+1)*10000) ?: "…"
                Label("$speaker · $words",13,align=TextAlign.Start)
            }
        }
    }
}
