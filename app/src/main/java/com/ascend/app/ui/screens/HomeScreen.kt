package com.ascend.app.ui.screens

import com.ascend.app.ui.components.SquircleShape
import kotlinx.coroutines.launch

import com.ascend.app.ui.components.QuickAddBar

import com.ascend.app.data.local.MoneyType

import com.ascend.app.domain.Inr

import com.ascend.app.domain.BudgetInsights

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ascend.app.data.local.*
import androidx.compose.ui.platform.LocalContext
import com.ascend.app.AscendApp
import com.ascend.app.di.AppContainer
import com.ascend.app.domain.*
import com.ascend.app.ui.brand.CloudMark
import com.ascend.app.ui.components.*
import com.ascend.app.ui.navigation.Routes
import com.ascend.app.ui.navigation.Tab
import com.ascend.app.ui.navigation.appViewModel
import com.ascend.app.ui.theme.LocalCategoryColors
import com.ascend.app.ui.theme.LocalIsDark
import com.ascend.app.ui.theme.Palette
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(private val c: AppContainer) : BaseViewModel() {
    private val today: LocalDate = Dates.today()
    private val epoch = today.toEpochDay()
    private val weekStart = Dates.weekStart(today)

    init {
        io {
            c.awaitReady()
            c.planner.ensureRange(weekStart, 7)
        }
    }

    val profile = c.profile.observe().state(null)
    val tasks = c.planner.observeDay(epoch).state(emptyList())
    val week = c.planner.observeRange(weekStart.toEpochDay(), weekStart.toEpochDay() + 6).state(emptyList())
    val focusToday = c.focus.observeSessionsBetween(Dates.startOfDayMs(today), Dates.endOfDayMs(today)).state(emptyList())
    val food = c.nutrition.observeFood(epoch).state(emptyList())
    val water = c.nutrition.observeWater(epoch).state(emptyList())
    val sleep = c.nutrition.observeSleep().map { l -> l.firstOrNull { it.date == epoch } }.state(null)
    val habitItems = c.checklists.observeItems(SeedData.HABITS).state(emptyList())
    val checklistLogs = c.checklists.observeLogs(epoch).state(emptyList())
    val syllabus = c.academics.observeTopics().state(emptyList())
    val workoutsToday = c.fitness.observeSessions().map { l -> l.filter { it.date == epoch } }.state(emptyList())
    val glassMl = c.settings.settings.map { it.glassMl }.state(250)

    private val month = java.time.YearMonth.from(today)
    val monthTx = c.money.observeConfirmedBetween(month.atDay(1).toEpochDay(), month.atEndOfMonth().toEpochDay()).state(emptyList())
    val moneyCats = c.money.observeCategories().state(emptyList())
    val pendingMoney = c.money.observePending().state(emptyList())

    fun toggle(task: PlannedTaskEntity) = io { c.planner.toggle(task) }
    fun addWater(ml: Int) = io { c.nutrition.insertWater(WaterEntryEntity(date = epoch, ml = ml, loggedAt = System.currentTimeMillis())) }
    fun toggleHabit(item: ChecklistItemEntity, checked: Boolean) = io {
        if (checked) c.checklists.uncheck(item.id, epoch) else c.checklists.check(ChecklistLogEntity(item.id, epoch))
    }
}

