package dev.appoutlet.some.config

import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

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
}
