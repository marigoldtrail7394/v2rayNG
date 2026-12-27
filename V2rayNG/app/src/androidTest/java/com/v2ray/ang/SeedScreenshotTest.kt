package com.v2ray.ang

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.v2ray.ang.handler.AngConfigManager
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SeedScreenshotTest {
    @Test
    fun seedDummyConfigs() {
        val cfgs = listOf(
            "vless://11111111-1111-4111-8111-111111111111@nl1.example.com:443?encryption=none&security=tls&sni=nl1.example.com&type=tcp#Netherlands-Amsterdam-01",
            "vless://22222222-2222-4222-8222-222222222222@de1.example.com:443?encryption=none&security=tls&sni=de1.example.com&type=ws&path=%2Fws#Germany-Frankfurt-02",
            "trojan://dummy-password@fi1.example.com:443?security=tls&sni=fi1.example.com&type=tcp#Finland-Helsinki-03"
        ).joinToString("\n")
        val (count, _) = AngConfigManager.importBatchConfig(cfgs, "", false)
        assertTrue("seed import count=$count", count >= 3)
    }
}
