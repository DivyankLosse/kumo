package com.ascend.app.ui.screens

import androidx.compose.material3.ripple
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.ascend.app.ui.components.pressScale
import com.ascend.app.ui.components.RollingText
import androidx.compose.foundation.verticalScroll

import androidx.compose.foundation.rememberScrollState

import androidx.compose.ui.focus.focusRequester

import androidx.compose.ui.focus.FocusRequester

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ascend.app.data.local.*
import com.ascend.app.di.AppContainer
import com.ascend.app.domain.Dates
import com.ascend.app.domain.Inr
import com.ascend.app.domain.BudgetInsights
import com.ascend.app.domain.MonthInsights
import com.ascend.app.domain.parse.CategoryGuesser
import com.ascend.app.ui.brand.CloudMark
import com.ascend.app.ui.components.*
import com.ascend.app.ui.navigation.Routes
import com.ascend.app.ui.navigation.appViewModel
import com.ascend.app.ui.theme.LocalCategoryColors
import com.ascend.app.ui.theme.LocalReduceMotion
import com.ascend.app.ui.theme.Motion
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalCoroutinesApi::class)
class MoneyViewModel(private val c: AppContainer) : BaseViewModel() {
    val month = MutableStateFlow(YearMonth.now())
    val messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    private var lastDeleted: MoneyTransactionEntity? = null

    init {
        io { c.awaitReady(); c.money.postDueRecurring(Dates.today()) }
    }

    val categories = c.money.observeCategories().state(emptyList())
    val pending = c.money.observePending().state(emptyList())
    val recurring = c.money.observeRecurring().state(emptyList())
    val goals = c.money.observeGoals().state(emptyList())
    val people = c.money.observePeople().state(emptyList())
    val balances = c.money.observePersonBalances().state(emptyList())

    val transactions = month.flatMapLatest { m ->
        c.money.observeConfirmedBetween(m.atDay(1).toEpochDay(), m.atEndOfMonth().toEpochDay())
    }.state(emptyList())

    val insights = combine(transactions, categories, month) { tx, cats, m ->
        val today = Dates.today()
        // Past months are measured at their last day; future months have not started.
        val asOf = when {
            m.isBefore(YearMonth.from(today)) -> m.atEndOfMonth()
            m.isAfter(YearMonth.from(today)) -> m.atDay(1).minusDays(1)
            else -> today
        }
        BudgetInsights.month(tx, cats, asOf.toEpochDay(), m.atDay(1).toEpochDay(), m.lengthOfMonth())
    }.state(null)

    fun shift(by: Long) { month.value = month.value.plusMonths(by) }

    fun save(t: MoneyTransactionEntity) = io {
        c.money.upsertTransaction(if (t.createdAt == 0L) t.copy(createdAt = System.currentTimeMillis()) else t)
        messages.tryEmit(if (t.id == 0L) "Logged ${Inr.format(t.amountMinor)}" else "Saved")
    }
    fun delete(t: MoneyTransactionEntity) = io {
        lastDeleted = t
        c.money.deleteTransaction(t.id)
        messages.tryEmit("Deleted ${Inr.format(t.amountMinor)}")
    }
    fun undoDelete() = io { lastDeleted?.let { c.money.upsertTransaction(it); lastDeleted = null } }
    fun setLimit(cat: MoneyCategoryEntity, limitMinor: Long?) = io { c.money.upsertCategory(cat.copy(monthlyLimitMinor = limitMinor)) }
    fun saveRecurring(r: RecurringItemEntity) = io { c.money.upsertRecurring(r) }
    fun deleteRecurring(r: RecurringItemEntity) = io { c.money.deleteRecurring(r.id) }
    fun saveGoal(g: SavingsGoalEntity) = io { c.money.upsertGoal(if (g.createdAt == 0L) g.copy(createdAt = System.currentTimeMillis()) else g) }
    fun deleteGoal(g: SavingsGoalEntity) = io { c.money.deleteGoal(g.id) }
    fun addSplit(personName: String, amountMinor: Long, theyOwe: Boolean, note: String) = io {
        val existing = people.value.firstOrNull { it.name.equals(personName.trim(), ignoreCase = true) }
        val id = existing?.id ?: c.money.upsertPerson(PersonEntity(name = personName.trim()))
        c.money.addSplit(id, if (theyOwe) amountMinor else -amountMinor, note, Dates.todayEpoch())
    }
    fun settle(personId: Long) = io { c.money.settlePerson(personId); messages.tryEmit("Settled up") }
}

