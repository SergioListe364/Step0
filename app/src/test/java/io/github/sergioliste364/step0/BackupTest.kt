package io.github.sergioliste364.step0

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupTest {
    private val config: Map<String, Any> = mapOf(
        "rule_com.example.app" to 30,
        "openmax_com.example.app" to 5,
        "weekend_com.example.app" to 60,
        "pause_apps" to setOf("com.example.app"),
        "groups" to setOf("1|60|com.a,com.b|Redes | \"ocio\""),
        "vertical_tiktok" to false,
        "reels_mode" to "FRIENDS",
        "daily_screen_min" to 240,
        "stretch_min" to 15,
        "counter_on" to true,
        "explore_blocked" to true,
        "focus_scope" to "ONLY",
        "focus_blocked" to emptySet<String>(),
        "focus_minutes" to 45,
        "focus_pomodoro" to "25,5,15,4",
        "focus_strict" to true,
        "focus_schedules" to setOf("7|12345|540|600|false|true"),
    )

    private val excluded = listOf(
        "strict_on", "strict_x", "used_com.a", "used_x", "used_day", "opened_com.a", "stops_20000", "worked_20000",
        "focus_session", "focus_skip_until", "focus_counted_until", "report_week", "welcome_seen", "rule_", "vertical_x",
    )

    private fun file(settings: String) = """{"app":"step0","version":1,"settings":{$settings}}"""

    @Test
    fun whitelist() {
        config.forEach { (key, value) -> assertTrue(key, isBackupValue(key, value)) }
        excluded.forEach { assertFalse(it, isBackupKey(it)) }
    }

    @Test
    fun ranges() {
        assertTrue(isBackupValue("rule_a.b", 0))
        assertTrue(isBackupValue("rule_a.b", 1440))
        assertFalse(isBackupValue("rule_a.b", -1))
        assertFalse(isBackupValue("rule_a.b", 1441))
        assertFalse(isBackupValue("rule_a.b", "30"))
        assertFalse(isBackupValue("openmax_a.b", 0))
        assertFalse(isBackupValue("openmax_a.b", 51))
        assertFalse(isBackupValue("groups", setOf("roto")))
        assertFalse(isBackupValue("focus_schedules", setOf("7|1|1440|600|false|true")))
        assertFalse(isBackupValue("focus_pomodoro", "0,5,15,4"))
        assertFalse(isBackupValue("focus_pomodoro", "25,5,15,100000"))
        assertFalse(isBackupValue("reels_mode", "OTRO"))
    }

    @Test
    fun roundTrip() {
        assertEquals(config, decode(encodeBackup(config + mapOf("strict_on" to true, "used_x" to 5L))))
    }

    @Test
    fun unknownKeysIgnored() {
        val text = file(""""strict_on":{"type":"bool","value":false},"used_x":{"type":"long","value":1},"nuevo":3""")
        assertEquals(emptyMap<String, Any>(), decode(text))
    }

    @Test
    fun badValuesRejected() {
        assertNull(decode(file(""""rule_a.b":{"type":"int","value":5000}""")))
        assertNull(decode(file(""""rule_a.b":{"type":"int","value":"30"}""")))
        assertNull(decode(file(""""rule_a.b":{"type":"string","value":"30"}""")))
        assertNull(decode(file(""""pause_apps":{"type":"set","value":[1]}""")))
    }

    @Test
    fun junkRejected() {
        assertNull(decode(""))
        assertNull(decode("hola"))
        assertNull(decode("[]"))
        assertNull(decode("""{"app":"otra","version":1,"settings":{}}"""))
        assertNull(decode("""{"app":"step0","version":2,"settings":{}}"""))
        assertNull(decode(file("") + " ".repeat(BACKUP_MAX_BYTES)))
    }
}