@Composable
fun HomeScreen(go: (String) -> Unit) {
    val vm = appViewModel { HomeViewModel(it) }
    val profile by vm.profile.collectAsState()
    val tasks by vm.tasks.collectAsState()
    val week by vm.week.collectAsState()
    val focus by vm.focusToday.collectAsState()
    val food by vm.food.collectAsState()
    val water by vm.water.collectAsState()
    val sleep by vm.sleep.collectAsState()
    val habits by vm.habitItems.collectAsState()
    val logs by vm.checklistLogs.collectAsState()
    val syllabus by vm.syllabus.collectAsState()
    val workouts by vm.workoutsToday.collectAsState()
    val glass by vm.glassMl.collectAsState()

    val cat = LocalCategoryColors.current
    val p = profile ?: SeedData.profile
    val monthTx by vm.monthTx.collectAsState()
    val moneyCats by vm.moneyCats.collectAsState()
    val pendingMoney by vm.pendingMoney.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val today = Dates.today()
    val nowMin = Dates.nowMinutes()
    val completion = Metrics.completionPercent(tasks)
    val careerMin = Metrics.careerMinutes(tasks, focus)
    val careerTarget = (p.careerHoursDaily * 60).toInt()
    val totals = Metrics.nutritionTotals(food)
    val waterMl = water.sumOf { it.ml }
    val (daysLeft, inYear) = Dates.daysRemainingIn2027(today)
    val checkedIds = logs.map { it.itemId }.toSet()

    Box(Modifier.fillMaxSize()) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, bottom = 32.dp),
    ) {
        item {
            Spacer(Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(today.format(Dates.longFmt), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${Dates.greeting()}, ${p.name}", style = MaterialTheme.typography.headlineLarge, maxLines = 2)
                }
                IconButton(onClick = { go(Routes.SETTINGS) }) { Icon(Icons.Rounded.Settings, "Settings") }
            }
            Text(
                if (inYear) "$daysLeft days left in 2027" else "$daysLeft days until 2027 begins",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        item { NextUpHero(tasks, nowMin, vm::toggle, go) }
        item { QuickAddBar(Modifier.padding(top = 16.dp)) { msg -> scope.launch { snackbar.showSnackbar(msg) } } }
        item {
            val ins = remember(monthTx, moneyCats) {
                val m = java.time.YearMonth.from(today)
                BudgetInsights.month(monthTx, moneyCats, today.toEpochDay(), m.atDay(1).toEpochDay(), m.lengthOfMonth())
            }
            MoneyStrip(ins, pendingMoney.size) { go(Tab.MONEY.route) }
        }
        if (nowMin >= 18 * 60) item {
            DaySummary(tasks, focus, workouts, water.sumOf { it.ml }, monthTx.filter { it.date == today.toEpochDay() && it.type == MoneyType.EXPENSE }.sumOf { it.amountMinor })
        }

        item {
            SectionTitle("Today")
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(132.dp), contentAlignment = Alignment.Center) {
                        ActivityRings(
                            listOf(
                                RingSpec(completion / 100f, MaterialTheme.colorScheme.primary, "Day complete"),
                                RingSpec(careerMin / careerTarget.toFloat().coerceAtLeast(1f), cat.of(Category.CAREER), "Career"),
                                RingSpec(((totals.proteinG ?: 0.0) / p.proteinMinG).toFloat(), cat.of(Category.FITNESS), "Protein"),
                            ),
                            Modifier.fillMaxSize(), stroke = 12.dp,
                        )
                        Text("$completion%", style = MaterialTheme.typography.titleLarge)
                    }
                    Spacer(Modifier.width(20.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        RingLegend(MaterialTheme.colorScheme.primary, "Day", "${tasks.count { it.completed }}/${tasks.count { !it.skipped }} blocks")
                        RingLegend(cat.of(Category.CAREER), "Career", "${(careerMin / 60.0).fmt()} / ${p.careerHoursDaily.fmt()} h")
                        RingLegend(cat.of(Category.FITNESS), "Protein", totals.proteinG?.let { "${it.toInt()} / ${p.proteinMinG}–${p.proteinMaxG} g" } ?: "Not logged")
                    }
                }
                val planNote = remember(tasks, p.sleepStartMin, p.wakeMin) {
                    OverloadAnalyzer.analyze(tasks, SleepWindow(p.sleepStartMin, p.wakeMin)).messages().firstOrNull() ?: "Plan looks realistic"
                }
                Text(planNote, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
            }
        }

        item {
            val labels = listOf("M", "T", "W", "T", "F", "S", "S")
            val values = (0..6).map { i ->
                Metrics.completionPercent(week.filter { it.date == Dates.weekStart(today).toEpochDay() + i }).toFloat()
            }
            SectionTitle("This week", action = "Analytics", onAction = { go(Routes.ANALYTICS) })
            AscendCard {
                BarChart(
                    values, labels, MaterialTheme.colorScheme.secondary,
                    highlightIndex = today.dayOfWeek.value - 1,
                    contentDescription = "Daily completion this week: " + values.joinToString { "${it.toInt()}%" },
                )
            }
        }

        val top = tasks.filter { !it.completed && !it.skipped && it.endMin > nowMin && it.category !in setOf("COLLEGE", "COMMUTE") }
            .sortedWith(compareByDescending<PlannedTaskEntity> { it.priority }.thenBy { it.startMin }).take(3)
        item { SectionTitle("Top 3", action = "Planner", onAction = { go(Tab.PLANNER.route) }) }
        if (top.isEmpty()) item { EmptyHint("Nothing left that needs you today.") }
        items(top, key = { "top${it.id}" }) { t -> TopTaskRow(t, vm::toggle) { go(Routes.focus(t.category, t.id, Metrics.duration(t))) } }

        item {
            SectionTitle("Schedule")
            ScheduleStrip(tasks, nowMin)
        }

        item {
            SectionTitle("Vitals")
            val gymTask = tasks.firstOrNull { it.category == Category.FITNESS.name }
            val coveredPct = if (syllabus.isEmpty()) null else syllabus.count { it.covered } * 100 / syllabus.size
            val tiles = listOf<@Composable (Modifier) -> Unit>(
                { m -> MetricTile(m, "Career", "${(careerMin / 60.0).fmt()}h", "of ${p.careerHoursDaily.fmt()}h today", cat.of(Category.CAREER), careerMin / careerTarget.toFloat()) { go(Tab.CAREER.route) } },
                { m ->
                    val status = when {
                        workouts.any { it.finishedAt != null } -> "Done"
                        workouts.isNotEmpty() -> "In progress"
                        gymTask == null -> "Rest day"
                        else -> "Planned"
                    }
                    MetricTile(m, "Gym", status, SeedData.split[today.dayOfWeek.value] ?: "", cat.of(Category.FITNESS), null) { go(Routes.FITNESS) }
                },
                { m -> MetricTile(m, "Academics", coveredPct?.let { "$it%" } ?: "None", if (coveredPct == null) "Add subjects" else "syllabus covered", cat.of(Category.ACADEMICS), coveredPct?.div(100f)) { go(Routes.ACADEMICS) } },
                { m -> MetricTile(m, "Protein", totals.proteinG?.let { "${it.toInt()}g" } ?: "None", "${p.proteinMinG}–${p.proteinMaxG} g target", cat.of(Category.FITNESS), (totals.proteinG ?: 0.0).toFloat() / p.proteinMinG) { go(Routes.NUTRITION) } },
                { m -> WaterTile(m, waterMl, p.waterTargetMl, glass) { vm.addWater(glass) } },
                { m ->
                    val s = sleep
                    MetricTile(
                        m, "Sleep", s?.let { "${Metrics.sleepHours(it.bedMin, it.wakeMin).fmt()}h" } ?: "None",
                        s?.let { if (Metrics.sleepOnTarget(it.bedMin, it.wakeMin)) "On target 22:30–06:30" else "Off target" } ?: "Log last night",
                        cat.of(Category.HEALTH), null,
                    ) { go(Routes.NUTRITION) }
                },
            )
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                tiles.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { row.forEach { it(Modifier.weight(1f)) } }
                }
            }
        }

        item { SectionTitle("Habits") }
        item {
            AscendCard(contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)) {
                if (habits.isEmpty()) EmptyHint("No habits yet.", Modifier.padding(horizontal = 10.dp))
                habits.forEach { h ->
                    val checked = h.id in checkedIds
                    ChecklistRow(h.title, null, checked, cat.of(Category.HEALTH), { vm.toggleHabit(h, checked) })
                }
            }
        }
    }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
}