private val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy")
private val dayFmt = DateTimeFormatter.ofPattern("EEE d MMM")

fun moneyIcon(key: String): ImageVector = when (key.lowercase()) {
    "food" -> Icons.Rounded.Restaurant
    "transport" -> Icons.Rounded.DirectionsBus
    "rent" -> Icons.Rounded.Home
    "bills" -> Icons.Rounded.Receipt
    "groceries" -> Icons.Rounded.ShoppingBasket
    "shopping" -> Icons.Rounded.ShoppingBag
    "health" -> Icons.Rounded.LocalHospital
    "education" -> Icons.Rounded.School
    "entertainment" -> Icons.Rounded.Movie
    "subscriptions" -> Icons.Rounded.Autorenew
    "salary", "stipend", "allowance", "income" -> Icons.Rounded.Payments
    else -> Icons.Rounded.Category
}

private sealed interface MoneySheet {
    data class Edit(val tx: MoneyTransactionEntity) : MoneySheet
    data class Limit(val cat: MoneyCategoryEntity) : MoneySheet
    data class Recurring(val item: RecurringItemEntity) : MoneySheet
    data class Goal(val goal: SavingsGoalEntity) : MoneySheet
    data class AddToGoal(val goal: SavingsGoalEntity) : MoneySheet
    data object Split : MoneySheet
}

