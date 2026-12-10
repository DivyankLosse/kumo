package com.ascend.app.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ascend.app.data.local.MoneyCategoryEntity
import com.ascend.app.data.local.MoneySource
import com.ascend.app.data.local.MoneyTransactionEntity
import com.ascend.app.data.local.MoneyType
import com.ascend.app.data.prefs.Settings
import com.ascend.app.di.AppContainer
import com.ascend.app.domain.Dates
import com.ascend.app.domain.Inr
import com.ascend.app.domain.parse.CategoryGuesser
import com.ascend.app.ui.brand.CloudMark
import com.ascend.app.ui.components.DetailScreen
import com.ascend.app.ui.components.EmptyHint
import com.ascend.app.ui.navigation.appViewModel
import com.ascend.app.ui.theme.LocalCategoryColors
import kotlinx.coroutines.flow.MutableSharedFlow
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class MoneyReviewViewModel(private val c: AppContainer) : BaseViewModel() {
    val pending = c.money.observePending().state(emptyList())
    val categories = c.money.observeCategories().state(emptyList())
    val settings = c.settings.settings.state(Settings())
    val messages = MutableSharedFlow<String>(extraBufferCapacity = 2)

    init { io { c.awaitReady(); c.smsImporter.scan() } }

    fun hasSmsPermission() = c.smsImporter.hasPermission()
    fun setSmsImport(on: Boolean) = io {
        c.settings.setSmsImport(on)
        if (on) scanNow()
    }
    fun scanNow() = io {
        val added = c.smsImporter.scan()
        messages.tryEmit(
            when (added) {
                null -> "SMS import is off or not allowed"
                0 -> "No new bank messages"
                else -> "$added new to review"
            },
        )
    }
    fun confirm(t: MoneyTransactionEntity, categoryId: Long?) = io {
        if (categoryId != t.categoryId) c.money.upsertTransaction(t.copy(categoryId = categoryId))
        c.money.confirmPending(t.id)
    }
    fun saveEdited(t: MoneyTransactionEntity) = io { c.money.upsertTransaction(t) }
    fun ignore(t: MoneyTransactionEntity) = io { c.money.ignorePending(t.id) }
}

private val reviewDate = DateTimeFormatter.ofPattern("EEE d MMM")

@Composable
fun MoneyReviewScreen(onBack: () -> Unit) {
    val vm = appViewModel { MoneyReviewViewModel(it) }
    val pending by vm.pending.collectAsState()
    val cats by vm.categories.collectAsState()
    val settings by vm.settings.collectAsState()
    var editing by remember { mutableStateOf<MoneyTransactionEntity?>(null) }
    var denied by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.setSmsImport(true) else denied = true
    }

    Box {
        DetailScreen("To review", onBack) {
            item {
                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Sms, null, tint = MaterialTheme.colorScheme.primary)
                            Text("Import from bank SMS", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(start = 12.dp))
                            Switch(settings.smsImport && vm.hasSmsPermission(), { on ->
                                if (!on) vm.setSmsImport(false)
                                else if (vm.hasSmsPermission()) vm.setSmsImport(true)
                                else permission.launch(Manifest.permission.READ_SMS)
                            })
                        }
                        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.Top) {
                            Icon(Icons.Rounded.Lock, null, Modifier.size(16.dp).padding(top = 2.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                "Read on your phone only. Nothing is uploaded. Only bank and UPI transaction messages are picked up, and each one waits here until you confirm it.",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp),
                            )
                        }
                        if (denied) Text("SMS permission was declined. You can allow it in system settings.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 6.dp))
                        if (settings.smsImport && vm.hasSmsPermission()) TextButton(onClick = vm::scanNow, modifier = Modifier.heightIn(min = 48.dp)) { Text("Check messages now") }
                    }
                }
            }
            if (pending.isEmpty()) item {
                Column(Modifier.fillMaxWidth().padding(vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    CloudMark(Modifier.size(96.dp), color = MaterialTheme.colorScheme.surfaceContainerHighest)
                    Spacer(Modifier.height(12.dp))
                    Text("All caught up", style = MaterialTheme.typography.titleLarge)
                    EmptyHint("New bank messages, receipts and due bills will wait here.")
                }
            }
            items(pending, key = { it.id }) { t ->
                ReviewItem(t, cats, Modifier.animateItem(), onConfirm = { cid -> vm.confirm(t, cid) }, onEdit = { editing = t }, onIgnore = { vm.ignore(t) })
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }
    editing?.let { t ->
        // Editing keeps it pending; the user still confirms from the list.
        TransactionSheet(t, cats, onDismiss = { editing = null }) { updated -> vm.saveEdited(updated.copy(status = t.status)); editing = null }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReviewItem(
    t: MoneyTransactionEntity, cats: List<MoneyCategoryEntity>, modifier: Modifier,
    onConfirm: (Long?) -> Unit, onEdit: () -> Unit, onIgnore: () -> Unit,
) {
    val colors = LocalCategoryColors.current
    val income = t.type == MoneyType.INCOME
    val kindCats = cats.filter { it.kind == t.type && !it.archived }
    val suggested = t.categoryId ?: t.merchant?.let { CategoryGuesser.guess(it) }?.let { n -> kindCats.firstOrNull { it.name == n }?.id }
    var chosen by remember(t.id, t.categoryId) { mutableStateOf(suggested) }
    Column(modifier.fillMaxWidth().padding(vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(t.merchant ?: if (income) "Money received" else "Payment", style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOf(
                        if (t.date == Dates.todayEpoch()) "Today" else LocalDate.ofEpochDay(t.date).format(reviewDate),
                        t.note.ifBlank { null },
                        when (t.source) { MoneySource.SMS -> "bank SMS"; MoneySource.RECURRING -> "recurring"; MoneySource.RECEIPT -> "receipt"; else -> null },
                    ).filterNotNull().joinToString(", "),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text((if (income) "+" else "-") + Inr.format(t.amountMinor), style = MaterialTheme.typography.titleLarge, color = if (income) colors.moneyUp else MaterialTheme.colorScheme.onSurface)
        }
        FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            kindCats.take(6).forEach { c -> FilterChip(chosen == c.id, { chosen = if (chosen == c.id) null else c.id }, label = { Text(c.name) }, colors = sunriseChipColors(), border = sunriseChipBorder(chosen == c.id)) }
        }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onConfirm(chosen) }, shape = CircleShape, modifier = Modifier.heightIn(min = 48.dp)) { Text("Confirm") }
            OutlinedButton(onClick = onEdit, shape = CircleShape, modifier = Modifier.heightIn(min = 48.dp)) { Text("Edit") }
            TextButton(onClick = onIgnore, modifier = Modifier.heightIn(min = 48.dp)) { Text("Ignore") }
        }
        HorizontalDivider(Modifier.padding(top = 14.dp), color = MaterialTheme.colorScheme.outlineVariant)
    }
}
