package com.ascend.app.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.ascend.app.data.local.MoneySource
import com.ascend.app.data.local.MoneyTransactionEntity
import com.ascend.app.data.local.MoneyType
import com.ascend.app.data.local.WaterEntryEntity
import com.ascend.app.data.local.WorkoutSessionEntity
import com.ascend.app.di.AppContainer
import com.ascend.app.domain.Category
import com.ascend.app.domain.Dates
import com.ascend.app.domain.Inr
import com.ascend.app.domain.parse.CategoryGuesser
import com.ascend.app.domain.parse.QuickAdd
import com.ascend.app.domain.parse.QuickAddParser
import com.ascend.app.ui.navigation.appViewModel
import com.ascend.app.ui.screens.BaseViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first

/** Turns one typed line into the right record. Unparseable input is rejected, never guessed. */
class QuickAddViewModel(private val c: AppContainer) : BaseViewModel() {
    val messages = MutableSharedFlow<String>(extraBufferCapacity = 2)

    fun submit(text: String, onDone: (Boolean) -> Unit) = io {
        val parsed = QuickAddParser.parse(text)
        if (parsed == null) {
            messages.tryEmit("Couldn't read that. Try \"chai 20\", \"250ml water\" or \"45m gym\".")
            onDone(false); return@io
        }
        c.awaitReady()
        val now = System.currentTimeMillis()
        val today = Dates.todayEpoch()
        val msg = when (parsed) {
            is QuickAdd.Expense, is QuickAdd.Income -> {
                val income = parsed is QuickAdd.Income
                val (amount, note) = if (parsed is QuickAdd.Expense) parsed.amountMinor to parsed.note else (parsed as QuickAdd.Income).amountMinor to parsed.note
                val kind = if (income) MoneyType.INCOME else MoneyType.EXPENSE
                val cats = c.money.observeCategories().first()
                val cat = CategoryGuesser.guess(note)?.let { n -> cats.firstOrNull { it.name == n && it.kind == kind } }
                c.money.upsertTransaction(MoneyTransactionEntity(
                    date = today, amountMinor = amount, type = kind, categoryId = cat?.id,
                    merchant = note.replaceFirstChar { it.uppercase() }, source = MoneySource.MANUAL, createdAt = now,
                ))
                "Logged ${if (income) "+" else ""}${Inr.format(amount)}" + (cat?.let { " in ${it.name}" } ?: "")
            }
            is QuickAdd.Water -> { c.nutrition.insertWater(WaterEntryEntity(date = today, ml = parsed.ml, loggedAt = now)); "Logged ${parsed.ml} ml water" }
            is QuickAdd.FocusMinutes -> {
                val cat = focusCategory(parsed.label)
                c.focus.finishSession(cat.name, null, parsed.minutes, parsed.minutes * 60, completed = true, rewardsEnabled = false, now = now)
                "Logged ${parsed.minutes} min of ${cat.label.lowercase()}"
            }
            is QuickAdd.Workout -> {
                c.fitness.insertSession(WorkoutSessionEntity(
                    date = today, routineId = null, title = parsed.label.replaceFirstChar { it.uppercase() },
                    startedAt = now - parsed.minutes * 60_000L, finishedAt = now,
                ))
                "Logged a ${parsed.minutes} min workout"
            }
        }
        messages.tryEmit(msg)
        onDone(true)
    }

    private fun focusCategory(label: String): Category {
        val l = label.lowercase()
        return when {
            listOf("study", "revision", "exam", "class", "lecture", "homework").any { it in l } -> Category.ACADEMICS
            listOf("speak", "reading", "read", "vocab").any { it in l } -> Category.COMMUNICATION
            else -> Category.CAREER
        }
    }
}

@Composable
fun QuickAddBar(modifier: Modifier = Modifier, onMessage: (String) -> Unit) {
    val vm = appViewModel(key = "quick-add") { QuickAddViewModel(it) }
    var text by remember { mutableStateOf("") }
    val focus = LocalFocusManager.current
    LaunchedEffect(Unit) { vm.messages.collect(onMessage) }
    val send = {
        val sent = text
        if (sent.isNotBlank()) {
            text = "" // cleared before the write so a second Done/Send can't log it twice
            vm.submit(sent) { ok -> if (ok) focus.clearFocus() else text = sent }
        }
    }
    OutlinedTextField(
        value = text, onValueChange = { text = it.take(80) },
        placeholder = { Text("chai 20, 250ml water, 45m gym") },
        leadingIcon = { Icon(Icons.Rounded.Bolt, null, tint = MaterialTheme.colorScheme.primary) },
        trailingIcon = { if (text.isNotBlank()) IconButton(onClick = send) { Icon(Icons.AutoMirrored.Rounded.Send, "Log it") } },
        singleLine = true, shape = CircleShape,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { send() }),
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp),
    )
}