@Composable
private fun RingLegend(color: Color, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(8.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun FocusInProgressChip(go: (String) -> Unit) {
    val store = (LocalContext.current.applicationContext as AscendApp).container.focusStore
    val active by store.active.collectAsState(initial = null)
    val session = active ?: return
    var now by remember { mutableLongStateOf(SystemWallClock.nowMs()) }
    LaunchedEffect(session) {
        while (true) {
            now = SystemWallClock.nowMs()
            delay(1000)
        }
    }
    val left = (FocusTimer.remainingMs(session, now) / 1000).toInt()
    AssistChip(
        onClick = { go(Routes.focus()) },
        label = { Text("Focus in progress \u00b7 %02d:%02d left".format(left / 60, left % 60)) },
        leadingIcon = { Icon(Icons.Rounded.Timer, null, Modifier.size(18.dp)) },
        modifier = Modifier.padding(bottom = 12.dp).heightIn(min = 48.dp),
    )
}

/**
 * Home's focal point: the block happening now (or next), with one-tap Start focus and Done.
 * Fixed blocks (college, commute) are shown but never offered for focus.
 */
@Composable
private fun NextUpHero(tasks: List<PlannedTaskEntity>, nowMin: Int, onToggle: (PlannedTaskEntity) -> Unit, go: (String) -> Unit) {
    val next = tasks.firstOrNull { !it.completed && !it.skipped && it.endMin > nowMin }
    val now = next != null && nowMin >= next.startMin
    val cat = next?.let { Category.of(it.category) }
    val accent = cat?.let { LocalCategoryColors.current.of(it) } ?: MaterialTheme.colorScheme.primary
    Surface(
        shape = SquircleShape(32.dp), color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
    ) {
        Column(Modifier.padding(22.dp)) {
            FocusInProgressChip(go)
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(
                        when { next == null -> "Clear for today"; now -> "Now"; else -> "Next at ${ScheduleRules.format(next.startMin)}" },
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f),
                    )
                    Text(
                        next?.title ?: "Nothing left on the plan",
                        style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onPrimary,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                    if (next != null) Text(
                        "${ScheduleRules.format(next.startMin)} to ${ScheduleRules.format(next.endMin)}, ${cat!!.label}",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                    )
                }
                CloudMark(Modifier.size(64.dp), progress = if (next == null) 1f else 0.35f, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f))
            }
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val focusable = cat?.focusable ?: true
                if (focusable) Button(
                    onClick = { go(if (next != null) Routes.focus(next.category, next.id, Metrics.duration(next)) else Routes.focus(minutes = 25)) },
                    shape = CircleShape, modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.onPrimary, contentColor = MaterialTheme.colorScheme.primary),
                ) { Icon(Icons.Rounded.PlayArrow, null); Spacer(Modifier.width(6.dp)); Text("Start focus") }
                if (next != null) OutlinedButton(
                    onClick = { onToggle(next) }, shape = CircleShape, modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.onPrimary),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onPrimary),
                ) { Icon(Icons.Rounded.Check, null); Spacer(Modifier.width(6.dp)); Text("Mark done") }
            }
        }
    }
}

