package com.portfoman.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val bankKey: String? = null,
    val currency: String = "IRR",
    val openingBalance: Long = 0,
    val smsBalance: Long? = null,
    val smsBalanceAt: Long? = null,
    val hidden: Boolean = false
)

@Entity(tableName = "categories", indices = [Index(value = ["name", "kind"], unique = true)])
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: String,
    val colorHex: String = "#78909C",
    val parent: String? = null
)

@Entity(
    tableName = "transactions",
    indices = [Index("timestamp"), Index("accountId"), Index(value = ["smsFingerprint"], unique = true)]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val amount: Long,
    val currency: String,
    val accountId: Long,
    val targetAccountId: Long? = null,
    val categoryId: Long? = null,
    val categoryName: String,
    val note: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val source: String = "MANUAL",
    val smsFingerprint: String? = null
)

@Entity(tableName = "budgets", indices = [Index(value = ["categoryName", "yearMonth"], unique = true)])
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryName: String,
    val amount: Long,
    val currency: String = "IRR",
    val yearMonth: String
)

@Entity(tableName = "recurring_payments")
data class RecurringPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val amount: Long,
    val currency: String = "IRR",
    val categoryName: String,
    val dueDay: Int = 1,
    val active: Boolean = true
)

@Entity(tableName = "sms_events", indices = [Index(value = ["fingerprint"], unique = true)])
data class SmsEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fingerprint: String,
    val sender: String,
    val bankKey: String?,
    val bodyPreview: String,
    val status: String,
    val receivedAt: Long = System.currentTimeMillis()
)
