package com.ascend.app.data.sms

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony
import androidx.core.content.ContextCompat
import com.ascend.app.data.local.MoneySource
import com.ascend.app.data.local.MoneyStatus
import com.ascend.app.data.local.MoneyTransactionEntity
import com.ascend.app.data.local.MoneyType
import com.ascend.app.data.prefs.SettingsStore
import com.ascend.app.data.repository.MoneyRepository
import com.ascend.app.domain.Dates
import com.ascend.app.domain.parse.CategoryGuesser
import com.ascend.app.domain.parse.SmsBankParser
import com.ascend.app.domain.parse.TxnDirection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Reads bank SMS from the phone's inbox, only when the user has switched import on and granted
 * READ_SMS. Messages are parsed on-device and never leave it. Every match lands as PENDING so the
 * user confirms it; dedupe keys make repeated scans safe.
 */
class SmsImporter(private val context: Context, private val money: MoneyRepository, private val settings: SettingsStore) {

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED

    /** Returns how many new transactions were queued for review, or null if import is off or not permitted. */
    suspend fun scan(firstScanDays: Int = 45): Int? = runCatching { scanInbox(firstScanDays) }.getOrNull()

    private suspend fun scanInbox(firstScanDays: Int): Int? = withContext(Dispatchers.IO) {
        val s = settings.current()
        if (!s.smsImport || !hasPermission()) return@withContext null
        val now = System.currentTimeMillis()
        val since = if (s.lastSmsScanMs > 0) s.lastSmsScanMs - 60_000 else now - firstScanDays * 86_400_000L
        val categories = money.observeCategories().first()
        var added = 0
        context.contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI,
            arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE),
            "${Telephony.Sms.DATE} >= ?", arrayOf(since.toString()), "${Telephony.Sms.DATE} ASC",
        )?.use { c ->
            while (c.moveToNext()) {
                val sender = c.getString(0) ?: continue
                val body = c.getString(1) ?: continue
                val at = c.getLong(2)
                val sms = SmsBankParser.parse(sender, body, at) ?: continue
                val income = sms.direction == TxnDirection.CREDIT
                val guess = sms.merchant?.let { CategoryGuesser.guess(it) }
                val categoryId = guess?.let { n -> categories.firstOrNull { it.name == n && it.kind == (if (income) MoneyType.INCOME else MoneyType.EXPENSE) }?.id }
                val id = money.insertTransactionIgnoringDuplicate(
                    MoneyTransactionEntity(
                        date = Dates.epochDayOfMs(at), amountMinor = sms.amountMinor,
                        type = if (income) MoneyType.INCOME else MoneyType.EXPENSE, categoryId = categoryId,
                        merchant = sms.merchant, note = sms.accountTail?.let { "A/c ••$it" } ?: "",
                        source = MoneySource.SMS, status = MoneyStatus.PENDING, dedupeKey = "sms:${sms.dedupeKey}", createdAt = at,
                    ),
                )
                if (id != -1L) added++
            }
        }
        settings.setLastSmsScan(now)
        added
    }
}
