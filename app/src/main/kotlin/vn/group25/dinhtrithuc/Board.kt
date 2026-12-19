package vn.group25.dinhtrithuc

import androidx.compose.foundation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign

@Composable
internal fun Board(studio: Studio, award: AwardMotion?) {
    val g = studio.game
    val margin = 14.u
    val leftInset = stageInsets().left
    val winner = award?.jackpot == true
    val showPrize = award?.showingPrize == true
    val safe = Modifier.fillMaxSize().padding(end=panelInset)
    Box(Modifier.fillMaxSize()) {
        Box(safe) { StudioStage(award, if (g.phase == Phase.MOVE) studio.moveProgress else null) }
        if (g.finish != Finish.JACKPOT) {
            Row(Modifier.fillMaxSize()) {
                Column(Modifier.weight(1f).fillMaxHeight().drawWithContent {
                    // Let the left rail cross a display cutout, but clip the sliding prize at the ladder.
                    clipRect(left = -leftInset.toFloat()) { this@drawWithContent.drawContent() }
                }.padding(vertical=7.u),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    if (g.phase == Phase.MOVE) {
                        Spacer(Modifier.weight(1f))
                        StakesPreview(studio)
                    } else {
                        Spacer(Modifier.weight(1f))
                        val locked = g.phase in listOf(Phase.LOCKED,Phase.REVEAL,Phase.WALK_REVEAL)
                        val slide = animateFloatAsState(if (locked) 1f else 0f,tween(340),label="prize exit")
                        Box(Modifier.fillMaxWidth().height(31.u).padding(horizontal=margin),
                            contentAlignment = Alignment.Center) {
                            if (!winner || !showPrize) {
                                Strap(Modifier.align(Alignment.CenterStart).size(157.u,29.u)
                                    .drawBehind { strapRail(-margin.toPx()-leftInset,center.x) }) {
                                    Label("Question ${g.number} / 15",13,White,true)
                                }
                                Strap(Modifier.align(Alignment.CenterEnd).size(157.u,29.u)
                                    .graphicsLayer { translationX = size.width * 1.2f * slide.value }
                                    .drawBehind { strapRail(center.x,size.width+margin.toPx()) }) {
                                    Label(prizes[g.number],16,Gold,true)
                                }
                            }
                        }
                        Box(Modifier.fillMaxWidth().height(185.u),contentAlignment=Alignment.Center) {
                            if (!showPrize) QuestionRows(studio, award)
                            else if (!winner && !award.ready) PrizeStrap(g, Modifier.awardZoom(award))
                        }
                        Spacer(Modifier.height(4.u))
                        if (!winner) Footer(g,studio)
                        else Spacer(Modifier.height(45.u))
                    }
                }
                if (award?.treeGone != true) {
                    Box(Modifier.graphicsLayer { translationX = size.width * (award?.tree ?: 0f) }) {
                        Ladder(g.number,studio)
                    }
                } else Spacer(Modifier.width(treeWidth + panelInset))
            }
        }
        if (winner && showPrize) Box(safe) { Victory(studio, award) }
    }
    Box(safe) { BoardDialogs(studio) }
}

