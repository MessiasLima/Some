package dev.appoutlet.some.resolver

import dev.appoutlet.some.test.defaultTestChain
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.random.Random
import kotlin.reflect.typeOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ZoneIdResolverTest {
    @Test
    fun `ZoneIdResolver generates available ZoneId values`() {
        val resolver = ZoneIdResolver(Random.Default)

        repeat(50) {
            val result = resolver.resolve(typeOf<ZoneId>(), defaultTestChain)
            assertIs<ZoneId>(result)
            assertTrue(result.id in ZoneId.getAvailableZoneIds())
        }
    }

    @Test
    fun `ZoneIdResolver is reproducible with a seeded random`() {
        val first = ZoneIdResolver(Random(7))
        val second = ZoneIdResolver(Random(7))

        repeat(20) {
            assertEquals(
                first.resolve(typeOf<ZoneId>(), defaultTestChain),
                second.resolve(typeOf<ZoneId>(), defaultTestChain),
            )
        }
    }

    @Test
    fun `ZoneIdResolver canResolve detects ZoneId type`() {
        val resolver = ZoneIdResolver(Random.Default)
        assertTrue(resolver.canResolve(typeOf<ZoneId>()))
    }

    @Test
    fun `ZoneIdResolver rejects non-ZoneId types`() {
        val resolver = ZoneIdResolver(Random.Default)
        assertFalse(resolver.canResolve(typeOf<String>()))
        assertFalse(resolver.canResolve(typeOf<ZonedDateTime>()))
    }
}
