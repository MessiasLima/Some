package dev.appoutlet.some.resolver

import dev.appoutlet.some.config.DateTimeStrategy
import dev.appoutlet.some.config.DefaultStrategyProvider
import dev.appoutlet.some.test.defaultTestChain
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.random.Random
import kotlin.reflect.typeOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class LocalDateResolverTest {
    private fun resolverWith(strategy: DateTimeStrategy) = LocalDateResolver(
        DefaultStrategyProvider(mapOf(DateTimeStrategy::class to strategy)),
        Random.Default,
    )

    @Test
    fun `LocalDateResolver generates LocalDate values`() {
        val resolver = LocalDateResolver(DefaultStrategyProvider(), Random.Default)

        val result = resolver.resolve(typeOf<LocalDate>(), defaultTestChain)
        assertIs<LocalDate>(result)
    }

    @Test
    fun `LocalDateResolver generates dates between 1970 and 2100 by default`() {
        val resolver = LocalDateResolver(DefaultStrategyProvider(), Random.Default)
        val min = LocalDate.of(1970, 1, 1)
        val max = LocalDate.of(2100, 1, 1)

        repeat(500) {
            val result = resolver.resolve(typeOf<LocalDate>(), defaultTestChain) as LocalDate
            assertTrue(result in min..max, "Expected $result to be within $min..$max")
        }
    }

    @Test
    fun `LocalDateResolver honours DateTimeStrategy Range in UTC`() {
        val resolver = resolverWith(
            DateTimeStrategy.Range(Instant.parse("2024-02-01T00:00:00Z"), Instant.parse("2024-02-29T23:59:59Z"))
        )

        repeat(100) {
            val result = resolver.resolve(typeOf<LocalDate>(), defaultTestChain) as LocalDate
            assertTrue(result in LocalDate.of(2024, 2, 1)..LocalDate.of(2024, 2, 29), "Unexpected $result")
        }
    }

    @Test
    fun `LocalDateResolver stays within LocalDate limits for distant strategies`() {
        listOf(DateTimeStrategy.DistantPast, DateTimeStrategy.DistantFuture).forEach { strategy ->
            val resolver = resolverWith(strategy)
            repeat(200) {
                val result = resolver.resolve(typeOf<LocalDate>(), defaultTestChain) as LocalDate
                assertTrue(result in LocalDate.MIN..LocalDate.MAX)
            }
        }
    }

    @Test
    fun `LocalDateResolver limits a window outside LocalDate range to the nearest date`() {
        val resolver = resolverWith(DateTimeStrategy.Range(Instant.MIN, Instant.MIN.plusSeconds(10)))

        assertEquals(LocalDate.MIN, resolver.resolve(typeOf<LocalDate>(), defaultTestChain))
    }

    @Test
    fun `LocalDateResolver limits a window beyond LocalDate MAX to LocalDate MAX`() {
        val resolver = resolverWith(DateTimeStrategy.Range(Instant.MAX.minusSeconds(10), Instant.MAX))

        assertEquals(LocalDate.MAX, resolver.resolve(typeOf<LocalDate>(), defaultTestChain))
    }

    @Test
    fun `LocalDateResolver rounds pre-epoch instants down to their UTC day`() {
        val resolver = resolverWith(
            DateTimeStrategy.Range(Instant.parse("1969-12-31T12:00:00Z"), Instant.parse("1969-12-31T18:00:00Z"))
        )

        repeat(20) {
            assertEquals(LocalDate.of(1969, 12, 31), resolver.resolve(typeOf<LocalDate>(), defaultTestChain))
        }
    }

    @Test
    fun `LocalDateResolver Range includes the day of both bounds`() {
        val resolver = resolverWith(
            DateTimeStrategy.Range(Instant.parse("2024-02-01T00:00:00Z"), Instant.parse("2024-02-02T00:00:00Z"))
        )

        val results = List(200) { resolver.resolve(typeOf<LocalDate>(), defaultTestChain) as LocalDate }.toSet()

        assertEquals(setOf(LocalDate.of(2024, 2, 1), LocalDate.of(2024, 2, 2)), results)
    }

    @Test
    fun `LocalDateResolver NearPast generates dates within ten years before today in UTC`() {
        val resolver = resolverWith(DateTimeStrategy.NearPast)

        repeat(100) {
            val before = LocalDate.now(ZoneOffset.UTC)
            val result = resolver.resolve(typeOf<LocalDate>(), defaultTestChain) as LocalDate
            val after = LocalDate.now(ZoneOffset.UTC)
            assertTrue(result in before.minusYears(10)..after, "Unexpected $result")
        }
    }

    @Test
    fun `LocalDateResolver NearFuture generates dates within ten years after today in UTC`() {
        val resolver = resolverWith(DateTimeStrategy.NearFuture)

        repeat(100) {
            val before = LocalDate.now(ZoneOffset.UTC)
            val result = resolver.resolve(typeOf<LocalDate>(), defaultTestChain) as LocalDate
            val after = LocalDate.now(ZoneOffset.UTC)
            assertTrue(result in before..after.plusYears(10), "Unexpected $result")
        }
    }

    @Test
    fun `LocalDateResolver is reproducible with a seeded random`() {
        val first = LocalDateResolver(DefaultStrategyProvider(), Random(42))
        val second = LocalDateResolver(DefaultStrategyProvider(), Random(42))

        repeat(20) {
            assertEquals(
                first.resolve(typeOf<LocalDate>(), defaultTestChain),
                second.resolve(typeOf<LocalDate>(), defaultTestChain),
            )
        }
    }

    @Test
    fun `LocalDateResolver canResolve detects LocalDate type`() {
        val resolver = LocalDateResolver(DefaultStrategyProvider(), Random.Default)
        assertTrue(resolver.canResolve(typeOf<LocalDate>()))
    }

    @Test
    fun `LocalDateResolver does NOT match LocalDateTime`() {
        val resolver = LocalDateResolver(DefaultStrategyProvider(), Random.Default)
        assertFalse(
            resolver.canResolve(typeOf<LocalDateTime>()),
            "LocalDateResolver should NOT match LocalDateTime type"
        )
    }

    @Test
    fun `LocalDateResolver rejects non-LocalDate types`() {
        val resolver = LocalDateResolver(DefaultStrategyProvider(), Random.Default)
        assertFalse(resolver.canResolve(typeOf<String>()))
        assertFalse(resolver.canResolve(typeOf<Int>()))
    }
}