@Composable
private fun BoardDialogs(studio: Studio) {
    val g = studio.game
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
private fun QuestionRows(studio: Studio, award: AwardMotion?) {
    val g = studio.game
    val entrance = rememberEntrance(g)
    Column(Modifier.fillMaxSize().retreat(award)) {
        Strap(Modifier.fillMaxWidth().height(77.u).approach(entrance, 0),part=StrapPart.QUESTION) {
            key(g.number) {
                Label(g.question.text, if (g.question.text.length > 110) 15 else 18,
                    White, modifier = Modifier.padding(horizontal=54.u,vertical=6.u)
                        .verticalScroll(rememberScrollState()))
            }
        }
        for (row in 0..1) {
            Spacer(Modifier.height(3.u))
            val enabled by remember(entrance, row) {
                derivedStateOf { rowProgress(entrance.value, row + 1) >= 1f }
            }
            Row(Modifier.fillMaxWidth().approach(entrance, row + 1)) {
                for (i in 2*row..2*row+1) Answer(g,i,award,Modifier.weight(1f),enabled) { studio.choose(i) }
            }
        }
    }
}

private fun Modifier.awardZoom(award: AwardMotion) = graphicsLayer {
    val p = award.prize
    alpha = (p*3f).coerceAtMost(1f) * (1f-award.fade)
    scaleX = if (award.jackpot) 1f + .72f * (1f-p) else (.12f + .88f*p) * (1f-.95f*award.fade)
    scaleY = scaleX
}

@Composable
private fun PrizeStrap(g: Game, modifier: Modifier) {
    val jackpot = g.number == 15
    Strap(modifier.fillMaxWidth().height(77.u), if (jackpot) StrapTone.GOLD else StrapTone.NAVY,part=StrapPart.QUESTION) {
        if (jackpot) {
            val scale = LocalScale.current / LocalDensity.current.fontScale
            Text("MILLIONAIRE",fontFamily=moneyFace,fontWeight=FontWeight.Bold,color=Color.Black,
                fontSize=(36*scale).sp,letterSpacing=(1.4f*scale).sp,maxLines=1)
        }
        else Label(prizes[g.number],39,Gold,true)
    }
}

@Composable
private fun BoxScope.Victory(studio: Studio, award: AwardMotion) {
    val finished = studio.game.finish == Finish.JACKPOT
    val ladder = treeWidth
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
            }.drawBehind {
                // Grow the rail with the camera while the money tree leaves the frame.
                val wide = award.wide
                if (wide > 0f) {
                    val fullWidth = size.width + ladder.toPx() + camera.left + camera.right
                    val half = (size.width + wide*(fullWidth-size.width)) / (2f*(1f-.17f*wide))
                    strapRail(center.x-half-1f,center.x+half+1f)
                }
            }) {
            PrizeStrap(studio.game, Modifier.awardZoom(award))
        }
    } else {
        TotalWinnings(studio.game, Modifier.align(Alignment.BottomCenter).padding(bottom=58.u)
            .graphicsLayer { translationX = camera.shift })
    }
    if (finished) {
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal=16.u,vertical=7.u),
            verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.SpaceBetween) {
            SoundButton(studio)
            Action("Main menu",primary=true,onClick=studio::next)
        }
    }
}

@Composable
private fun StakesPreview(studio: Studio) {
    val n = studio.game.number
    val change = stakes(n)
    Column(Modifier.fillMaxWidth().height(265.u).enterPanel(), horizontalAlignment = Alignment.CenterHorizontally,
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
private fun Answer(g: Game, i: Int, award: AwardMotion?, modifier: Modifier, enabled: Boolean, onClick: () -> Unit) {
    val gone = i in g.removed
    val revealed = g.phase == Phase.REVEAL || g.phase == Phase.WALK_REVEAL
    val chosen = i == g.selected
    val good = revealed && i == g.question.correct
    val blink = if (good && !g.correct) {
        val phase = rememberInfiniteTransition(label = "correct answer")
        phase.animateFloat(0f,1f,infiniteRepeatable(tween(620,easing=LinearEasing)),label="green pulse")
    } else null
    val tone = when {
        blink != null && blink.value > .60f -> StrapTone.NAVY
        good && award?.yellow == true -> StrapTone.GOLD
        good -> StrapTone.RIGHT
        chosen && revealed -> StrapTone.WRONG
        chosen -> StrapTone.LOCKED
        else -> StrapTone.NAVY
    }
    val dark = tone == StrapTone.RIGHT || tone == StrapTone.GOLD || tone == StrapTone.LOCKED
    val text = g.question.options[i]
    Strap(modifier.height(51.u),tone,if (enabled && !gone && g.phase == Phase.ASK) onClick else null,
        part=if (i%2==0) StrapPart.LEFT else StrapPart.RIGHT) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 26.u).padding(start=if(i%2==0) 19.u else 0.u,end=if(i%2==0) 0.u else 19.u),verticalAlignment = Alignment.CenterVertically) {
            Label("${'A'+i}:",17,if (gone) Rim.copy(.55f) else if (dark) Ink else Gold,true)
            Spacer(Modifier.width(7.u))
            if (!gone) Label(text, if (text.length>20) 14 else 15,if (dark) Ink else White,
                modifier=Modifier.weight(1f),align=TextAlign.Start)
        }
    }
}

