package com.portfoman.data

import com.portfoman.sms.BankSmsParser
import org.junit.Assert.*
import org.junit.Test

class BankSmsParserTest {
    @Test fun parsesPersianDigitsAndRialAmount() {
        val parsed = BankSmsParser.parse("BANK MELLI", "بانک ملی برداشت ۱,۲۰۰,۰۰۰ ریال از حساب شما. موجودی: ۸,۸۰۰,۰۰۰ ریال", 1_700_000_000_000)
        assertNotNull(parsed)
        assertEquals("melli", parsed!!.bankKey)
        assertEquals(120_000L, parsed.amountToman)
        assertEquals(880_000L, parsed.balanceToman)
        assertFalse(parsed.income)
    }

    @Test fun rejectsOtpAndUnknownMessages() {
        assertNull(BankSmsParser.parse("BANK MELLI", "رمز پویا: 123456", 1_700_000_000_000))
        assertNull(BankSmsParser.parse("UNKNOWN", "برداشت 1000 ریال موجودی 5000 ریال", 1_700_000_000_000))
    }
}
