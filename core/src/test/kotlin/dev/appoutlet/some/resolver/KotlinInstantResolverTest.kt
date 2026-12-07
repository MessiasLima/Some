package dev.appoutlet.some.resolver

import dev.appoutlet.some.config.DateTimeStrategy
import dev.appoutlet.some.config.DefaultStrategyProvider
import dev.appoutlet.some.test.defaultTestChain
import java.time.ZoneOffset
import kotlin.random.Random
import kotlin.reflect.typeOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Instant

class KotlinInstantResolverTest {
    private fun resolverWith(strategy: DateTimeStrategy? = null, random: Random = Random.Default) =
        KotlinInstantResolver(
            DefaultStrategyProvider(strategy?.let { mapOf(DateTimeStrategy::class to it) } ?: emptyMap()),
            random,
        )

    private fun KotlinInstantResolver.next() = resolve(typeOf<Instant>(), defaultTestChain) as Instant

    private fun java.time.Instant.toKotlin() = Instant.fromEpochSeconds(epochSecond, nano)

    private fun assertWithin(min: Instant, max: Instant, actual: Instant) {
        assertTrue(actual in min..max, "Expected $actual to be within $min..$max")
    }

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
    fun `KotlinInstantResolver Range includes both bounds`() {
        val min = java.time.Instant.parse("2020-01-01T00:00:00Z")
        val max = java.time.Instant.parse("2020-01-01T00:00:02Z")
        val resolver = resolverWith(DateTimeStrategy.Range(min, max))

        val results = List(200) { resolver.next() }.toSet()

        assertEquals(setOf(min.toKotlin(), min.plusSeconds(1).toKotlin(), max.toKotlin()), results)
    }

    @Test
    fun `KotlinInstantResolver Range narrower than one second returns min with its nanoseconds`() {
        val min = java.time.Instant.parse("2020-01-01T00:00:00.200Z")
        val max = java.time.Instant.parse("2020-01-01T00:00:00.800Z")
        val resolver = resolverWith(DateTimeStrategy.Range(min, max))

        assertEquals(Instant.parse("2020-01-01T00:00:00.200Z"), resolver.next())
    }

    @Test
    fun `KotlinInstantResolver NearPast generates values within ten years before now`() {
        val resolver = resolverWith(DateTimeStrategy.NearPast)

        repeat(100) {
            val before = java.time.Instant.now()
            val result = resolver.next()
            val after = java.time.Instant.now()
            assertWithin(
                before.atZone(ZoneOffset.UTC).minusYears(10).toInstant().toKotlin(),
                after.toKotlin(),
                result,
            )
        }
    }

    @Test
    fun `KotlinInstantResolver NearFuture generates values within ten years after now`() {
        val resolver = resolverWith(DateTimeStrategy.NearFuture)

        repeat(100) {
            val before = java.time.Instant.now()
            val result = resolver.next()
            val after = java.time.Instant.now()
            assertWithin(
                before.toKotlin(),
                after.atZone(ZoneOffset.UTC).plusYears(10).toInstant().toKotlin(),
                result,
            )
        }
    }

    @Test
    fun `KotlinInstantResolver DistantPast generates values from Instant MIN until now`() {
        val resolver = resolverWith(DateTimeStrategy.DistantPast)

        repeat(100) {
            assertWithin(java.time.Instant.MIN.toKotlin(), java.time.Instant.now().toKotlin(), resolver.next())
        }
    }

    @Test
    fun `KotlinInstantResolver DistantFuture generates values from now until Instant MAX`() {
        val resolver = resolverWith(DateTimeStrategy.DistantFuture)

        repeat(100) {
            val before = java.time.Instant.now().toKotlin()
            assertWithin(before, java.time.Instant.MAX.toKotlin(), resolver.next())
        }
    }

    @Test
    fun `KotlinInstantResolver is reproducible with a seeded random`() {
        val first = resolverWith(random = Random(42))
        val second = resolverWith(random = Random(42))

        repeat(20) {
            assertEquals(first.next(), second.next())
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
