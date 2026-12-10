package com.ascend.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import com.ascend.app.data.local.PlannedTaskEntity
import com.ascend.app.data.repository.FocusRepository
import com.ascend.app.di.AppContainer
import com.ascend.app.domain.ActiveFocus
import com.ascend.app.domain.Category
import com.ascend.app.domain.Clock
import com.ascend.app.domain.FocusTimer
import com.ascend.app.domain.SystemWallClock
import com.ascend.app.ui.brand.BurstMark
import com.ascend.app.ui.brand.CloudMark
import com.ascend.app.ui.components.ActivityRings
import com.ascend.app.ui.components.ChipRow
import com.ascend.app.ui.components.RingSpec
import com.ascend.app.ui.components.ScreenPadding
import com.ascend.app.ui.navigation.Routes
import com.ascend.app.ui.navigation.appViewModel
import com.ascend.app.ui.theme.LocalCategoryColors
import com.ascend.app.ui.theme.LocalIsDark
import com.ascend.app.ui.theme.LocalReduceMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface FocusPhase {
    data object Loading : FocusPhase
    data object Setup : FocusPhase
    data class Running(val state: ActiveFocus) : FocusPhase {
        val paused: Boolean get() = state.paused
    }
    data class Done(val outcome: FocusRepository.SessionOutcome, val plannedMin: Int, val actualSec: Int, val completed: Boolean) : FocusPhase
}

class FocusViewModel(
    private val c: AppContainer, taskId: Long?, category: String, minutes: Int?,
    val clock: Clock = SystemWallClock,
) : BaseViewModel() {
    val task = MutableStateFlow<PlannedTaskEntity?>(null)
    val category = MutableStateFlow(Category.entries.firstOrNull { it.name == category && it.focusable } ?: Category.CAREER)
    val minutes = MutableStateFlow(minutes ?: 45)
    val phase = MutableStateFlow<FocusPhase>(FocusPhase.Loading)
    private var linkedTaskId = taskId

    init {
        io { restore() }
    }

    private suspend fun restore() {
        val saved = c.focusStore.current()
        if (saved == null) {
            phase.value = FocusPhase.Setup
            linkedTaskId?.let { loadTask(it, adoptCategory = true) }
            return
        }
        linkedTaskId = saved.taskId
        category.value = Category.of(saved.category)
        minutes.value = saved.plannedMinutes
        saved.taskId?.let { loadTask(it, adoptCategory = false) }
        phase.value = FocusPhase.Running(saved)
        if (FocusTimer.isComplete(saved, clock.nowMs())) finish(completed = true)
    }

    private suspend fun loadTask(id: Long, adoptCategory: Boolean) {
        task.value = c.planner.task(id)?.also { t ->
            if (adoptCategory && Category.of(t.category).focusable) category.value = Category.of(t.category)
        }
    }

    fun start() {
        if (phase.value !is FocusPhase.Setup) return
        val state = ActiveFocus(
            sessionKey = UUID.randomUUID().toString(), category = category.value.name, taskId = linkedTaskId,
            plannedMinutes = minutes.value, startedAtMs = clock.nowMs(), pausedAtMs = null, pausedTotalMs = 0,
        )
        phase.value = FocusPhase.Running(state)
        io { c.focusStore.save(state) }
    }

    fun elapsedMs(p: FocusPhase.Running): Long = FocusTimer.elapsedMs(p.state, clock.nowMs())

    fun togglePause() {
        val p = phase.value as? FocusPhase.Running ?: return
        val now = clock.nowMs()
        val next = if (p.paused) FocusTimer.resume(p.state, now) else FocusTimer.pause(p.state, now)
        phase.value = FocusPhase.Running(next)
        io { c.focusStore.save(next) }
    }

    fun finish(completed: Boolean) {
        val p = phase.value as? FocusPhase.Running ?: return
        val actualSec = (FocusTimer.elapsedMs(p.state, clock.nowMs()) / 1000).toInt()
        phase.value = FocusPhase.Loading
        viewModelScope.launch {
            if (!c.focusStore.claimFinish(p.state.sessionKey)) {
                phase.value = FocusPhase.Setup
                return@launch
            }
            val rewards = c.settings.current().rewardsEnabled
            val outcome = c.focus.finishSession(p.state.category, p.state.taskId, p.state.plannedMinutes, actualSec, completed, rewards)
            if (completed && p.state.taskId != null) task.value?.let { if (!it.completed) c.planner.toggle(it) }
            phase.value = FocusPhase.Done(outcome, p.state.plannedMinutes, actualSec, completed)
        }
    }

    fun discard() {
        phase.value = FocusPhase.Setup
        io { c.focusStore.clear() }
    }
}

@Composable
fun FocusScreen(initialCategory: String, taskId: Long?, initialMinutes: Int?, onBack: () -> Unit, go: (String) -> Unit) {
    val vm = appViewModel(key = "focus-$taskId-$initialCategory-$initialMinutes") { FocusViewModel(it, taskId, initialCategory, initialMinutes) }
    val phase by vm.phase.collectAsState()
    var confirmLeave by remember { mutableStateOf(false) }

    BackHandler(enabled = phase is FocusPhase.Running) { confirmLeave = true }
    val view = LocalView.current
    DisposableEffect(phase is FocusPhase.Running) {
        view.keepScreenOn = phase is FocusPhase.Running
        onDispose { view.keepScreenOn = false }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        AnimatedContent(
            targetState = phase::class,
            transitionSpec = { (fadeIn(tween(240)) + scaleIn(initialScale = 0.96f)) togetherWith fadeOut(tween(150)) },
            label = "phase",
        ) { _ ->
            when (val p = phase) {
                FocusPhase.Loading -> Box(Modifier.fillMaxSize())
                FocusPhase.Setup -> FocusSetup(vm, onBack)
                is FocusPhase.Running -> FocusRunning(vm, p) { confirmLeave = true }
                is FocusPhase.Done -> FocusCelebration(p, onDone = onBack, onAgain = { vm.discard() })
            }
        }
    }

    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text("End this session?") },
            text = { Text("Save the time you've focused so far, or discard it.") },
            confirmButton = { TextButton(onClick = { confirmLeave = false; vm.finish(completed = false) }) { Text("Save time") } },
            dismissButton = {
                Row {
                    TextButton(onClick = { confirmLeave = false; vm.discard(); onBack() }) { Text("Discard") }
                    TextButton(onClick = { confirmLeave = false }) { Text("Keep going") }
                }
            },
        )
    }
}

