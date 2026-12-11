package com.portfoman.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface FinanceDao {
    @Query("SELECT * FROM accounts WHERE hidden = 0 ORDER BY id") fun observeAccounts(): Flow<List<AccountEntity>>
    @Query("SELECT * FROM accounts ORDER BY id") suspend fun getAccounts(): List<AccountEntity>
    @Query("DELETE FROM accounts") suspend fun clearAccounts()
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAccounts(items: List<AccountEntity>)
    @Query("SELECT * FROM accounts WHERE bankKey = :bankKey LIMIT 1") suspend fun accountForBank(bankKey: String): AccountEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertAccount(account: AccountEntity): Long
    @Query("UPDATE accounts SET smsBalance = :balance, smsBalanceAt = :at WHERE id = :accountId") suspend fun updateSmsBalance(accountId: Long, balance: Long, at: Long)

    @Query("SELECT * FROM categories WHERE kind = :kind ORDER BY parent, name") fun observeCategories(kind: String): Flow<List<CategoryEntity>>
    @Query("SELECT * FROM categories WHERE kind = :kind ORDER BY parent, name") suspend fun getCategories(kind: String): List<CategoryEntity>
    @Query("SELECT * FROM categories ORDER BY id") suspend fun getAllCategories(): List<CategoryEntity>
    @Query("DELETE FROM categories") suspend fun clearCategories()
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertCategories(items: List<CategoryEntity>)
    @Query("SELECT * FROM categories WHERE name = :name AND kind = :kind LIMIT 1") suspend fun category(name: String, kind: String): CategoryEntity?
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertCategory(category: CategoryEntity): Long

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC LIMIT 300") fun observeTransactions(): Flow<List<TransactionEntity>>
    @Query("SELECT * FROM transactions WHERE timestamp >= :from AND timestamp < :to ORDER BY timestamp DESC") fun observeTransactions(from: Long, to: Long): Flow<List<TransactionEntity>>
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC") suspend fun getAllTransactions(): List<TransactionEntity>
    @Query("DELETE FROM transactions") suspend fun clearTransactions()
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertTransactions(items: List<TransactionEntity>)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertTransaction(transaction: TransactionEntity): Long
    @Query("SELECT * FROM transactions WHERE smsFingerprint = :fingerprint LIMIT 1") suspend fun transactionByFingerprint(fingerprint: String): TransactionEntity?

    @Query("SELECT COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amount WHEN type = 'EXPENSE' THEN -amount ELSE 0 END), 0) FROM transactions WHERE accountId = :accountId AND currency = :currency") suspend fun netForAccount(accountId: Long, currency: String): Long
    @Query("SELECT * FROM budgets WHERE yearMonth = :month") fun observeBudgets(month: String): Flow<List<BudgetEntity>>
    @Query("SELECT * FROM budgets") suspend fun getAllBudgets(): List<BudgetEntity>
    @Query("DELETE FROM budgets") suspend fun clearBudgets()
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertBudgets(items: List<BudgetEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertBudget(budget: BudgetEntity)

    @Query("SELECT * FROM recurring_payments") suspend fun getAllRecurring(): List<RecurringPaymentEntity>
    @Query("DELETE FROM recurring_payments") suspend fun clearRecurring()
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertRecurring(items: List<RecurringPaymentEntity>)
    @Query("SELECT * FROM sms_events") suspend fun getAllSmsEvents(): List<SmsEventEntity>
    @Query("DELETE FROM sms_events") suspend fun clearSmsEvents()
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertSmsEvents(items: List<SmsEventEntity>)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertSmsEvent(event: SmsEventEntity): Long
    @Query("SELECT * FROM sms_events ORDER BY receivedAt DESC LIMIT 100") fun observeSmsEvents(): Flow<List<SmsEventEntity>>

    @Transaction
    suspend fun restoreAll(
        accounts: List<AccountEntity>, categories: List<CategoryEntity>, transactions: List<TransactionEntity>,
        budgets: List<BudgetEntity>, recurring: List<RecurringPaymentEntity>, events: List<SmsEventEntity>
    ) {
        clearTransactions(); clearSmsEvents(); clearBudgets(); clearRecurring(); clearCategories(); clearAccounts()
        if (accounts.isNotEmpty()) insertAccounts(accounts)
        if (categories.isNotEmpty()) insertCategories(categories)
        if (transactions.isNotEmpty()) insertTransactions(transactions)
        if (budgets.isNotEmpty()) insertBudgets(budgets)
        if (recurring.isNotEmpty()) insertRecurring(recurring)
        if (events.isNotEmpty()) insertSmsEvents(events)
    }

    @Transaction
    suspend fun seedDefaults() {
        val defaults = listOf(
            CategoryEntity(name="حقوق", kind="INCOME", colorHex="#2196F3", parent="کار"),
            CategoryEntity(name="پاداش و اضافه‌کار", kind="INCOME", colorHex="#2196F3", parent="کار"),
            CategoryEntity(name="پروژه و فریلنس", kind="INCOME", colorHex="#2196F3", parent="کار"),
            CategoryEntity(name="فروش", kind="INCOME", colorHex="#009688", parent="کسب‌وکار"),
            CategoryEntity(name="خدمات", kind="INCOME", colorHex="#009688", parent="کسب‌وکار"),
            CategoryEntity(name="تبلیغات", kind="INCOME", colorHex="#009688", parent="کسب‌وکار"),
            CategoryEntity(name="سود بانکی", kind="INCOME", colorHex="#673AB7", parent="سرمایه"),
            CategoryEntity(name="سود سرمایه‌گذاری", kind="INCOME", colorHex="#673AB7", parent="سرمایه"),
            CategoryEntity(name="اجاره دریافتی", kind="INCOME", colorHex="#673AB7", parent="سرمایه"),
            CategoryEntity(name="هدیه دریافتی", kind="INCOME", colorHex="#9E9E9E", parent="درآمدهای دیگر"),
            CategoryEntity(name="بازپرداخت قرض", kind="INCOME", colorHex="#9E9E9E", parent="درآمدهای دیگر"),
            CategoryEntity(name="سایر درآمد", kind="INCOME", colorHex="#78909C", parent="درآمدهای دیگر"),
            CategoryEntity(name="اجاره خانه", kind="EXPENSE", colorHex="#FF9800", parent="خانه"),
            CategoryEntity(name="قبوض", kind="EXPENSE", colorHex="#FF9800", parent="خانه"),
            CategoryEntity(name="شارژ ساختمان", kind="EXPENSE", colorHex="#FF9800", parent="خانه"),
            CategoryEntity(name="اینترنت و موبایل", kind="EXPENSE", colorHex="#FF9800", parent="خانه"),
            CategoryEntity(name="لوازم و تعمیرات خانه", kind="EXPENSE", colorHex="#FF9800", parent="خانه"),
            CategoryEntity(name="خورد و خوراک", kind="EXPENSE", colorHex="#4CAF50", parent="زندگی روزمره"),
            CategoryEntity(name="رستوران و کافه", kind="EXPENSE", colorHex="#4CAF50", parent="زندگی روزمره"),
            CategoryEntity(name="حمل‌ونقل", kind="EXPENSE", colorHex="#4CAF50", parent="زندگی روزمره"),
            CategoryEntity(name="خرید و پوشاک", kind="EXPENSE", colorHex="#4CAF50", parent="زندگی روزمره"),
            CategoryEntity(name="سلامت و درمان", kind="EXPENSE", colorHex="#4CAF50", parent="زندگی روزمره"),
            CategoryEntity(name="آرایشی و بهداشتی", kind="EXPENSE", colorHex="#4CAF50", parent="زندگی روزمره"),
            CategoryEntity(name="خانواده", kind="EXPENSE", colorHex="#E91E63", parent="خانواده و تفریح"),
            CategoryEntity(name="تفریح", kind="EXPENSE", colorHex="#E91E63", parent="خانواده و تفریح"),
            CategoryEntity(name="سفر", kind="EXPENSE", colorHex="#E91E63", parent="خانواده و تفریح"),
            CategoryEntity(name="هدیه و مناسبت", kind="EXPENSE", colorHex="#E91E63", parent="خانواده و تفریح"),
            CategoryEntity(name="آموزش", kind="EXPENSE", colorHex="#E91E63", parent="خانواده و تفریح"),
            CategoryEntity(name="اشتراک‌ها و نرم‌افزار", kind="EXPENSE", colorHex="#2196F3", parent="کار"),
            CategoryEntity(name="تجهیزات کار", kind="EXPENSE", colorHex="#2196F3", parent="کار"),
            CategoryEntity(name="سرور و هاست", kind="EXPENSE", colorHex="#2196F3", parent="کار"),
            CategoryEntity(name="قسط وام", kind="EXPENSE", colorHex="#F44336", parent="وام و بانک"),
            CategoryEntity(name="کارمزد", kind="EXPENSE", colorHex="#F44336", parent="وام و بانک"),
            CategoryEntity(name="بیمه", kind="EXPENSE", colorHex="#F44336", parent="وام و بانک"),
            CategoryEntity(name="قرض دادن", kind="EXPENSE", colorHex="#F44336", parent="وام و بانک"),
            CategoryEntity(name="خرید کارتی", kind="EXPENSE", colorHex="#9E9E9E", parent="خرج‌های دیگر"),
            CategoryEntity(name="واریز به اشخاص", kind="EXPENSE", colorHex="#9E9E9E", parent="خرج‌های دیگر"),
            CategoryEntity(name="سایر هزینه", kind="EXPENSE", colorHex="#78909C", parent="خرج‌های دیگر"),
            CategoryEntity(name="بین حساب‌های خودم", kind="TRANSFER", colorHex="#4CAF50", parent="انتقال")
        )
        defaults.forEach { insertCategory(it) }
        if (getAccounts().isEmpty()) {
            upsertAccount(AccountEntity(name = "نقدی", currency = "IRR"))
            upsertAccount(AccountEntity(name = "پس‌انداز", currency = "IRR"))
        }
    }
}
