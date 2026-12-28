package io.github.sergioliste364.step0.usage

import io.github.sergioliste364.step0.usage.UsageEvent.Type.PAUSED
import io.github.sergioliste364.step0.usage.UsageEvent.Type.RESUMED
import io.github.sergioliste364.step0.usage.UsageEvent.Type.SCREEN_OFF
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class UsageTest {
    private val day = LocalDate.of(2026, 3, 10)
    private val start = day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private fun at(min: Int) = start + min * 60_000L
    private fun e(pkg: String, type: UsageEvent.Type, min: Int) = UsageEvent(pkg, type, at(min))

    /** Minutos por app del día de prueba. */
    private fun minutes(vararg events: UsageEvent, to: Int = 600) =
        usageByDay(events.toList(), start, at(to), ZoneOffset.UTC)[day].orEmpty().mapValues { it.value / 60_000 }

    @Test fun abrirYCerrar() = assertEquals(
        mapOf("a" to 15L),
        minutes(e("a", RESUMED, 10), e("a", PAUSED, 20), e("a", RESUMED, 30), e("a", PAUSED, 35)),
    )

    @Test fun variasActividadesDeLaMismaApp() = assertEquals(
        mapOf("a" to 30L),
        minutes(e("a", RESUMED, 0), e("a", RESUMED, 10), e("a", PAUSED, 11), e("a", PAUSED, 30)),
    )

    @Test fun sinPausedCierraOtraAppPantallaOFinal() = assertEquals(
        mapOf("a" to 10L, "b" to 5L, "c" to 20L),
        minutes(e("a", RESUMED, 0), e("b", RESUMED, 10), e("b", SCREEN_OFF, 15), e("c", RESUMED, 40), to = 60),
    )

    @Test fun pausedDeAppYaCerradaNoCuenta() = assertEquals(
        mapOf("a" to 10L, "b" to 10L),
        minutes(e("a", RESUMED, 0), e("b", RESUMED, 10), e("a", PAUSED, 11), e("b", PAUSED, 20)),
    )

    @Test fun pausedSinResumedSoloSiEsElPrimero() {
        assertEquals(mapOf("a" to 7L), minutes(e("a", PAUSED, 7)))
        assertEquals(emptyMap<String, Long>(), minutes(e("x", SCREEN_OFF, 1), e("a", PAUSED, 7)))
    }

    @Test fun parteEnMedianoche() {
        val r = usageByDay(
            listOf(e("a", RESUMED, 23 * 60 + 50), e("a", PAUSED, 24 * 60 + 5)),
            start, at(48 * 60), ZoneOffset.UTC,
        )
        assertEquals(mapOf(day to mapOf("a" to 600_000L), day.plusDays(1) to mapOf("a" to 300_000L)), r)
    }
}
