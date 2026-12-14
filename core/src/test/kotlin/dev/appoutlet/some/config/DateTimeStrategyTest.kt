package dev.appoutlet.some.config

import dev.appoutlet.some.some
import dev.appoutlet.some.someSetup
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue

class DateTimeStrategyTest {
    @Test
    fun `default strategy is Default`() {
        assertSame(DateTimeStrategy.Default, DateTimeStrategy.default)
    }

    @Test
    fun `Default window spans 1970 to 2100`() {
        assertEquals(Instant.parse("1970-01-01T00:00:00Z"), DateTimeStrategy.Default.min)
        assertEquals(Instant.parse("2100-01-01T00:00:00Z"), DateTimeStrategy.Default.max)
    }

    @Test
    fun `Range accepts valid min and max`() {
        val min = Instant.parse("2020-01-01T00:00:00Z")
        val max = Instant.parse("2025-01-01T00:00:00Z")

        val strategy = DateTimeStrategy.Range(min, max)

        assertEquals(min, strategy.min)
        assertEquals(max, strategy.max)
    }

    @Test
    fun `Range accepts equal min and max`() {
        val instant = Instant.parse("2020-01-01T00:00:00Z")

        val strategy = DateTimeStrategy.Range(instant, instant)

        assertEquals(instant, strategy.min)
        assertEquals(instant, strategy.max)
    }

    @Test
    fun `Range rejects inverted min and max`() {
        val min = Instant.parse("2025-01-01T00:00:00Z")
        val max = Instant.parse("2020-01-01T00:00:00Z")

        val error = assertFailsWith<IllegalArgumentException> {
            DateTimeStrategy.Range(min, max)
        }

        assertEquals(
            "DateTimeStrategy.Range requires min <= max, but got min=$min and max=$max",
            error.message,
        )
    }

    @Test
    fun `key is DateTimeStrategy class`() {
        assertSame(DateTimeStrategy::class, DateTimeStrategy.Default.key)
        assertSame(DateTimeStrategy::class, DateTimeStrategy.NearPast.key)
        assertSame(DateTimeStrategy::class, DateTimeStrategy.NearFuture.key)
        assertSame(DateTimeStrategy::class, DateTimeStrategy.DistantPast.key)
        assertSame(DateTimeStrategy::class, DateTimeStrategy.DistantFuture.key)
        assertSame(DateTimeStrategy::class, DateTimeStrategy.Range(Instant.MIN, Instant.MAX).key)
    }

    @Test
    fun `Range applies to every built-in date and time type through someSetup`() {
        val min = Instant.parse("2024-03-10T00:00:00Z")
        val max = Instant.parse("2024-03-12T23:59:59Z")
        val fixtures = someSetup {
            strategy(DateTimeStrategy.Range(min, max))
        }
        val minDateTime = LocalDateTime.ofInstant(min, ZoneOffset.UTC)
        val maxDateTime = LocalDateTime.ofInstant(max, ZoneOffset.UTC)

        repeat(50) {
            assertTrue(fixtures.some<Instant>() in min..max)
            assertTrue(fixtures.some<kotlin.time.Instant>().epochSeconds in min.epochSecond..max.epochSecond)
            assertTrue(fixtures.some<LocalDate>() in minDateTime.toLocalDate()..maxDateTime.toLocalDate())
            assertTrue(fixtures.some<LocalDateTime>() in minDateTime..maxDateTime)
            assertTrue(fixtures.some<ZonedDateTime>().toInstant() in min..max)
        }
    }

    @Test
    fun `ZoneId is resolvable with the default configuration`() {
        assertTrue(some<ZoneId>().id in ZoneId.getAvailableZoneIds())
    }

    @Test
    fun `ZoneOffset is resolvable with the default configuration`() {
        val offset = some<ZoneOffset>()

        assertTrue(offset.totalSeconds in ZoneOffset.MIN.totalSeconds..ZoneOffset.MAX.totalSeconds)
    }

    @Test
    fun `ZonedDateTime is resolvable with the default configuration`() {
        assertTrue(some<ZonedDateTime>().zone.id in ZoneId.getAvailableZoneIds())
    }
}
