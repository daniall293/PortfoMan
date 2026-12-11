package com.portfoman.sms

import java.security.MessageDigest

/** Conservative parser: a message is auto-booked only when bank, amount, balance and direction are clear. */
data class ParsedBankSms(
    val bankKey: String,
    val bankName: String,
    val income: Boolean,
    val amountToman: Long,
    val balanceToman: Long,
    val timestamp: Long,
    val fingerprint: String
)

object BankDirectory {
    data class Bank(val key: String, val title: String, val aliases: List<String>)
    val banks = listOf(
        Bank("melli", "بانک ملی", listOf("بانک ملی", "ملی ایران", "BMI", "MELLI", "MELLIIR")),
        Bank("mehr_iran", "بانک مهر ایران", listOf("مهر ایران", "قرض الحسنه مهر", "MEHR IRAN")),
        Bank("refah", "بانک رفاه", listOf("بانک رفاه", "رفاه کارگران", "REFAH")),
        Bank("mellat", "بانک ملت", listOf("بانک ملت", "ملت", "MELLAT")),
        Bank("tejarat", "بانک تجارت", listOf("بانک تجارت", "تجارت", "TEJARAT")),
        Bank("saderat", "بانک صادرات", listOf("بانک صادرات", "صادرات", "SADERAT")),
        Bank("sepah", "بانک سپه", listOf("بانک سپه", "SEPAH")),
        Bank("maskan", "بانک مسکن", listOf("بانک مسکن", "MASKAN")),
        Bank("keshavarzi", "بانک کشاورزی", listOf("بانک کشاورزی", "KESHAVARZI")),
        Bank("post", "پست بانک", listOf("پست بانک", "POST BANK")),
        Bank("shahr", "بانک شهر", listOf("بانک شهر", "SHAHR")),
        Bank("pasargad", "بانک پاسارگاد", listOf("بانک پاسارگاد", "PASARGAD")),
        Bank("saman", "بانک سامان", listOf("بانک سامان", "SAMAN")),
        Bank("parsian", "بانک پارسیان", listOf("بانک پارسیان", "PARSIAN")),
        Bank("eghtesad_novin", "اقتصاد نوین", listOf("اقتصاد نوین", "نوین", "ENBANK")),
        Bank("karafarin", "بانک کارآفرین", listOf("بانک کارآفرین", "KARAFARIN")),
        Bank("blu", "بلو", listOf("بلو", "BLU BANK", "BLUBANK")),
        Bank("ayandeh", "بانک آینده", listOf("بانک آینده", "AYANDEH")),
        Bank("gardeshgari", "بانک گردشگری", listOf("بانک گردشگری", "GARDESHGARI")),
        Bank("day", "بانک دی", listOf("بانک دی", "DAY BANK")),
        Bank("iran_zamin", "بانک ایران‌زمین", listOf("ایران زمین", "IRAN ZAMIN")),
        Bank("sina", "بانک سینا", listOf("بانک سینا", "SINA BANK")),
        Bank("middle_east", "بانک خاورمیانه", listOf("خاورمیانه", "MIDDLE EAST BANK"))
    )

    fun identify(sender: String, body: String, senderMappings: Map<String, String> = emptyMap()): Bank? {
        val normalizedSender = BankSmsParser.normalize(sender).uppercase()
        val mappedKey = senderMappings.entries.firstOrNull { BankSmsParser.normalize(it.key).uppercase() == normalizedSender }?.value
        if (mappedKey != null) banks.firstOrNull { it.key == mappedKey }?.let { return it }
        val haystack = BankSmsParser.normalize("$sender $body").uppercase()
        return banks.firstOrNull { bank -> bank.aliases.any { BankSmsParser.normalize(it).uppercase() in haystack } }
    }
}

object BankSmsParser {
    private val digitMap = mapOf('۰' to '0', '۱' to '1', '۲' to '2', '۳' to '3', '۴' to '4', '۵' to '5', '۶' to '6', '۷' to '7', '۸' to '8', '۹' to '9', '٠' to '0', '١' to '1', '٢' to '2', '٣' to '3', '٤' to '4', '٥' to '5', '٦' to '6', '٧' to '7', '٨' to '8', '٩' to '9')
    private val balanceRegex = Regex("(?:موجودی|مانده|balance|bal)\\s*[:：]?\\s*([0-9۰-۹٠-٩,٬]+)\\s*(ریال|تومان)?", RegexOption.IGNORE_CASE)
    private val amountRegex = Regex("([0-9۰-۹٠-٩][0-9۰-۹٠-٩,٬]*)\\s*(ریال|تومان)", RegexOption.IGNORE_CASE)
    private val incomeWords = listOf("واریز", "واریز شد", "نشست", "دریافت", "بستانکار", "افزایش موجودی")
    private val expenseWords = listOf("برداشت", "خرید", "پرداخت", "کسر", "انتقال وجه", "برداشت شد", "خارج شد")

    fun fingerprintForRaw(sender: String, rawBody: String, timestamp: Long): String = sha256("${normalize(sender)}|${normalize(rawBody)}|$timestamp")

    fun parse(sender: String, rawBody: String, timestamp: Long = System.currentTimeMillis(), senderMappings: Map<String, String> = emptyMap()): ParsedBankSms? {
        val body = normalize(rawBody)
        val bank = BankDirectory.identify(sender, body, senderMappings) ?: return null
        val balanceMatch = balanceRegex.find(body) ?: return null
        val income = incomeWords.any { body.contains(it) }
        val expense = expenseWords.any { body.contains(it) }
        if (income == expense) return null

        val amountMatch = amountRegex.findAll(body).firstOrNull {
            !(it.range.first >= balanceMatch.range.first && it.range.last <= balanceMatch.range.last)
        } ?: return null
        val amountUnit = amountMatch.groupValues[2]
        val amount = toToman(amountMatch.groupValues[1], amountUnit) ?: return null
        val balanceUnit = balanceMatch.groupValues[2].ifBlank { amountUnit }
        val balance = toToman(balanceMatch.groupValues[1], balanceUnit) ?: return null
        if (amount == balance || amount <= 0) return null
        val fingerprint = fingerprintForRaw(sender, body, timestamp)
        return ParsedBankSms(bank.key, bank.title, income, amount, balance, timestamp, fingerprint)
    }

    fun normalize(value: String): String = value
        .map { digitMap[it] ?: it }.joinToString("")
        .replace('ي', 'ی').replace('ك', 'ک')
        .replace("\u200c", " ").replace("\u200f", "").replace("\u200e", "")
        .replace(Regex("\\s+"), " ").trim()

    private fun toToman(raw: String, unit: String): Long? {
        val value = raw.replace(",", "").replace("٬", "").toLongOrNull() ?: return null
        return if (unit.contains("ریال")) value / 10 else value
    }

    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray()).joinToString("") { "%02x".format(it) }
}
