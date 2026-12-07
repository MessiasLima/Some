package dev.appoutlet.some.resolver

import dev.appoutlet.some.config.DateTimeStrategy
import dev.appoutlet.some.config.DefaultStrategyProvider
import dev.appoutlet.some.test.defaultTestChain
import java.time.Instant
import java.time.ZoneOffset
import java.util.Date
import kotlin.random.Random
import kotlin.reflect.typeOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class DateResolverTest {
    private fun resolverWith(strategy: DateTimeStrategy? = null, random: Random = Random.Default) = DateResolver(
        DefaultStrategyProvider(strategy?.let { mapOf(DateTimeStrategy::class to it) } ?: emptyMap()),
        random,
    )

    private fun DateResolver.next() = resolve(typeOf<Date>(), defaultTestChain) as Date

    private fun assertWithin(min: Instant, max: Instant, actual: Date) {
        assertTrue(actual.toInstant() in min..max, "Expected ${actual.toInstant()} to be within $min..$max")
    }

    @Test
    fun `DateResolver generates Date values`() {
        val result = resolverWith().resolve(typeOf<Date>(), defaultTestChain)
        assertIs<Date>(result)
    }

    @Test
    fun `DateResolver canResolve detects Date type`() {
        assertTrue(resolverWith().canResolve(typeOf<Date>()))
    }

    @Test
    fun `DateResolver rejects non-Date types`() {
        val resolver = resolverWith()
        assertFalse(resolver.canResolve(typeOf<String>()))
        assertFalse(resolver.canResolve(typeOf<Long>()))
        assertFalse(resolver.canResolve(typeOf<Instant>()))
        assertFalse(resolver.canResolve(typeOf<java.sql.Date>()))
    }

    @Test
    fun `Default strategy generates values between 1970 and 2100 with second precision`() {
        val resolver = resolverWith()

        repeat(500) {
            val result = resolver.next()
            assertWithin(DateTimeStrategy.Default.min, DateTimeStrategy.Default.max, result)
            assertEquals(0L, result.time % 1000)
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
    fun `DistantPast strategy is limited to the epoch millisecond range`() {
        val resolver = resolverWith(DateTimeStrategy.DistantPast)

        repeat(100) {
            assertWithin(Instant.ofEpochMilli(Long.MIN_VALUE), Instant.now(), resolver.next())
        }
    }

    @Test
    fun `DistantFuture strategy is limited to the epoch millisecond range`() {
        val resolver = resolverWith(DateTimeStrategy.DistantFuture)

        repeat(100) {
            val before = Instant.now()
            assertWithin(before, Instant.ofEpochMilli(Long.MAX_VALUE), resolver.next())
        }
    }

    @Test
    fun `Range strategy generates values within inclusive bounds`() {
        val min = Instant.parse("2020-01-01T00:00:00Z")
        val max = Instant.parse("2020-01-01T00:00:02Z")
        val resolver = resolverWith(DateTimeStrategy.Range(min, max))

        val results = List(200) { resolver.next().toInstant() }.toSet()

        assertEquals(setOf(min, min.plusSeconds(1), max), results)
    }

    @Test
    fun `Range strategy with fractional min rounds up to the next whole second`() {
        val min = Instant.parse("2020-01-01T00:00:00.500Z")
        val max = Instant.parse("2020-01-01T00:00:02Z")
        val resolver = resolverWith(DateTimeStrategy.Range(min, max))

        val results = List(200) { resolver.next().toInstant() }.toSet()

        assertEquals(setOf(Instant.parse("2020-01-01T00:00:01Z"), max), results)
    }

    @Test
    fun `Range strategy narrower than one second returns min`() {
        val min = Instant.parse("2020-01-01T00:00:00.200Z")
        val max = Instant.parse("2020-01-01T00:00:00.800Z")
        val resolver = resolverWith(DateTimeStrategy.Range(min, max))

        repeat(20) {
            assertEquals(Date.from(min), resolver.next())
        }
    }

    @Test
    fun `Range strategy at Instant MIN and Instant MAX is limited to the epoch millisecond range`() {
        val lowResolver = resolverWith(DateTimeStrategy.Range(Instant.MIN, Instant.MIN.plusSeconds(1)))
        val highResolver = resolverWith(DateTimeStrategy.Range(Instant.MAX.minusSeconds(2), Instant.MAX))

        repeat(20) {
            assertEquals(Date(Long.MIN_VALUE), lowResolver.next())
            assertEquals(Date(Long.MAX_VALUE), highResolver.next())
        }
    }
}
