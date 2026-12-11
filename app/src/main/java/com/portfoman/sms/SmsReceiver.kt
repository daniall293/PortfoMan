package com.portfoman.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.portfoman.data.CategoryEntity
import com.portfoman.data.FinanceRepository
import com.portfoman.data.SmsEventEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = FinanceRepository(context)
                val prefs = context.getSharedPreferences("portfoman", 0)
                val senderMappings = prefs.all.filterKeys { it.startsWith("sms_sender_") }.mapNotNull { (key, value) ->
                    (value as? String)?.let { it to key.removePrefix("sms_sender_") }
                }.toMap()
                Telephony.Sms.Intents.getMessagesFromIntent(intent).forEach { message ->
                    val sender = message.originatingAddress.orEmpty()
                    val body = message.messageBody.orEmpty()
                    val parsed = BankSmsParser.parse(sender, body, message.timestampMillis, senderMappings)
                    if (parsed == null) {
                        val fingerprint = BankSmsParser.fingerprintForRaw(sender, body, message.timestampMillis)
                        repo.recordSmsEvent(SmsEventEntity(fingerprint = fingerprint, sender = sender.take(80), bankKey = null,
                            bodyPreview = "فرمت شناسایی نشد؛ متن پیامک ذخیره نشده", status = "UNSUPPORTED", receivedAt = message.timestampMillis))
                    } else if (!repo.isDuplicate(parsed.fingerprint)) {
                        repo.initialize()
                        val account = repo.ensureBankAccount(parsed.bankKey, parsed.bankName)
                        val kind = if (parsed.income) "INCOME" else "EXPENSE"
                        val categoryName = if (parsed.income) "سایر درآمد" else "سایر هزینه"
                        val category = repo.categoriesNow(kind).firstOrNull { it.name == categoryName }
                            ?: CategoryEntity(name = categoryName, kind = kind)
                        if (category.id == 0L) repo.dao.insertCategory(category)
                        val savedCategory = repo.dao.category(categoryName, kind) ?: category
                        repo.addTransaction(type = kind, amount = parsed.amountToman, currency = "IRR", accountId = account.id,
                            category = savedCategory, note = "ثبت خودکار پیامک ${parsed.bankName}", source = "BANK_SMS",
                            fingerprint = parsed.fingerprint, timestamp = parsed.timestamp)
                        repo.updateSmsBalance(account.id, parsed.balanceToman, parsed.timestamp)
                        repo.recordSmsEvent(SmsEventEntity(fingerprint = parsed.fingerprint, sender = sender.take(80), bankKey = parsed.bankKey,
                            bodyPreview = "${if (parsed.income) "واریز" else "برداشت"} ${parsed.amountToman} تومان", status = "AUTO_RECORDED", receivedAt = parsed.timestamp))
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }
}
