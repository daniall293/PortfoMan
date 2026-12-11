package com.portfoman.sms

import android.content.Context
import android.provider.Telephony
import com.portfoman.data.CategoryEntity
import com.portfoman.data.FinanceRepository

/** Imports a bounded recent window from the SMS inbox; READ_SMS permission is required. */
class SmsInboxImporter(private val context: Context, private val repository: FinanceRepository) {
    suspend fun importRecent(limit: Int = 500): Int {
        var imported = 0
        val prefs = context.getSharedPreferences("portfoman", 0)
        val senderMappings = prefs.all.filterKeys { it.startsWith("sms_sender_") }.mapNotNull { (key, value) ->
            (value as? String)?.let { it to key.removePrefix("sms_sender_") }
        }.toMap()
        val uri = Telephony.Sms.Inbox.CONTENT_URI
        context.contentResolver.query(uri, arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE),
            null, null, "${Telephony.Sms.DATE} DESC LIMIT $limit")?.use { cursor ->
            val addressIndex = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
            val bodyIndex = cursor.getColumnIndex(Telephony.Sms.BODY)
            val dateIndex = cursor.getColumnIndex(Telephony.Sms.DATE)
            while (cursor.moveToNext()) {
                val sender = cursor.getString(addressIndex).orEmpty()
                val body = cursor.getString(bodyIndex).orEmpty()
                val timestamp = cursor.getLong(dateIndex)
                val parsed = BankSmsParser.parse(sender, body, timestamp, senderMappings) ?: continue
                if (repository.isDuplicate(parsed.fingerprint)) continue
                val account = repository.ensureBankAccount(parsed.bankKey, parsed.bankName)
                val kind = if (parsed.income) "INCOME" else "EXPENSE"
                val name = if (parsed.income) "سایر درآمد" else "سایر هزینه"
                var category = repository.dao.category(name, kind)
                if (category == null) {
                    repository.dao.insertCategory(CategoryEntity(name = name, kind = kind))
                    category = repository.dao.category(name, kind)
                }
                repository.addTransaction(kind, parsed.amountToman, "IRR", account.id, category ?: continue,
                    note = "ورود از پیامک ${parsed.bankName}", source = "BANK_SMS_IMPORT", fingerprint = parsed.fingerprint, timestamp = timestamp)
                repository.updateSmsBalance(account.id, parsed.balanceToman, timestamp)
                imported++
            }
        }
        return imported
    }
}
