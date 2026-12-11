package com.portfoman.data

import org.json.JSONArray
import org.json.JSONObject

/** Portable local backup. The user chooses the destination through Android's Storage Access Framework. */
class BackupManager(private val dao: FinanceDao) {
    suspend fun exportJson(): String {
        val root = JSONObject().put("format", "portfoman-backup").put("version", 1).put("createdAt", System.currentTimeMillis())
        root.put("accounts", JSONArray().apply { dao.getAccounts().forEach { put(JSONObject().put("id",it.id).put("name",it.name).put("bankKey",it.bankKey).put("currency",it.currency).put("openingBalance",it.openingBalance).put("smsBalance",it.smsBalance).put("smsBalanceAt",it.smsBalanceAt).put("hidden",it.hidden)) } })
        root.put("categories", JSONArray().apply { dao.getAllCategories().forEach { put(JSONObject().put("id",it.id).put("name",it.name).put("kind",it.kind).put("colorHex",it.colorHex).put("parent",it.parent)) } })
        root.put("transactions", JSONArray().apply { dao.getAllTransactions().forEach { put(JSONObject().put("id",it.id).put("type",it.type).put("amount",it.amount).put("currency",it.currency).put("accountId",it.accountId).put("targetAccountId",it.targetAccountId).put("categoryId",it.categoryId).put("categoryName",it.categoryName).put("note",it.note).put("timestamp",it.timestamp).put("source",it.source).put("smsFingerprint",it.smsFingerprint)) } })
        root.put("budgets", JSONArray().apply { dao.getAllBudgets().forEach { put(JSONObject().put("id",it.id).put("categoryName",it.categoryName).put("amount",it.amount).put("currency",it.currency).put("yearMonth",it.yearMonth)) } })
        root.put("recurringPayments", JSONArray().apply { dao.getAllRecurring().forEach { put(JSONObject().put("id",it.id).put("name",it.name).put("amount",it.amount).put("currency",it.currency).put("categoryName",it.categoryName).put("dueDay",it.dueDay).put("active",it.active)) } })
        root.put("smsEvents", JSONArray().apply { dao.getAllSmsEvents().forEach { put(JSONObject().put("id",it.id).put("fingerprint",it.fingerprint).put("sender",it.sender).put("bankKey",it.bankKey).put("bodyPreview",it.bodyPreview).put("status",it.status).put("receivedAt",it.receivedAt)) } })
        return root.toString(2)
    }

    suspend fun importJson(raw: String) {
        val root = JSONObject(raw)
        require(root.optString("format") == "portfoman-backup") { "این فایل پشتیبان PortfoMan نیست." }
        require(root.optInt("version") == 1) { "نسخه فایل پشتیبان پشتیبانی نمی‌شود." }
        val accounts = root.optJSONArray("accounts").toObjects { AccountEntity(id=long("id"), name=string("name"), bankKey=nullableString("bankKey"), currency=string("currency","IRR"), openingBalance=long("openingBalance"), smsBalance=nullableLong("smsBalance"), smsBalanceAt=nullableLong("smsBalanceAt"), hidden=bool("hidden")) }
        val categories = root.optJSONArray("categories").toObjects { CategoryEntity(id=long("id"), name=string("name"), kind=string("kind"), colorHex=string("colorHex","#78909C"), parent=nullableString("parent")) }
        val transactions = root.optJSONArray("transactions").toObjects { TransactionEntity(id=long("id"), type=string("type"), amount=long("amount"), currency=string("currency","IRR"), accountId=long("accountId"), targetAccountId=nullableLong("targetAccountId"), categoryId=nullableLong("categoryId"), categoryName=string("categoryName"), note=string("note"), timestamp=long("timestamp"), source=string("source","MANUAL"), smsFingerprint=nullableString("smsFingerprint")) }
        val budgets = root.optJSONArray("budgets").toObjects { BudgetEntity(id=long("id"), categoryName=string("categoryName"), amount=long("amount"), currency=string("currency","IRR"), yearMonth=string("yearMonth")) }
        val recurring = root.optJSONArray("recurringPayments").toObjects { RecurringPaymentEntity(id=long("id"), name=string("name"), amount=long("amount"), currency=string("currency","IRR"), categoryName=string("categoryName"), dueDay=int("dueDay"), active=bool("active",true)) }
        val events = root.optJSONArray("smsEvents").toObjects { SmsEventEntity(id=long("id"), fingerprint=string("fingerprint"), sender=string("sender"), bankKey=nullableString("bankKey"), bodyPreview=string("bodyPreview"), status=string("status"), receivedAt=long("receivedAt")) }
        require(accounts.isNotEmpty()) { "فایل پشتیبان حسابی ندارد؛ بازیابی متوقف شد." }
        val accountIds = accounts.map { it.id }.toSet()
        require(transactions.all { it.accountId in accountIds && (it.targetAccountId == null || it.targetAccountId in accountIds) }) { "ارجاع حساب‌ها در فایل پشتیبان معتبر نیست." }
        // Replace the database in one Room transaction only after parsing and validation succeed.
        dao.restoreAll(accounts, categories, transactions, budgets, recurring, events)
    }

    private inline fun <T> JSONArray?.toObjects(crossinline build: JSONObject.() -> T): List<T> =
        (0 until (this?.length() ?: 0)).mapNotNull { index -> this?.optJSONObject(index)?.build() }

    private fun JSONObject.string(key: String, fallback: String = ""): String = optString(key, fallback).takeUnless { it == "null" } ?: fallback
    private fun JSONObject.long(key: String): Long = optLong(key, 0)
    private fun JSONObject.nullableLong(key: String): Long? = if (isNull(key) || !has(key)) null else optLong(key)
    private fun JSONObject.nullableString(key: String): String? = if (isNull(key) || !has(key)) null else optString(key)
    private fun JSONObject.bool(key: String, fallback: Boolean = false): Boolean = if (has(key)) optBoolean(key, fallback) else fallback
    private fun JSONObject.int(key: String): Int = optInt(key, 1)
}
