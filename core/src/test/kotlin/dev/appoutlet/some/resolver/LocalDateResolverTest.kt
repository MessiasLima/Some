package dev.appoutlet.some.resolver

import dev.appoutlet.some.config.DateTimeStrategy
import dev.appoutlet.some.config.DefaultStrategyProvider
import dev.appoutlet.some.test.defaultTestChain
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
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
