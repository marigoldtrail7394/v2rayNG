package com.v2ray.ang.ui.main

import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.dto.entities.ServersCache
import com.v2ray.ang.enums.EConfigType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class MainBestServerTest {
    private fun server(guid: String, delayMillis: Long) = ServersCache(
        guid = guid,
        profile = ProfileItem(configType = EConfigType.VLESS, remarks = guid),
        testDelayMillis = delayMillis
    )

    @Test
    fun emptyListHasNoBestServer() {
        assertNull(selectFastestServer(emptyList()))
    }

    @Test
    fun untestedAndFailedServersNeverWin() {
        assertNull(selectFastestServer(listOf(server("a", 0L), server("b", -1L))))
    }

    @Test
    fun lowestPositiveDelayWins() {
        val best = selectFastestServer(
            listOf(server("a", 120L), server("b", 42L), server("c", -5L), server("d", 0L))
        )
        assertEquals("b", best?.guid)
    }

    @Test
    fun tieKeepsListOrder() {
        val best = selectFastestServer(listOf(server("a", 42L), server("b", 42L)))
        assertEquals("a", best?.guid)
    }
}