@Composable
fun MoneyScreen(go: (String) -> Unit) {
    val vm = appViewModel { MoneyViewModel(it) }
    val month by vm.month.collectAsState()
    val cats by vm.categories.collectAsState()
    val pending by vm.pending.collectAsState()
    val tx by vm.transactions.collectAsState()
    val ins by vm.insights.collectAsState()
    val recurring by vm.recurring.collectAsState()
    val goals by vm.goals.collectAsState()
    val balances by vm.balances.collectAsState()
    val colors = LocalCategoryColors.current
    var sheet by remember { mutableStateOf<MoneySheet?>(null) }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        vm.messages.collect { msg ->
            val undo = msg.startsWith("Deleted")
            val r = snackbar.showSnackbar(msg, actionLabel = if (undo) "Undo" else null, duration = SnackbarDuration.Short)
            if (undo && r == SnackbarResult.ActionPerformed) vm.undoDelete()
        }
    }
    val today = Dates.today()
    val catById = cats.associateBy { it.id }
    val newExpense = { MoneyTransactionEntity(date = today.toEpochDay(), amountMinor = 0, type = MoneyType.EXPENSE) }
    val newIncome = { MoneyTransactionEntity(date = today.toEpochDay(), amountMinor = 0, type = MoneyType.INCOME) }

    Scaffold(containerColor = MaterialTheme.colorScheme.background, snackbarHost = { SnackbarHost(snackbar) }) { pad ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, top = pad.calculateTopPadding(), bottom = 48.dp),
        ) {
            item {
                Spacer(Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
                Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Money", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f))
                    IconButton(onClick = { vm.shift(-1) }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Previous month") }
                    Text(month.format(monthFmt), style = MaterialTheme.typography.labelLarge)
                    IconButton(onClick = { vm.shift(1) }) { Icon(Icons.AutoMirrored.Rounded.ArrowForward, "Next month") }
                }
            }
            item { MoneyFocal(ins, month, today, limitedCumulative(tx, cats, month, today)) }
            item { QuickAddBar(Modifier.padding(top = 16.dp)) { msg -> vm.messages.tryEmit(msg) } }
            if (pending.isNotEmpty()) item {
                Surface(
                    onClick = { go(Routes.MONEY_REVIEW) }, shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Inbox, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("${pending.size} to review", style = MaterialTheme.typography.titleMedium)
                            Text(pendingSourceLine(pending), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, "Open review")
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { sheet = MoneySheet.Edit(newExpense()) }, shape = CircleShape, modifier = Modifier.weight(1.3f).heightIn(min = 56.dp)) {
                        Icon(Icons.Rounded.Remove, null); Spacer(Modifier.width(4.dp)); Text("Add expense", maxLines = 1)
                    }
                    OutlinedButton(onClick = { sheet = MoneySheet.Edit(newIncome()) }, shape = CircleShape, modifier = Modifier.weight(1f).heightIn(min = 56.dp)) {
                        Icon(Icons.Rounded.Add, null); Spacer(Modifier.width(4.dp)); Text("Income", maxLines = 1)
                    }
                    ReceiptScanButton(Modifier.heightIn(min = 56.dp)) { guess ->
                        sheet = MoneySheet.Edit(newExpense().copy(
                            amountMinor = guess.totalMinor ?: 0, merchant = guess.merchant,
                            date = guess.date?.toEpochDay() ?: today.toEpochDay(), source = MoneySource.RECEIPT,
                            categoryId = guess.merchant?.let { m -> CategoryGuesser.guess(m) }?.let { n -> cats.firstOrNull { it.name == n }?.id },
                        ))
                    }
                }
            }
            ins?.let { i ->
                val over = i.pace.filter { it.overPace }.sortedByDescending { it.projectedOvershootMinor }
                if (over.isNotEmpty() || i.recurringShare > 0.0) item {
                    Column(Modifier.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        over.take(2).forEach { p ->
                            InsightLine(Icons.Rounded.TrendingUp, colors.moneyDown, "${p.name} is on pace to overshoot by ${wholeRupees(p.projectedOvershootMinor)} this month")
                        }
                        if (i.totalSpentMinor > 0 && i.recurringShare >= 0.05) {
                            InsightLine(Icons.Rounded.Autorenew, MaterialTheme.colorScheme.secondary, "Recurring payments are ${(i.recurringShare * 100).toInt()}% of spending")
                        }
                    }
                }
            }

            item { SectionTitle("Budgets", action = "Set limits", onAction = { cats.firstOrNull { it.kind == MoneyType.EXPENSE }?.let { sheet = MoneySheet.Limit(it) } }) }
            val expenseCats = cats.filter { it.kind == MoneyType.EXPENSE && !it.archived }
            val shown = expenseCats.filter { (ins?.spentByCategory?.get(it.id) ?: 0) > 0 || it.monthlyLimitMinor != null }
            if (shown.isEmpty()) item { EmptyHint("Log an expense or set a monthly limit to see budgets here.") }
            items(shown, key = { "cat${it.id}" }) { cat ->
                val spent = ins?.spentByCategory?.get(cat.id) ?: 0L
                val pace = ins?.pace?.firstOrNull { it.categoryId == cat.id }
                BudgetRow(cat, spent, pace?.overPace == true) { sheet = MoneySheet.Limit(cat) }
            }

            item { SectionTitle("Recent") }
            if (tx.isEmpty()) item {
                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    CloudMark(Modifier.size(48.dp), color = MaterialTheme.colorScheme.surfaceContainerHighest)
                    Spacer(Modifier.width(12.dp))
                    Text("Nothing logged in ${month.format(monthFmt)} yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            tx.sortedWith(compareByDescending<MoneyTransactionEntity> { it.date }.thenByDescending { it.createdAt })
                .groupBy { it.date }.forEach { (date, list) ->
                    item(key = "d$date") {
                        Text(
                            if (date == today.toEpochDay()) "Today" else LocalDate.ofEpochDay(date).format(dayFmt),
                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                        )
                    }
                    items(list, key = { "t${it.id}" }) { t ->
                        TransactionRow(t, catById[t.categoryId], Modifier.animateItem()) { sheet = MoneySheet.Edit(t) }
                    }
                }

            item { SectionTitle("Subscriptions and bills", action = "Add", onAction = { sheet = MoneySheet.Recurring(RecurringItemEntity(name = "", amountMinor = 0, dayOfMonth = today.dayOfMonth.coerceAtMost(28))) }) }
            if (recurring.isEmpty()) item { EmptyHint("Add rent, phone or Netflix. Each month they appear in review for you to confirm.") }
            items(recurring, key = { "r${it.id}" }) { r ->
                ListRow(Icons.Rounded.Autorenew, r.name, "Every month on day ${r.dayOfMonth}" + if (!r.active) ", paused" else "", Inr.format(r.amountMinor)) { sheet = MoneySheet.Recurring(r) }
            }

            item { SectionTitle("Savings goals", action = "Add", onAction = { sheet = MoneySheet.Goal(SavingsGoalEntity(name = "", targetMinor = 0)) }) }
            if (goals.isEmpty()) item { EmptyHint("A laptop, a trip, an emergency fund. Track what you set aside.") }
            items(goals, key = { "g${it.id}" }) { g -> GoalRow(g, onAdd = { sheet = MoneySheet.AddToGoal(g) }, onEdit = { sheet = MoneySheet.Goal(g) }) }

            item { SectionTitle("Splits", action = "Add", onAction = { sheet = MoneySheet.Split }) }
            val open = balances.filter { it.netMinor != 0L }
            if (open.isEmpty()) item { EmptyHint("Nobody owes anybody. Add a split after a shared bill.") }
            items(open, key = { "p${it.personId}" }) { b ->
                val theyOwe = b.netMinor > 0
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                        Text(b.name.take(1).uppercase(), style = MaterialTheme.typography.titleMedium)
                    }
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(b.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (theyOwe) "Owes you ${Inr.format(b.netMinor)}" else "You owe ${Inr.format(-b.netMinor)}",
                            style = MaterialTheme.typography.bodySmall, color = if (theyOwe) colors.moneyUp else colors.moneyDown,
                        )
                    }
                    TextButton(onClick = { vm.settle(b.personId) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Settle up") }
                }
            }
        }
    }

    when (val s = sheet) {
        is MoneySheet.Edit -> TransactionSheet(s.tx, cats, onDismiss = { sheet = null }, onDelete = { vm.delete(s.tx); sheet = null }) { vm.save(it); sheet = null }
        is MoneySheet.Limit -> LimitDialog(s.cat, cats.filter { it.kind == MoneyType.EXPENSE && !it.archived }, onDismiss = { sheet = null }) { cat, limit -> vm.setLimit(cat, limit) }
        is MoneySheet.Recurring -> RecurringDialog(s.item, cats, onDismiss = { sheet = null }, onDelete = { vm.deleteRecurring(s.item); sheet = null }) { vm.saveRecurring(it); sheet = null }
        is MoneySheet.Goal -> FormDialog(
            if (s.goal.id == 0L) "New savings goal" else "Edit goal",
            listOf(FieldSpec("Goal", s.goal.name), FieldSpec("Target amount (₹)", if (s.goal.targetMinor > 0) Inr.plain(s.goal.targetMinor) else "", numeric = true)),
            onDismiss = { sheet = null },
            validate = { v -> if (v[0].isBlank() || (Inr.parse(v[1]) ?: 0) <= 0) "Add a name and a target amount" else null },
        ) { v -> vm.saveGoal(s.goal.copy(name = v[0], targetMinor = Inr.parse(v[1])!!)); sheet = null }
        is MoneySheet.AddToGoal -> FormDialog(
            "Add to ${s.goal.name}", listOf(FieldSpec("Amount set aside (₹)", numeric = true)), confirm = "Add",
            onDismiss = { sheet = null }, validate = { v -> if ((Inr.parse(v[0]) ?: 0) <= 0) "Enter an amount" else null },
        ) { v -> vm.saveGoal(s.goal.copy(savedMinor = s.goal.savedMinor + Inr.parse(v[0])!!)); sheet = null }
        MoneySheet.Split -> SplitDialog(onDismiss = { sheet = null }) { name, amount, theyOwe, note -> vm.addSplit(name, amount, theyOwe, note); sheet = null }
        null -> Unit
    }
}

