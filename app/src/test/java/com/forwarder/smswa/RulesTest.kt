package com.forwarder.smswa

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesTest {

    @Test fun findsCommonCodes() {
        assertEquals("482913", Rules.findCode("Your verification code is 482913. It expires in 5 minutes."))
        assertEquals("4821", Rules.findCode("4821 is your OTP for login. Do not share it."))
        assertEquals("123456", Rules.findCode("Use code 123-456 to sign in"))
        assertEquals("998877", Rules.findCode("Your Google verification code: G-998877"))
        assertEquals("55120", Rules.findCode("PIN: 55120"))
    }

    @Test fun picksTheNumberNearestTheCodeWord() {
        assertEquals(
            "731905",
            Rules.findCode("Rs 25000 debited from A/c 4402. OTP 731905 valid for 10 min."),
        )
    }

    @Test fun ignoresTextsWithoutACodeWord() {
        assertNull(Rules.findCode("Your parcel 88231 is out for delivery today."))
        assertNull(Rules.findCode("Reminder: check-up on Thursday at 10:30 am."))
    }

    @Test fun ignoresAmountsYearsAndTimes() {
        assertNull(Rules.findCode("Your code expires in 2026. Amount Rs 5000 paid."))
        assertNull(Rules.findCode("Verification due at 10:30, balance 12.500"))
    }

    @Test fun sendersMatchByNameOrNumber() {
        assertTrue(Rules.senderMatches("MyBank", listOf("mybank")))
        assertTrue(Rules.senderMatches("AD-MYBANK", listOf("MyBank")))
        assertTrue(Rules.senderMatches("+923001234567", listOf("0300 1234567")))
        assertFalse(Rules.senderMatches("+923001234567", listOf("0300 7654321")))
        assertFalse(Rules.senderMatches("Parcel", listOf("MyBank")))
        assertFalse(Rules.senderMatches("Parcel", listOf("", " ")))
    }

    @Test fun filterModes() {
        val otp = "Your OTP is 482913"
        val plain = "Out for delivery"
        assertTrue(Rules.allows(FilterMode.ALL, emptyList(), emptyList(), "X", plain))
        assertTrue(Rules.allows(FilterMode.CODES, emptyList(), emptyList(), "X", otp))
        assertFalse(Rules.allows(FilterMode.CODES, emptyList(), emptyList(), "X", plain))
        assertTrue(Rules.allows(FilterMode.ONLY, listOf("MyBank"), emptyList(), "MyBank", plain))
        assertFalse(Rules.allows(FilterMode.ONLY, listOf("MyBank"), emptyList(), "Parcel", plain))
        assertFalse(Rules.allows(FilterMode.EXCEPT, listOf("MyBank"), emptyList(), "MyBank", plain))
        assertTrue(Rules.allows(FilterMode.EXCEPT, listOf("MyBank"), emptyList(), "Parcel", plain))
        // Sender rules don't apply to app notifications.
        assertTrue(Rules.allows(FilterMode.ONLY, listOf("MyBank"), emptyList(), "Shop", plain, isApp = true))
    }

    @Test fun keywordsNarrowAnyMode() {
        val words = listOf("debited", " credited ")
        assertTrue(Rules.allows(FilterMode.ALL, emptyList(), words, "Bank", "Rs 500 DEBITED from your account"))
        assertFalse(Rules.allows(FilterMode.ALL, emptyList(), words, "Bank", "Your statement is ready"))
        assertTrue(Rules.allows(FilterMode.ALL, emptyList(), listOf("", " "), "Bank", "anything"))
    }

    @Test fun composePutsTheCodeFirst() {
        assertEquals("🔑 482913\nSMS from MyBank:\nCode 482913", Rules.compose("SMS from MyBank:", "Code 482913", "482913"))
        assertEquals("SMS from Parcel:\nOn its way", Rules.compose("SMS from Parcel:", "On its way", null))
        assertEquals("📞 Missed call from X", Rules.compose("📞 Missed call from X", "", null))
    }
}
