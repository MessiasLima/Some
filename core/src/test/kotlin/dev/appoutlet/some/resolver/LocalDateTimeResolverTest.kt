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

class LocalDateTimeResolverTest {
    private fun resolverWith(strategy: DateTimeStrategy) = LocalDateTimeResolver(
        DefaultStrategyProvider(mapOf(DateTimeStrategy::class to strategy)),
        Random.Default,
    )

    @Test
    fun `LocalDateTimeResolver generates LocalDateTime values`() {
        val resolver = LocalDateTimeResolver(DefaultStrategyProvider(), Random.Default)

        val result = resolver.resolve(typeOf<LocalDateTime>(), defaultTestChain)
        assertIs<LocalDateTime>(result)
    }

    @Test
    fun `LocalDateTimeResolver generates values between 1970 and 2100 by default`() {
        val resolver = LocalDateTimeResolver(DefaultStrategyProvider(), Random.Default)
        val min = LocalDateTime.of(1970, 1, 1, 0, 0)
        val max = LocalDateTime.of(2100, 1, 1, 0, 0)

        repeat(500) {
            val result = resolver.resolve(typeOf<LocalDateTime>(), defaultTestChain) as LocalDateTime
            assertTrue(result in min..max, "Expected $result to be within $min..$max")
        }
    }

    @Test
    fun `LocalDateTimeResolver honours DateTimeStrategy Range in UTC`() {
        val resolver = resolverWith(
            DateTimeStrategy.Range(Instant.parse("2024-02-01T10:00:00Z"), Instant.parse("2024-02-01T12:00:00Z"))
        )
        val min = LocalDateTime.of(2024, 2, 1, 10, 0)
        val max = LocalDateTime.of(2024, 2, 1, 12, 0)

        repeat(100) {
            val result = resolver.resolve(typeOf<LocalDateTime>(), defaultTestChain) as LocalDateTime
            assertTrue(result in min..max, "Expected $result to be within $min..$max")
        }
    }

    @Test
    fun `LocalDateTimeResolver stays within LocalDateTime limits for distant strategies`() {
        listOf(DateTimeStrategy.DistantPast, DateTimeStrategy.DistantFuture).forEach { strategy ->
            val resolver = resolverWith(strategy)
            repeat(200) {
                val result = resolver.resolve(typeOf<LocalDateTime>(), defaultTestChain) as LocalDateTime
                assertTrue(result in LocalDateTime.MIN..LocalDateTime.MAX)
            }
        }
    }

    @Test
    fun `LocalDateTimeResolver limits a window below LocalDateTime MIN to LocalDateTime MIN`() {
        val resolver = resolverWith(DateTimeStrategy.Range(Instant.MIN, Instant.MIN.plusSeconds(10)))

        assertEquals(LocalDateTime.MIN, resolver.resolve(typeOf<LocalDateTime>(), defaultTestChain))
    }

    @Test
    fun `LocalDateTimeResolver limits a window beyond LocalDateTime MAX to LocalDateTime MAX`() {
        val resolver = resolverWith(DateTimeStrategy.Range(Instant.MAX.minusSeconds(10), Instant.MAX))

        assertEquals(LocalDateTime.MAX, resolver.resolve(typeOf<LocalDateTime>(), defaultTestChain))
    }

    @Test
    fun `LocalDateTimeResolver Range with fractional min rounds up to the next whole second`() {
        val resolver = resolverWith(
            DateTimeStrategy.Range(Instant.parse("2024-02-01T10:00:00.500Z"), Instant.parse("2024-02-01T10:00:02Z"))
        )

        val results = List(200) { resolver.resolve(typeOf<LocalDateTime>(), defaultTestChain) }.toSet()

        assertEquals(setOf(LocalDateTime.of(2024, 2, 1, 10, 0, 1), LocalDateTime.of(2024, 2, 1, 10, 0, 2)), results)
    }

    @Test
    fun `LocalDateTimeResolver Range narrower than one second returns min`() {
        val resolver = resolverWith(
            DateTimeStrategy.Range(Instant.parse("2024-02-01T10:00:00.200Z"), Instant.parse("2024-02-01T10:00:00.800Z"))
        )

        assertEquals(
            LocalDateTime.of(2024, 2, 1, 10, 0, 0, 200_000_000),
            resolver.resolve(typeOf<LocalDateTime>(), defaultTestChain),
        )
    }

    @Test
    fun `LocalDateTimeResolver NearPast generates values within ten years before now in UTC`() {
        val resolver = resolverWith(DateTimeStrategy.NearPast)

        repeat(100) {
            val before = LocalDateTime.now(ZoneOffset.UTC)
            val result = resolver.resolve(typeOf<LocalDateTime>(), defaultTestChain) as LocalDateTime
            val after = LocalDateTime.now(ZoneOffset.UTC)
            assertTrue(result in before.minusYears(10)..after, "Unexpected $result")
        }
    }

    @Test
    fun `LocalDateTimeResolver NearFuture generates values within ten years after now in UTC`() {
        val resolver = resolverWith(DateTimeStrategy.NearFuture)

        repeat(100) {
            val before = LocalDateTime.now(ZoneOffset.UTC)
            val result = resolver.resolve(typeOf<LocalDateTime>(), defaultTestChain) as LocalDateTime
            val after = LocalDateTime.now(ZoneOffset.UTC)
            assertTrue(result in before..after.plusYears(10), "Unexpected $result")
        }
    }

    @Test
    fun `LocalDateTimeResolver is reproducible with a seeded random`() {
        val first = LocalDateTimeResolver(DefaultStrategyProvider(), Random(42))
        val second = LocalDateTimeResolver(DefaultStrategyProvider(), Random(42))

        repeat(20) {
            assertEquals(
                first.resolve(typeOf<LocalDateTime>(), defaultTestChain),
                second.resolve(typeOf<LocalDateTime>(), defaultTestChain),
            )
        }
    }

    @Test
    fun `LocalDateTimeResolver canResolve detects LocalDateTime type`() {
        val resolver = LocalDateTimeResolver(DefaultStrategyProvider(), Random.Default)
        assertTrue(resolver.canResolve(typeOf<LocalDateTime>()))
    }

    @Test
    fun `LocalDateTimeResolver does NOT match LocalDate`() {
        val resolver = LocalDateTimeResolver(DefaultStrategyProvider(), Random.Default)
        assertFalse(
            resolver.canResolve(typeOf<LocalDate>()),
            "LocalDateTimeResolver should NOT match LocalDate type"
        )
    }

    @Test
    fun `LocalDateTimeResolver rejects non-LocalDateTime types`() {
        val resolver = LocalDateTimeResolver(DefaultStrategyProvider(), Random.Default)
        assertFalse(resolver.canResolve(typeOf<String>()))
        assertFalse(resolver.canResolve(typeOf<Int>()))
    }
}
