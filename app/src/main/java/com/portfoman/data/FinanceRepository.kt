package com.portfoman.data

import android.content.Context

class FinanceRepository(context: Context) {
    val dao = FinanceDatabase.get(context).financeDao()
    val accounts = dao.observeAccounts()
    val transactions = dao.observeTransactions()

    suspend fun initialize() = dao.seedDefaults()
    fun categories(kind: String) = dao.observeCategories(kind)
    suspend fun categoriesNow(kind: String) = dao.getCategories(kind)

    suspend fun addTransaction(
        type: String, amount: Long, currency: String, accountId: Long,
        category: CategoryEntity, note: String = "", targetAccountId: Long? = null,
        source: String = "MANUAL", fingerprint: String? = null, timestamp: Long = System.currentTimeMillis()
    ): Long = dao.insertTransaction(
        TransactionEntity(type = type, amount = amount, currency = currency, accountId = accountId,
            targetAccountId = targetAccountId, categoryId = category.id, categoryName = category.name,
            note = note, source = source, smsFingerprint = fingerprint, timestamp = timestamp)
    )

    suspend fun ensureBankAccount(bankKey: String, bankName: String): AccountEntity {
        return dao.accountForBank(bankKey) ?: run {
            val id = dao.upsertAccount(AccountEntity(name = bankName, bankKey = bankKey, currency = "IRR"))
            AccountEntity(id = id, name = bankName, bankKey = bankKey, currency = "IRR")
        }
    }

    suspend fun updateSmsBalance(accountId: Long, balanceToman: Long, at: Long) = dao.updateSmsBalance(accountId, balanceToman, at)
    suspend fun isDuplicate(fingerprint: String) = dao.transactionByFingerprint(fingerprint) != null
    suspend fun recordSmsEvent(event: SmsEventEntity) = dao.insertSmsEvent(event)

    companion object {
        fun monthBoundsMillis(): Pair<Long, Long> = PersianCalendar.currentMonthBoundsMillis()
    }
}
