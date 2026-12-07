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