@Composable
private fun Footer(g: Game, studio: Studio) {
    Row(Modifier.fillMaxWidth().height(45.u).padding(horizontal=16.u),Arrangement.SpaceBetween,
        Alignment.CenterVertically) {
        SoundButton(studio)
        when (g.phase) {
            Phase.LOCKED -> {
                Label("Final answer locked",15,Gold,true)
                Action("Show answer", onClick = studio::next)
            }
            Phase.REVEAL, Phase.WALK_REVEAL -> {
                if (g.correct) {
                    val milestone = when (g.number) { 5 -> "1st"; 10 -> "2nd"; else -> null }
                    if (milestone != null) Label("Congratulations! You've just reach the $milestone Safety Net!",
                        13,Green,true,modifier=Modifier.weight(1f))
                    else Label("Correct!",15,Green,true)
                } else Label("The answer was ${'A'+g.question.correct}",16,White,true)
                if (g.correct) Spacer(Modifier.width(45.u))
                else Action("Continue",primary=true,onClick=studio::next)
            }
            else -> {
                Row(verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(9.u)) {
                    Label("Safety Net",13,Ice)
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
    val call = h == Help.FRIEND || h == Help.WISE
    val polling = h == Help.POLL && (studio.elapsed >= h.delayMs || advice != null)
    Modal(if (polling) "Poll The Audience" else h.label, studio::cancel,
        width = when { polling -> 316; call -> 592; else -> 475 },
        footer = if (call) ({
            // Never put the only exit below a scrolling transcript.
            if (advice == null) Action("End call", onClick = studio::backFromHelp)
            else Action("Continue", primary = true, onClick = studio::next)
        }) else null) {
        if (h == Help.HALF) {
            Label("The kept answers are",18)
            Label(g.available.joinToString("     /     ") { ('A'+it).toString() },28,Ice,true)
        } else if (advice == null) {
            val time = studio.elapsed - h.delayMs
            if (time < 0) Label(if (h == Help.POLL) "Feeding the question..." else "Dialing...",19)
            else if (h == Help.POLL) {
                CircularProgressIndicator(Modifier.size(26.u),color=Ice)
                Label("Polling the audience…")
            } else ConversationBox(studio, time.coerceAtMost(30000))
        } else {
            if (h != Help.POLL) ConversationBox(studio,30000)
            when (h) {
                Help.POLL -> AudienceReport(advice.votes)
                Help.WISE, Help.FRIEND -> Label("Final answer: ${'A'+g.question.correct} · ${g.question.options[g.question.correct]}",18,Gold,true)
            }
        }
        if (!call && (advice != null || h == Help.HALF)) Action("Continue",primary = true,onClick = studio::next)
    }
}

@Composable
private fun ConversationBox(studio: Studio,time:Int) {
    Row(verticalAlignment=Alignment.CenterVertically) {
        CallClock(time)
        Spacer(Modifier.width(12.u))
        Column(Modifier.weight(1f).background(Ink).padding(10.u),verticalArrangement=Arrangement.spacedBy(6.u)) {
            repeat((1+time/10000).coerceAtMost(3)) { i ->
                val speaker = if (studio.game.help == Help.WISE) "Expert ${i+1}" else "Friend"
                val words = studio.dialogue.getOrNull(i)?.visible(time,(i+1)*10000) ?: "…"
                Label("$speaker · $words",13,align=TextAlign.Start)
            }
        }
    }
}