@Composable
private fun FocusSetup(vm: FocusViewModel, onBack: () -> Unit) {
    val task by vm.task.collectAsState()
    val category by vm.category.collectAsState()
    val minutes by vm.minutes.collectAsState()
    val accent = LocalCategoryColors.current.of(category)
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = ScreenPadding)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.Rounded.Close, "Close") }
        }
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            CloudMark(Modifier.size(180.dp), progress = 1f, color = accent)
        }
        Text(task?.title ?: "Focus", style = MaterialTheme.typography.displaySmall)
        Text(
            "$minutes minutes of ${category.label.lowercase()}. Your phone stays awake while it runs.",
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))
        ChipRow(Category.entries.filter { it.focusable }.map { it.label }, category.label, { l ->
            vm.category.value = Category.entries.first { it.label == l }
        })
        Spacer(Modifier.height(10.dp))
        ChipRow(listOf(15, 25, 45, 60, 90, 120).map { "$it min" }, "$minutes min", { vm.minutes.value = it.removeSuffix(" min").toInt() })
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = vm::start, shape = CircleShape,
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(bottom = 12.dp),
        ) {
            Icon(Icons.Rounded.PlayArrow, null)
            Spacer(Modifier.width(8.dp))
            Text("Start focus", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FocusRunning(vm: FocusViewModel, p: FocusPhase.Running, onStop: () -> Unit) {
    val category by vm.category.collectAsState()
    val task by vm.task.collectAsState()
    val reduce = LocalReduceMotion.current
    val totalMs = p.state.plannedMs
    var elapsed by remember { mutableLongStateOf(vm.elapsedMs(p)) }
    LaunchedEffect(p) {
        while (true) {
            elapsed = vm.elapsedMs(p)
            if (elapsed >= totalMs) { vm.finish(completed = true); break }
            delay(if (reduce) 1000 else 100)
        }
    }
    val progress = (elapsed / totalMs.toFloat()).coerceIn(0f, 1f)
    val remaining = ((totalMs - elapsed).coerceAtLeast(0) / 1000).toInt()
    val accent = LocalCategoryColors.current.of(category)
    val ringStroke = with(LocalDensity.current) { Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round) }
    Column(
        Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = ScreenPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(40.dp))
        Text(task?.title ?: category.label, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            CircularWavyProgressIndicator(
                progress = { progress }, modifier = Modifier.size(300.dp),
                color = accent, trackColor = accent.copy(alpha = 0.18f), stroke = ringStroke, trackStroke = ringStroke,
                amplitude = { if (p.paused || reduce) 0f else 1f },
            )
            // The cloud grows from a round seed into the full cloud as the session completes.
            CloudMark(Modifier.size(150.dp), progress = progress, color = accent.copy(alpha = if (p.paused) 0.5f else 1f))
        }
        Text(
            "%02d:%02d".format(remaining / 60, remaining % 60),
            style = MaterialTheme.typography.displayLarge,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        Text(
            if (p.paused) "Paused" else "of ${p.state.plannedMinutes} min",
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(28.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(bottom = 20.dp)) {
            FilledTonalButton(onClick = vm::togglePause, shape = CircleShape, modifier = Modifier.weight(1f).heightIn(min = 64.dp)) {
                Icon(if (p.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, null)
                Spacer(Modifier.width(6.dp))
                Text(if (p.paused) "Resume" else "Pause")
            }
            OutlinedButton(onClick = onStop, shape = CircleShape, modifier = Modifier.weight(1f).heightIn(min = 64.dp)) {
                Icon(Icons.Rounded.Stop, null)
                Spacer(Modifier.width(6.dp))
                Text("End")
            }
        }
    }
}

@Composable
private fun FocusCelebration(d: FocusPhase.Done, onDone: () -> Unit, onAgain: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val reduce = LocalReduceMotion.current
    val burst = remember { Animatable(if (reduce) 1f else 0f) }
    val primary = MaterialTheme.colorScheme.primary
    LaunchedEffect(Unit) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        if (!reduce && d.completed) burst.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 260f))
    }
    val actualMin = d.actualSec / 60
    Column(
        Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = ScreenPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            if (d.completed) BurstMark(Modifier.size(280.dp), scale = burst.value, color = primary.copy(alpha = 0.22f))
            CloudMark(Modifier.size(150.dp), progress = 1f, color = primary)
        }
        Text(if (d.completed) "Session complete" else "Time saved", style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            if (d.completed) "$actualMin minutes logged toward your day." else "$actualMin of ${d.plannedMin} minutes logged.",
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(32.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(bottom = 20.dp)) {
            OutlinedButton(onClick = onAgain, shape = CircleShape, modifier = Modifier.weight(1f).heightIn(min = 64.dp)) { Text("Start another") }
            Button(onClick = onDone, shape = CircleShape, modifier = Modifier.weight(1f).heightIn(min = 64.dp)) { Text("Done") }
        }
    }
}