private fun pendingSourceLine(p: List<MoneyTransactionEntity>): String {
    val sms = p.count { it.source == MoneySource.SMS }
    val rec = p.count { it.source == MoneySource.RECURRING }
    return listOfNotNull(if (sms > 0) "$sms from bank SMS" else null, if (rec > 0) "$rec recurring due" else null)
        .joinToString(", ").ifBlank { "Confirm before they count" }
}

/** The one focal number on this screen: what's left of the budget, or what's been spent when no limits exist. */
@Composable
private fun MoneyFocal(ins: MonthInsights?, month: YearMonth, today: LocalDate, limitedSeries: List<Long>) {
    val colors = LocalCategoryColors.current
    val reduce = LocalReduceMotion.current
    val i = ins ?: return
    val hasLimits = i.totalLimitMinor > 0
    val focal = if (hasLimits) i.leftMinor else i.totalSpentMinor
    val isCurrent = YearMonth.from(today) == month
    Column(Modifier.padding(top = 12.dp)) {
        RollingText(
            when {
                !hasLimits -> "${Inr.format(focal)} spent"
                focal >= 0 -> "${Inr.format(focal)} left"
                else -> "${Inr.format(-focal)} over"
            },
            value = focal,
            style = MaterialTheme.typography.displayLarge,
            color = if (hasLimits && focal < 0) colors.moneyDown else MaterialTheme.colorScheme.onSurface,
        )
        Text(
            buildString {
                if (hasLimits) append("of ${Inr.format(i.totalLimitMinor)} budgeted") else append("No monthly limits set")
                if (isCurrent) append(", day ${today.dayOfMonth} of ${month.lengthOfMonth()}")
                if (i.totalIncomeMinor > 0) append(". Income ${Inr.format(i.totalIncomeMinor)}")
            },
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // With limits, the chart tracks only budgeted categories so it agrees with "left"; without, total spend and no pace line.
        val series = if (hasLimits) limitedSeries else i.dailyCumulativeMinor
        if (series.size >= 2 && series.last() > 0) {
            Spacer(Modifier.height(16.dp))
            PaceChart(series, if (hasLimits) i.totalLimitMinor else 0L, month.lengthOfMonth(), Modifier.fillMaxWidth().height(120.dp))
        }
    }
}

/** Daily running total of confirmed spend in categories that have a monthly limit, day 1 to today (or month end). */
private fun limitedCumulative(tx: List<MoneyTransactionEntity>, cats: List<MoneyCategoryEntity>, month: YearMonth, today: LocalDate): List<Long> {
    val limited = cats.filter { it.monthlyLimitMinor != null && !it.archived }.map { it.id }.toSet()
    if (limited.isEmpty()) return emptyList()
    val days = when {
        month.isBefore(YearMonth.from(today)) -> month.lengthOfMonth()
        month.isAfter(YearMonth.from(today)) -> 0
        else -> today.dayOfMonth
    }
    val start = month.atDay(1).toEpochDay()
    val byDay = tx.filter { it.type == MoneyType.EXPENSE && it.categoryId in limited }.groupBy { (it.date - start).toInt() }
    var run = 0L
    return (0 until days).map { d -> run += byDay[d].orEmpty().sumOf { it.amountMinor }; run }
}

/** Projections are estimates, so show them in whole rupees rather than false paise precision. */
private fun wholeRupees(minor: Long) = Inr.format(((minor + 50) / 100) * 100)

/** Cumulative spend line against an even-pace line from 0 to the monthly limit. */
@Composable
private fun PaceChart(cumulative: List<Long>, limitMinor: Long, daysInMonth: Int, modifier: Modifier) {
    val line = LocalCategoryColors.current.moneyDown
    val guide = MaterialTheme.colorScheme.outline
    val max = maxOf(cumulative.max(), limitMinor).coerceAtLeast(1L).toFloat()
    val last = cumulative.last()
    val paceNow = if (limitMinor > 0) limitMinor * cumulative.size / daysInMonth else null
    val over = paceNow != null && last > paceNow
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().weight(1f).semantics {
            contentDescription = "Spent ${Inr.format(last)} so far" + (paceNow?.let { if (over) ", above even pace of ${Inr.format(it)}" else ", within even pace of ${Inr.format(it)}" } ?: "")
        }) {
            val stepX = size.width / (daysInMonth - 1).coerceAtLeast(1)
            fun y(v: Long) = size.height - (v / max) * size.height
            if (limitMinor > 0) drawLine(guide, Offset(0f, size.height), Offset(size.width, y(limitMinor)), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)))
            val p = Path()
            cumulative.forEachIndexed { i, v -> if (i == 0) p.moveTo(0f, y(v)) else p.lineTo(i * stepX, y(v)) }
            drawPath(p, line, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
            drawCircle(line, 5.dp.toPx(), Offset((cumulative.size - 1) * stepX, y(last)))
        }
        if (paceNow != null) Text(
            if (over) "${wholeRupees(last - paceNow)} over even pace" else "${wholeRupees(paceNow - last)} under even pace",
            style = MaterialTheme.typography.labelMedium,
            color = if (over) line else LocalCategoryColors.current.moneyUp, modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun InsightLine(icon: ImageVector, color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = color, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun BudgetRow(cat: MoneyCategoryEntity, spent: Long, overPace: Boolean, onClick: () -> Unit) {
    val colors = LocalCategoryColors.current
    val limit = cat.monthlyLimitMinor
    val bar = if (overPace || (limit != null && spent > limit)) colors.moneyDown else MaterialTheme.colorScheme.primary
    val press1 = remember { MutableInteractionSource() }
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).pressScale(press1).clickable(interactionSource = press1, indication = ripple(), onClickLabel = "Set limit for ${cat.name}", onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        Icon(moneyIcon(cat.iconKey), null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Row {
                Text(cat.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(
                    if (limit != null) "${Inr.format(spent)} of ${Inr.format(limit)}" else Inr.format(spent),
                    style = MaterialTheme.typography.labelLarge, color = if (limit != null && spent > limit) colors.moneyDown else MaterialTheme.colorScheme.onSurface,
                )
            }
            if (limit != null) {
                Spacer(Modifier.height(6.dp))
                PillProgress(spent / limit.toFloat(), bar, height = 6.dp)
            }
        }
    }
}

@Composable
private fun TransactionRow(t: MoneyTransactionEntity, cat: MoneyCategoryEntity?, modifier: Modifier, onClick: () -> Unit) {
    val colors = LocalCategoryColors.current
    val income = t.type == MoneyType.INCOME
    val press2 = remember { MutableInteractionSource() }
    Row(modifier.fillMaxWidth().heightIn(min = 56.dp).pressScale(press2).clickable(interactionSource = press2, indication = ripple(), onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
            Icon(moneyIcon(cat?.iconKey ?: ""), null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
        val title = t.merchant?.ifBlank { null } ?: t.note.ifBlank { cat?.name ?: "Uncategorised" }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(cat?.name?.takeIf { it != title }, when (t.source) { MoneySource.SMS -> "from SMS"; MoneySource.RECEIPT -> "from receipt"; MoneySource.RECURRING -> "recurring"; else -> null })
                    .joinToString(", "),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            (if (income) "+" else "") + Inr.format(t.amountMinor),
            style = MaterialTheme.typography.titleMedium, color = if (income) colors.moneyUp else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ListRow(icon: ImageVector, title: String, sub: String, trailing: String, onClick: () -> Unit) {
    val press3 = remember { MutableInteractionSource() }
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).pressScale(press3).clickable(interactionSource = press3, indication = ripple(), onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(trailing, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun GoalRow(g: SavingsGoalEntity, onAdd: () -> Unit, onEdit: () -> Unit) {
    val pct = if (g.targetMinor > 0) g.savedMinor / g.targetMinor.toFloat() else 0f
    val press4 = remember { MutableInteractionSource() }
    Column(Modifier.fillMaxWidth().pressScale(press4).clickable(interactionSource = press4, indication = ripple(), onClick = onEdit).padding(vertical = 10.dp).animateContentSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(g.name, style = MaterialTheme.typography.titleMedium)
                Text("${Inr.format(g.savedMinor)} of ${Inr.format(g.targetMinor)}, ${(pct * 100).toInt().coerceAtMost(100)}%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FilledTonalButton(onClick = onAdd, shape = CircleShape, modifier = Modifier.heightIn(min = 44.dp)) { Text("Add") }
        }
        Spacer(Modifier.height(8.dp))
        PillProgress(pct, LocalCategoryColors.current.moneyUp, height = 8.dp)
    }
}

@Composable
fun sunriseChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
    selectedLabelColor = MaterialTheme.colorScheme.onSurface,
    selectedLeadingIconColor = MaterialTheme.colorScheme.primary,
)

@Composable
fun sunriseChipBorder(selected: Boolean) = FilterChipDefaults.filterChipBorder(
    enabled = true, selected = selected,
    selectedBorderColor = MaterialTheme.colorScheme.primary, selectedBorderWidth = 1.5.dp,
)

/** Add/edit sheet: a large amount, type toggle, category chips, merchant/note, date. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionSheet(
    initial: MoneyTransactionEntity,
    categories: List<MoneyCategoryEntity>,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onSave: (MoneyTransactionEntity) -> Unit,
) {
    var type by remember { mutableStateOf(initial.type) }
    var amount by remember { mutableStateOf(if (initial.amountMinor > 0) Inr.plain(initial.amountMinor).removeSuffix(".00") else "") }
    var categoryId by remember { mutableStateOf(initial.categoryId) }
    var merchant by remember { mutableStateOf(initial.merchant ?: initial.note) }
    var date by remember { mutableStateOf(LocalDate.ofEpochDay(initial.date)) }
    var pickDate by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val visibleCats = categories.filter { it.kind == type && !it.archived }
    val amountFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (initial.amountMinor == 0L) runCatching { amountFocus.requestFocus() } }
    ModalBottomSheet(
        onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainer,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.padding(horizontal = ScreenPadding).padding(bottom = 24.dp).navigationBarsPadding().imePadding().verticalScroll(rememberScrollState())) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf(MoneyType.EXPENSE to "Expense", MoneyType.INCOME to "Income").forEachIndexed { i, (t, label) ->
                    SegmentedButton(type == t, { type = t; categoryId = null }, SegmentedButtonDefaults.itemShape(i, 2)) { Text(label) }
                }
            }
            if (initial.source == MoneySource.RECEIPT && initial.id == 0L) Text(
                "Read from your receipt on this phone. Check the amount before saving.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp),
            )
            Row(Modifier.fillMaxWidth().padding(vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("₹", style = MaterialTheme.typography.displayLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(6.dp))
                BasicTextField(
                    value = amount, onValueChange = { amount = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(12); error = null },
                    textStyle = MaterialTheme.typography.displayLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary), singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    decorationBox = { inner -> Box { if (amount.isEmpty()) Text("0", style = MaterialTheme.typography.displayLarge, color = MaterialTheme.colorScheme.outline); inner() } },
                    modifier = Modifier.weight(1f).focusRequester(amountFocus),
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                visibleCats.forEach { c ->
                    FilterChip(
                        categoryId == c.id, { categoryId = if (categoryId == c.id) null else c.id },
                        label = { Text(c.name) }, leadingIcon = { Icon(moneyIcon(c.iconKey), null, Modifier.size(18.dp)) },
                        modifier = Modifier.heightIn(min = 40.dp), colors = sunriseChipColors(), border = sunriseChipBorder(categoryId == c.id),
                    )
                }
            }
            OutlinedTextField(
                merchant, {
                    merchant = it
                    if (categoryId == null) CategoryGuesser.guess(it)?.let { n -> visibleCats.firstOrNull { c -> c.name == n }?.let { c -> categoryId = c.id } }
                },
                label = { Text(if (type == MoneyType.INCOME) "From or note" else "Merchant or note") }, singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
            )
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                AssistChip(onClick = { pickDate = true }, label = { Text(if (date == Dates.today()) "Today" else date.format(dayFmt)) }, leadingIcon = { Icon(Icons.Rounded.Event, null) })
                Spacer(Modifier.weight(1f))
                if (onDelete != null && initial.id != 0L) TextButton(onClick = onDelete) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Button(
                onClick = {
                    val minor = Inr.parse(amount)
                    if (minor == null || minor <= 0) { error = "Enter an amount"; return@Button }
                    onSave(initial.copy(
                        type = type, amountMinor = minor, categoryId = categoryId, date = date.toEpochDay(),
                        merchant = merchant.trim().ifBlank { null }, note = "",
                        status = MoneyStatus.CONFIRMED,
                    ))
                },
                shape = CircleShape, modifier = Modifier.fillMaxWidth().padding(top = 14.dp).heightIn(min = 56.dp),
            ) { Text(if (type == MoneyType.INCOME) "Log income" else "Log expense", style = MaterialTheme.typography.titleMedium) }
        }
    }
    if (pickDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = date.toEpochDay() * 86_400_000L)
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = { TextButton(onClick = { state.selectedDateMillis?.let { date = LocalDate.ofEpochDay(it / 86_400_000L) }; pickDate = false }) { Text("Set date") } },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }
}

@Composable
private fun LimitDialog(start: MoneyCategoryEntity, cats: List<MoneyCategoryEntity>, onDismiss: () -> Unit, onSet: (MoneyCategoryEntity, Long?) -> Unit) {
    var current by remember { mutableStateOf(start) }
    var text by remember(current.id) { mutableStateOf(current.monthlyLimitMinor?.let { Inr.plain(it).removeSuffix(".00") } ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Monthly limits") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ChipRow(cats.map { it.name }, current.name, { n -> cats.firstOrNull { it.name == n }?.let { current = it } })
                OutlinedTextField(text, { text = it.filter { c -> c.isDigit() || c == '.' || c == ',' } }, label = { Text("${current.name} limit (₹)") },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                Text("Leave empty for no limit. Pace warnings only appear for categories with a limit.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = { onSet(current, Inr.parse(text)?.takeIf { it > 0 }) }) { Text("Save limit") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

@Composable
private fun RecurringDialog(item: RecurringItemEntity, cats: List<MoneyCategoryEntity>, onDismiss: () -> Unit, onDelete: () -> Unit, onSave: (RecurringItemEntity) -> Unit) {
    var name by remember { mutableStateOf(item.name) }
    var amount by remember { mutableStateOf(if (item.amountMinor > 0) Inr.plain(item.amountMinor).removeSuffix(".00") else "") }
    var day by remember { mutableStateOf(item.dayOfMonth.toString()) }
    var active by remember { mutableStateOf(item.active) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (item.id == 0L) "New recurring payment" else "Edit recurring payment") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name, e.g. Rent or Netflix") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(amount, { amount = it }, label = { Text("Amount (₹)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(day, { day = it.filter(Char::isDigit).take(2) }, label = { Text("Day of month (1 to 28)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                LabeledSwitch("Active", active) { active = it }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val minor = Inr.parse(amount); val d = day.toIntOrNull()
                error = when {
                    name.isBlank() -> "Add a name"
                    minor == null || minor <= 0 -> "Enter an amount"
                    d == null || d !in 1..28 -> "Day must be 1 to 28"
                    else -> null
                }
                if (error == null) {
                    val guessed = CategoryGuesser.guess(name)?.let { n -> cats.firstOrNull { it.name == n }?.id }
                    onSave(item.copy(name = name.trim(), amountMinor = minor!!, dayOfMonth = d!!, active = active, categoryId = item.categoryId ?: guessed))
                }
            }) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (item.id != 0L) TextButton(onClick = onDelete) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

@Composable
private fun SplitDialog(onDismiss: () -> Unit, onSave: (String, Long, Boolean, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var theyOwe by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add a split") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(theyOwe, { theyOwe = true }, SegmentedButtonDefaults.itemShape(0, 2)) { Text("They owe me") }
                    SegmentedButton(!theyOwe, { theyOwe = false }, SegmentedButtonDefaults.itemShape(1, 2)) { Text("I owe them") }
                }
                OutlinedTextField(name, { name = it }, label = { Text("Person") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(amount, { amount = it }, label = { Text("Amount (₹)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(note, { note = it }, label = { Text("For what (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val minor = Inr.parse(amount)
                error = if (name.isBlank() || minor == null || minor <= 0) "Add a person and an amount" else null
                if (error == null) onSave(name, minor!!, theyOwe, note.trim())
            }) { Text("Save split") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