@Composable
private fun TopTaskRow(t: PlannedTaskEntity, onToggle: (PlannedTaskEntity) -> Unit, onFocus: () -> Unit) {
    val c = LocalCategoryColors.current.of(Category.of(t.category))
    AscendCard(Modifier.fillMaxWidth().padding(bottom = 10.dp), contentPadding = PaddingValues(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CheckMark(t.completed, c, { onToggle(t) }, t.title)
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                Text(t.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${ScheduleRules.format(t.startMin)}–${ScheduleRules.format(t.endMin)}, ${Category.of(t.category).label}",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (Category.of(t.category).focusable) {
                IconButton(onClick = onFocus) { Icon(Icons.Rounded.Timer, "Focus on ${t.title}", tint = c) }
            }
        }
    }
}

@Composable
private fun ScheduleStrip(tasks: List<PlannedTaskEntity>, nowMin: Int) {
    val cat = LocalCategoryColors.current
    val startIndex = tasks.indexOfFirst { it.endMin > nowMin }.coerceAtLeast(0)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), state = androidx.compose.foundation.lazy.rememberLazyListState(startIndex)) {
        items(tasks, key = { it.id }) { t ->
            val now = nowMin in t.startMin until t.endMin
            val c = cat.of(Category.of(t.category))
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (now) c.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.width(150.dp),
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CategoryDot(Category.of(t.category), 8.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (now) "Now" else ScheduleRules.format(t.startMin),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (now) c else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (now) FontWeight.Bold else null,
                        )
                        if (t.completed) {
                            Spacer(Modifier.weight(1f))
                            Icon(Icons.Rounded.CheckCircle, "Done", tint = c, modifier = Modifier.size(16.dp))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(t.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis, minLines = 2)
                }
            }
        }
    }
}

