package com.v2ray.ang.util

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CountryFlagTest {
    @Test fun existingFlagEmojiWins() {
        assertEquals("🇳🇱", CountryFlag.flagForRemarks("🇳🇱 Server 1"))
    }
    @Test fun englishCountryAndCity() {
        assertEquals("🇳🇱", CountryFlag.flagForRemarks("Netherlands VLESS"))
        assertEquals("🇩🇪", CountryFlag.flagForRemarks("Frankfurt-2 Reality"))
    }
    @Test fun persianNames() {
        assertEquals("🇳🇱", CountryFlag.flagForRemarks("هلند ۱"))
        assertEquals("🇹🇷", CountryFlag.flagForRemarks("ترکیه استانبول"))
    }
    @Test fun isoCodeToken() {
        assertEquals("🇫🇮", CountryFlag.flagForRemarks("FI-Helsinki-01".replace("Helsinki", "node")))
        assertEquals("🇺🇸", CountryFlag.flagForRemarks("us-west 3"))
    }
    @Test fun unknownIsGlobe() {
        assertEquals("🌐", CountryFlag.flagForRemarks("Server 42"))
        assertEquals("🌐", CountryFlag.flagForRemarks(""))
        assertEquals("🌐", CountryFlag.flagForRemarks(null))
    }
}
