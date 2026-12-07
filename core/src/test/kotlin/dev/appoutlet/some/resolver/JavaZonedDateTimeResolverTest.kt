@file:Suppress("DEPRECATION")

package dev.appoutlet.some.resolver

import dev.appoutlet.some.config.DateTimeStrategy
import dev.appoutlet.some.config.DefaultStrategyProvider
import dev.appoutlet.some.config.NullableStrategy
import dev.appoutlet.some.config.Strategy
import dev.appoutlet.some.config.ZonedDateTimeStrategy
import dev.appoutlet.some.config.buildSomeConfig
import dev.appoutlet.some.core.ResolverChain
import dev.appoutlet.some.someSetup
import dev.appoutlet.some.test.defaultTestChain
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.random.Random
import kotlin.reflect.typeOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class JavaZonedDateTimeResolverTest {
    private fun resolverWith(vararg strategies: Strategy) = JavaZonedDateTimeResolver(
        DefaultStrategyProvider(strategies.associateBy { it.key }),
        Random.Default,
    )

    private fun assertWithin(min: Instant, max: Instant, actual: ZonedDateTime) {
        val instant = actual.toInstant()
        assertTrue(instant in min..max, "Expected $instant to be within $min..$max")
    }

    @Test
    fun `JavaZonedDateTimeResolver generates ZonedDateTime values`() {
        val resolver = resolverWith()

        val result = resolver.resolve(typeOf<ZonedDateTime>(), defaultTestChain)
        assertIs<ZonedDateTime>(result)
    }

    @Test
    fun `JavaZonedDateTimeResolver canResolve detects ZonedDateTime type`() {
        val resolver = resolverWith()
        assertTrue(resolver.canResolve(typeOf<ZonedDateTime>()))
    }

    @Test
    fun `JavaZonedDateTimeResolver rejects other types`() {
        val resolver = resolverWith()
        assertFalse(resolver.canResolve(typeOf<String>()), "Should not resolve String")
        assertFalse(resolver.canResolve(typeOf<Int>()), "Should not resolve Int")
        assertFalse(resolver.canResolve(typeOf<Instant>()), "Should not resolve java.time.Instant")
    }

    @Test
    fun `Default strategy generates values between 1970 and 2100 with random zone`() {
        val resolver = resolverWith()

        repeat(500) {
            val result = resolver.resolve(typeOf<ZonedDateTime>(), defaultTestChain) as ZonedDateTime
            assertWithin(DateTimeStrategy.Default.min, DateTimeStrategy.Default.max, result)
            assertTrue(result.zone.id in ZoneId.getAvailableZoneIds())
            result.toInstant().toEpochMilli() // must not overflow
        }
    }

    @Test
    fun `DateTimeStrategy Range is honoured`() {
        val min = Instant.parse("2020-01-01T00:00:00Z")
        val max = Instant.parse("2025-01-01T00:00:00Z")
        val resolver = resolverWith(DateTimeStrategy.Range(min, max))

        repeat(100) {
            assertWithin(min, max, resolver.resolve(typeOf<ZonedDateTime>(), defaultTestChain) as ZonedDateTime)
        }
    }

    @Test
    fun `distant strategies never exceed the range a ZonedDateTime can represent`() {
        listOf(DateTimeStrategy.DistantPast, DateTimeStrategy.DistantFuture).forEach { strategy ->
            val resolver = resolverWith(strategy)
            repeat(200) {
                assertIs<ZonedDateTime>(resolver.resolve(typeOf<ZonedDateTime>(), defaultTestChain))
            }
        }
    }

    @Test
    fun `DateTimeStrategy NearPast generates values within ten years before now`() {
        val resolver = resolverWith(DateTimeStrategy.NearPast)

        repeat(100) {
            val before = Instant.now()
            val result = resolver.resolve(typeOf<ZonedDateTime>(), defaultTestChain) as ZonedDateTime
            val after = Instant.now()
            assertWithin(before.atZone(ZoneOffset.UTC).minusYears(10).toInstant(), after, result)
        }
    }

    @Test
    fun `DateTimeStrategy NearFuture generates values within ten years after now`() {
        val resolver = resolverWith(DateTimeStrategy.NearFuture)

        repeat(100) {
            val before = Instant.now()
            val result = resolver.resolve(typeOf<ZonedDateTime>(), defaultTestChain) as ZonedDateTime
            val after = Instant.now()
            assertWithin(before, after.atZone(ZoneOffset.UTC).plusYears(10).toInstant(), result)
        }
    }

    @Test
    fun `Range narrower than one second returns min`() {
        val min = Instant.parse("2020-01-01T00:00:00.200Z")
        val max = Instant.parse("2020-01-01T00:00:00.800Z")
        val resolver = resolverWith(DateTimeStrategy.Range(min, max))

        val result = resolver.resolve(typeOf<ZonedDateTime>(), defaultTestChain) as ZonedDateTime

        assertEquals(min, result.toInstant())
    }

    @Test
    fun `windows at the edges of Instant range work with extreme zone offsets`() {
        val earliest = Instant.MIN to Instant.MIN.plusSeconds(10)
        val latest = Instant.MAX.minusSeconds(10) to Instant.MAX
        val offsets = listOf(ZoneOffset.MIN, ZoneOffset.UTC, ZoneOffset.MAX)

        listOf(earliest, latest).forEach { (min, max) ->
            offsets.forEach { offset ->
                val resolver = resolverWith(ZonedDateTimeStrategy.Range(min, max, offset))
                repeat(20) {
                    val result = resolver.resolve(typeOf<ZonedDateTime>(), defaultTestChain) as ZonedDateTime
                    assertEquals(offset, result.zone)
                }
            }
        }
    }

    @Test
    fun `DateTimeStrategy registered through someSetup is honoured`() {
        val min = Instant.parse("2024-01-01T00:00:00Z")
        val max = Instant.parse("2024-01-31T23:59:59Z")
        val fixtures = someSetup {
            strategy(DateTimeStrategy.Range(min, max))
        }

        repeat(50) {
            assertWithin(min, max, fixtures.some<ZonedDateTime>())
        }
    }

    @Test
    fun `ZoneId factory pins the zone`() {
        val zoneId = ZoneId.of("Europe/London")
        val fixtures = someSetup {
            factory(ZoneId::class) { zoneId }
        }

        repeat(50) {
            assertEquals(zoneId, fixtures.some<ZonedDateTime>().zone)
        }
    }

    @Test
    fun `seeded configuration generates reproducible values`() {
        val first = someSetup { seed = 42 }
        val second = someSetup { seed = 42 }

        repeat(20) {
            assertEquals(first.some<ZonedDateTime>(), second.some<ZonedDateTime>())
        }
    }

    @Test
    fun `legacy ZonedDateTimeStrategy takes precedence over DateTimeStrategy`() {
        val min = Instant.parse("2020-01-01T00:00:00Z")
        val max = Instant.parse("2025-01-01T00:00:00Z")
        val resolver = resolverWith(
            DateTimeStrategy.DistantFuture,
            ZonedDateTimeStrategy.Range(min, max),
        )

        repeat(100) {
            assertWithin(min, max, resolver.resolve(typeOf<ZonedDateTime>(), defaultTestChain) as ZonedDateTime)
        }
    }

    @Test
    fun `legacy Default strategy uses the realistic default window`() {
        val resolver = resolverWith(ZonedDateTimeStrategy.Default)

        repeat(100) {
            val result = resolver.resolve(typeOf<ZonedDateTime>(), defaultTestChain) as ZonedDateTime
            assertWithin(DateTimeStrategy.Default.min, DateTimeStrategy.Default.max, result)
        }
    }

    @Test
    fun `legacy NearPast strategy generates values within ten years before now`() {
        val resolver = resolverWith(ZonedDateTimeStrategy.NearPast)

        repeat(100) {
            val before = Instant.now()
            val result = resolver.resolve(typeOf<ZonedDateTime>(), defaultTestChain) as ZonedDateTime
            val after = Instant.now()
            assertWithin(before.atZone(ZoneOffset.UTC).minusYears(10).toInstant(), after, result)
        }
    }

    @Test
    fun `legacy NearFuture strategy generates values within ten years after now`() {
        val resolver = resolverWith(ZonedDateTimeStrategy.NearFuture)

        repeat(100) {
            val before = Instant.now()
            val result = resolver.resolve(typeOf<ZonedDateTime>(), defaultTestChain) as ZonedDateTime
            val after = Instant.now()
            assertWithin(before.minusSeconds(1), after.atZone(ZoneOffset.UTC).plusYears(10).toInstant(), result)
        }
    }

    @Test
    fun `legacy Range strategy with zoneId uses supplied zone`() {
        val min = Instant.parse("2020-01-01T00:00:00Z")
        val max = Instant.parse("2025-01-01T00:00:00Z")
        val zoneId = ZoneId.of("America/Sao_Paulo")
        val resolver = resolverWith(ZonedDateTimeStrategy.Range(min, max, zoneId))

        repeat(50) {
            val result = resolver.resolve(typeOf<ZonedDateTime>(), defaultTestChain) as ZonedDateTime
            assertEquals(zoneId, result.zone)
            assertWithin(min, max, result)
        }
    }

    @Test
    fun `legacy DistantPast strategy generates values until now`() {
        val resolver = resolverWith(DateTimeStrategy.NearFuture, ZonedDateTimeStrategy.DistantPast)

        repeat(100) {
            val result = resolver.resolve(typeOf<ZonedDateTime>(), defaultTestChain) as ZonedDateTime
            assertWithin(Instant.MIN, Instant.now(), result)
        }
    }

    @Test
    fun `legacy DistantFuture strategy generates values from now`() {
        val resolver = resolverWith(DateTimeStrategy.NearPast, ZonedDateTimeStrategy.DistantFuture)

        repeat(100) {
            val before = Instant.now()
            val result = resolver.resolve(typeOf<ZonedDateTime>(), defaultTestChain) as ZonedDateTime
            assertWithin(before, Instant.MAX, result)
        }
    }

    @Test
    fun `legacy Range strategy without zoneId resolves the zone through the ZoneId factory`() {
        val min = Instant.parse("2020-01-01T00:00:00Z")
        val max = Instant.parse("2025-01-01T00:00:00Z")
        val zoneId = ZoneId.of("Asia/Tokyo")
        val fixtures = someSetup {
            strategy(ZonedDateTimeStrategy.Range(min, max))
            factory(ZoneId::class) { zoneId }
        }

        repeat(50) {
            val result = fixtures.some<ZonedDateTime>()
            assertEquals(zoneId, result.zone)
            assertWithin(min, max, result)
        }
    }

    @Test
    fun `legacy Range zoneId takes precedence over a ZoneId factory`() {
        val min = Instant.parse("2020-01-01T00:00:00Z")
        val max = Instant.parse("2025-01-01T00:00:00Z")
        val strategyZone = ZoneId.of("America/Sao_Paulo")
        val fixtures = someSetup {
            strategy(ZonedDateTimeStrategy.Range(min, max, strategyZone))
            factory(ZoneId::class) { ZoneId.of("Asia/Tokyo") }
        }

        repeat(50) {
            assertEquals(strategyZone, fixtures.some<ZonedDateTime>().zone)
        }
    }

    @Test
    fun `legacy ZonedDateTimeStrategy integrates with SomeConfig`() {
        val min = Instant.parse("2020-01-01T00:00:00Z")
        val max = Instant.parse("2025-01-01T00:00:00Z")
        val zoneId = ZoneId.of("Europe/London")
        val config = buildSomeConfig {
            strategy(ZonedDateTimeStrategy.Range(min, max, zoneId))
        }
        val chain = ResolverChain(config.buildResolvers(), config[NullableStrategy::class])

        repeat(50) {
            val result = chain.resolve(typeOf<ZonedDateTime>()) as ZonedDateTime
            assertEquals(zoneId, result.zone)
            assertWithin(min, max, result)
        }
    }
}
