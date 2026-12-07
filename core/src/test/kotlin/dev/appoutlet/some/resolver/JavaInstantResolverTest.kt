package dev.appoutlet.some.resolver

import dev.appoutlet.some.config.DateTimeStrategy
import dev.appoutlet.some.config.DefaultStrategyProvider
import dev.appoutlet.some.test.defaultTestChain
import java.time.Instant
import java.time.ZoneOffset
import kotlin.random.Random
import kotlin.reflect.typeOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class JavaInstantResolverTest {
    private fun resolverWith(strategy: DateTimeStrategy? = null, random: Random = Random.Default) = JavaInstantResolver(
        DefaultStrategyProvider(strategy?.let { mapOf(DateTimeStrategy::class to it) } ?: emptyMap()),
        random,
    )

    private fun JavaInstantResolver.next() = resolve(typeOf<Instant>(), defaultTestChain) as Instant

    private fun assertWithin(min: Instant, max: Instant, actual: Instant) {
        assertTrue(actual in min..max, "Expected $actual to be within $min..$max")
    }

    @Test
    fun `JavaInstantResolver generates Instant values`() {
        val result = resolverWith().resolve(typeOf<Instant>(), defaultTestChain)
        assertIs<Instant>(result)
    }

    @Test
    fun `Default strategy generates values between 1970 and 2100 that convert to epoch millis`() {
        val resolver = resolverWith()

        repeat(500) {
            val result = resolver.next()
            assertWithin(DateTimeStrategy.Default.min, DateTimeStrategy.Default.max, result)
            result.toEpochMilli() // must not overflow
        }
    }

    @Test
    fun `Default strategy is reproducible with a seeded random`() {
        val first = resolverWith(random = Random(42))
        val second = resolverWith(random = Random(42))

        repeat(20) {
            assertEquals(first.next(), second.next())
        }
    }

    @Test
    fun `NearPast strategy generates values within ten years before now`() {
        val resolver = resolverWith(DateTimeStrategy.NearPast)

        repeat(100) {
            val before = Instant.now()
            val result = resolver.next()
            val after = Instant.now()
            assertWithin(before.atZone(ZoneOffset.UTC).minusYears(10).toInstant(), after, result)
        }
    }

    @Test
    fun `NearFuture strategy generates values within ten years after now`() {
        val resolver = resolverWith(DateTimeStrategy.NearFuture)

        repeat(100) {
            val before = Instant.now()
            val result = resolver.next()
            val after = Instant.now()
            assertWithin(before, after.atZone(ZoneOffset.UTC).plusYears(10).toInstant(), result)
        }
    }

    @Test
    fun `DistantPast strategy generates values from Instant MIN until now`() {
        val resolver = resolverWith(DateTimeStrategy.DistantPast)

        repeat(100) {
            assertWithin(Instant.MIN, Instant.now(), resolver.next())
        }
    }

    @Test
    fun `DistantFuture strategy generates values from now until Instant MAX`() {
        val resolver = resolverWith(DateTimeStrategy.DistantFuture)

        repeat(100) {
            val before = Instant.now()
            assertWithin(before, Instant.MAX, resolver.next())
        }
    }

    @Test
    fun `Range strategy generates values within inclusive bounds`() {
        val min = Instant.parse("2020-01-01T00:00:00Z")
        val max = Instant.parse("2020-01-01T00:00:02Z")
        val resolver = resolverWith(DateTimeStrategy.Range(min, max))

        val results = List(200) { resolver.next() }.toSet()

        assertEquals(setOf(min, min.plusSeconds(1), max), results)
    }

    @Test
    fun `Range strategy with equal bounds returns that instant`() {
        val instant = Instant.parse("2020-01-01T00:00:00.500Z")
        val resolver = resolverWith(DateTimeStrategy.Range(instant, instant))

        assertEquals(instant, resolver.next())
    }

    @Test
    fun `Range strategy with fractional min rounds up to the next whole second`() {
        val min = Instant.parse("2020-01-01T00:00:00.500Z")
        val max = Instant.parse("2020-01-01T00:00:02Z")
        val resolver = resolverWith(DateTimeStrategy.Range(min, max))

        val results = List(200) { resolver.next() }.toSet()

        assertEquals(setOf(Instant.parse("2020-01-01T00:00:01Z"), max), results)
    }

    @Test
    fun `Range strategy narrower than one second returns min`() {
        val min = Instant.parse("2020-01-01T00:00:00.200Z")
        val max = Instant.parse("2020-01-01T00:00:00.800Z")
        val resolver = resolverWith(DateTimeStrategy.Range(min, max))

        repeat(20) {
            assertEquals(min, resolver.next())
        }
    }

    @Test
    fun `Range strategy at Instant MIN and Instant MAX does not overflow`() {
        val lowResolver = resolverWith(DateTimeStrategy.Range(Instant.MIN, Instant.MIN.plusSeconds(1)))
        val highResolver = resolverWith(DateTimeStrategy.Range(Instant.MAX.minusSeconds(2), Instant.MAX))

        repeat(50) {
            assertWithin(Instant.MIN, Instant.MIN.plusSeconds(1), lowResolver.next())
            assertWithin(Instant.MAX.minusSeconds(2), Instant.MAX, highResolver.next())
        }
    }

    @Test
    fun `Range strategy is reproducible with a seeded random`() {
        val strategy = DateTimeStrategy.Range(
            Instant.parse("2020-01-01T00:00:00Z"),
            Instant.parse("2030-01-01T00:00:00Z"),
        )
        val first = resolverWith(strategy, Random(7))
        val second = resolverWith(strategy, Random(7))

        repeat(20) {
            assertEquals(first.next(), second.next())
        }
    }

    @Test
    fun `JavaInstantResolver canResolve detects Instant type`() {
        assertTrue(resolverWith().canResolve(typeOf<Instant>()))
    }

    @Test
    fun `JavaInstantResolver rejects non-Instant types`() {
        val resolver = resolverWith()
        assertFalse(resolver.canResolve(typeOf<String>()))
        assertFalse(resolver.canResolve(typeOf<Long>()))
        assertFalse(resolver.canResolve(typeOf<kotlin.time.Instant>()))
    }
}