@Composable
fun MetricTile(modifier: Modifier, label: String, value: String, sub: String, color: Color, progress: Float?, onClick: () -> Unit) {
    AscendCard(modifier, onClick = onClick, contentPadding = PaddingValues(16.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = color)
        Spacer(Modifier.height(6.dp))
        Text(value, style = MaterialTheme.typography.headlineMedium, maxLines = 1)
        Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (progress != null) {
            Spacer(Modifier.height(10.dp))
            PillProgress(progress, color, height = 6.dp)
        }
    }
}

@Composable
private fun WaterTile(modifier: Modifier, ml: Int, target: Int, glass: Int, onAdd: () -> Unit) {
    val c = LocalCategoryColors.current.of(Category.COLLEGE)
    AscendCard(modifier, contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Water", style = MaterialTheme.typography.labelLarge, color = c, modifier = Modifier.weight(1f))
            FilledTonalIconButton(onClick = onAdd, modifier = Modifier.size(40.dp)) { Icon(Icons.Rounded.Add, "Add $glass ml of water") }
        }
        Text("${"%.1f".format(ml / 1000.0)}L", style = MaterialTheme.typography.headlineMedium)
        Text("of ${"%.1f".format(target / 1000.0)} L", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        PillProgress(ml / target.toFloat(), c, height = 6.dp)
    }
}

/** Month money at a glance; tapping opens the Money tab. Shows spend when no limits are set. */
@Composable
private fun MoneyStrip(ins: com.ascend.app.domain.MonthInsights, pending: Int, onOpen: () -> Unit) {
    val colors = LocalCategoryColors.current
    val hasLimits = ins.totalLimitMinor > 0
    Surface(onClick = onOpen, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.AccountBalanceWallet, null, tint = colors.moneyUp)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(
                    when {
                        hasLimits && ins.leftMinor >= 0 -> "${Inr.format(ins.leftMinor)} left this month"
                        hasLimits -> "${Inr.format(-ins.leftMinor)} over budget"
                        else -> "${Inr.format(ins.totalSpentMinor)} spent this month"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = if (hasLimits && ins.leftMinor < 0) colors.moneyDown else MaterialTheme.colorScheme.onSurface,
                )
                ins.pace.firstOrNull { it.overPace }?.let {
                    Text("${it.name} is on pace to overshoot by ${Inr.format(((it.projectedOvershootMinor + 50) / 100) * 100)}", style = MaterialTheme.typography.bodySmall, color = colors.moneyDown)
                } ?: Text(if (hasLimits) "of ${Inr.format(ins.totalLimitMinor)} budgeted" else "Set monthly limits in Money", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (pending > 0) Text("$pending to review", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
}

/** Evening recap built only from today's own records; nothing is estimated. */
@Composable
private fun DaySummary(
    tasks: List<PlannedTaskEntity>, focus: List<FocusSessionEntity>, workouts: List<WorkoutSessionEntity>, waterMl: Int, spentMinor: Long,
) {
    val done = tasks.count { it.completed }
    val counted = tasks.count { !it.skipped }
    val focusMin = focus.sumOf { it.actualSeconds } / 60
    val lines = buildList {
        add("$done of $counted blocks done")
        if (focusMin > 0) add("$focusMin min focused")
        if (workouts.any { it.finishedAt != null }) add("Workout finished")
        if (waterMl > 0) add("${"%.1f".format(waterMl / 1000.0)} L water")
        add(if (spentMinor > 0) "${Inr.format(spentMinor)} spent" else "Nothing spent")
    }
    Column(Modifier.fillMaxWidth().padding(top = 24.dp)) {
        Text("Your day", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        lines.forEach { Text(it, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(vertical = 2.dp)) }
        val missed = tasks.count { !it.completed && !it.skipped && it.endMin <= Dates.nowMinutes() && Category.of(it.category).focusable }
        if (missed > 0) Text("$missed focus blocks to recover in Planner", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp))
    }
}
