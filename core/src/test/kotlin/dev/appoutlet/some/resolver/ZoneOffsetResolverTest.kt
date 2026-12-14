package dev.appoutlet.some.resolver

import dev.appoutlet.some.test.defaultTestChain
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.random.Random
import kotlin.reflect.typeOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ZoneOffsetResolverTest {
    @Test
    fun `ZoneOffsetResolver generates ZoneOffset values within the supported range`() {
        val resolver = ZoneOffsetResolver(Random.Default)

        repeat(50) {
            val result = resolver.resolve(typeOf<ZoneOffset>(), defaultTestChain)
            assertIs<ZoneOffset>(result)
            assertTrue(result.totalSeconds in ZoneOffset.MIN.totalSeconds..ZoneOffset.MAX.totalSeconds)
        }
    }

    @Test
    fun `ZoneOffsetResolver is reproducible with a seeded random`() {
        val first = ZoneOffsetResolver(Random(7))
        val second = ZoneOffsetResolver(Random(7))

        repeat(20) {
            assertEquals(
                first.resolve(typeOf<ZoneOffset>(), defaultTestChain),
                second.resolve(typeOf<ZoneOffset>(), defaultTestChain),
            )
        }
    }

    @Test
    fun `ZoneOffsetResolver canResolve detects ZoneOffset type`() {
        val resolver = ZoneOffsetResolver(Random.Default)
        assertTrue(resolver.canResolve(typeOf<ZoneOffset>()))
    }

    @Test
    fun `ZoneOffsetResolver rejects non-ZoneOffset types`() {
        val resolver = ZoneOffsetResolver(Random.Default)
        assertFalse(resolver.canResolve(typeOf<String>()))
        assertFalse(resolver.canResolve(typeOf<Int>()))
        assertFalse(resolver.canResolve(typeOf<ZoneId>()))
    }
}
