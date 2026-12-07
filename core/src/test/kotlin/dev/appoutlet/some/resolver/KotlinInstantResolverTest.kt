package dev.appoutlet.some.resolver

import dev.appoutlet.some.config.DateTimeStrategy
import dev.appoutlet.some.config.DefaultStrategyProvider
import dev.appoutlet.some.test.defaultTestChain
import kotlin.random.Random
import kotlin.reflect.typeOf
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Instant

class KotlinInstantResolverTest {
    @Test
    fun `KotlinInstantResolver generates Instant values`() {
        val resolver = KotlinInstantResolver(DefaultStrategyProvider(), Random.Default)

        val result = resolver.resolve(typeOf<Instant>(), defaultTestChain)
        assertIs<Instant>(result)
    }

    @Test
    fun `KotlinInstantResolver generates values in the default window`() {
        val resolver = KotlinInstantResolver(DefaultStrategyProvider(), Random.Default)
        val min = Instant.parse("1970-01-01T00:00:00Z")
        val max = Instant.parse("2100-01-01T00:00:00Z")

        repeat(100) {
            val result = resolver.resolve(typeOf<Instant>(), defaultTestChain) as Instant
            assertTrue(result in min..max, "Expected $result to be within $min..$max")
        }
    }

    @Test
    fun `KotlinInstantResolver honours DateTimeStrategy Range`() {
        val min = java.time.Instant.parse("2020-01-01T00:00:00Z")
        val max = java.time.Instant.parse("2020-12-31T23:59:59Z")
        val resolver = KotlinInstantResolver(
            DefaultStrategyProvider(mapOf(DateTimeStrategy::class to DateTimeStrategy.Range(min, max))),
            Random.Default,
        )

        repeat(100) {
            val result = resolver.resolve(typeOf<Instant>(), defaultTestChain) as Instant
            assertTrue(result.epochSeconds in min.epochSecond..max.epochSecond)
        }
    }

    @Test
    fun `KotlinInstantResolver canResolve detects Instant type`() {
        val resolver = KotlinInstantResolver(DefaultStrategyProvider(), Random.Default)
        assertTrue(resolver.canResolve(typeOf<Instant>()))
    }

    @Test
    fun `KotlinInstantResolver rejects non-Instant types`() {
        val resolver = KotlinInstantResolver(DefaultStrategyProvider(), Random.Default)
        assertFalse(resolver.canResolve(typeOf<String>()))
        assertFalse(resolver.canResolve(typeOf<Long>()))
    }

    @Test
    fun `KotlinInstantResolver rejects Java Instant type`() {
        val resolver = KotlinInstantResolver(DefaultStrategyProvider(), Random.Default)
        assertFalse(resolver.canResolve(typeOf<java.time.Instant>()))
    }
}
