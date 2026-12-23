package dev.appoutlet.some.resolver

import dev.appoutlet.some.config.CollectionStrategy
import dev.appoutlet.some.config.DefaultStrategyProvider
import dev.appoutlet.some.some
import dev.appoutlet.some.someSetup
import dev.appoutlet.some.test.defaultTestChain
import org.junit.jupiter.api.Assertions.assertFalse
import kotlin.random.Random
import kotlin.reflect.typeOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ArrayResolverTest {
    @Test
    fun `ArrayResolver generates array with correct size`() {
        val strategyProvider = DefaultStrategyProvider(
            mapOf(CollectionStrategy::class to CollectionStrategy(3..5))
        )
        val resolver = ArrayResolver(strategyProvider, Random.Default)

        val result = resolver.resolve(typeOf<Array<String>>(), defaultTestChain)
        assertIs<Array<*>>(result)
        assertTrue(result.size in 3..5)
        assertTrue(result.all { it is String })
    }

    @Test
    fun `ArrayResolver generates array with Int elements`() {
        val resolver = ArrayResolver(DefaultStrategyProvider(), Random.Default)

        val result = resolver.resolve(typeOf<Array<Int>>(), defaultTestChain)
        assertIs<Array<*>>(result)
        assertTrue(result.all { it is Int })
    }

    @Test
    fun `ArrayResolver generates array with Class elements`() {
        data class User(val name: String, val age: Int)

        val resolver = ArrayResolver(DefaultStrategyProvider(), Random.Default)

        val result = resolver.resolve(typeOf<Array<User>>(), defaultTestChain)
        assertIs<Array<*>>(result)
        assertTrue(result.all { it is User })
    }

    @Test
    fun `ArrayResolver canResolve detects Array types`() {
        val resolver = ArrayResolver(DefaultStrategyProvider(), Random.Default)
        assertTrue(resolver.canResolve(typeOf<Array<String>>()))
        assertTrue(resolver.canResolve(typeOf<Array<Int>>()))
    }

    @Test
    fun `ArrayResolver rejects non-Array types`() {
        val resolver = ArrayResolver(DefaultStrategyProvider(), Random.Default)
        assertFalse(resolver.canResolve(typeOf<String>()))
        assertFalse(resolver.canResolve(typeOf<Int>()))
        assertFalse(resolver.canResolve(typeOf<List<String>>()))
    }

    @Test
    fun `ArrayResolver generates arrays compatible with reified cast for boxed primitives`() {
        val result = someSetup().some<Array<Byte>>()

        assertEquals(Byte::class.javaObjectType, result.javaClass.componentType)
    }

    @Test
    fun `ArrayResolver generates typed arrays for reference elements`() {
        val result = someSetup().some<Array<String>>()

        assertEquals(String::class.java, result.javaClass.componentType)
    }

    @Test
    fun `ArrayResolver generates nested typed arrays`() {
        val result = someSetup().some<Array<Array<Byte>>>()

        assertEquals(Byte::class.javaObjectType, result.javaClass.componentType.componentType)
    }

    @Test
    fun `ArrayResolver keeps typed component for nullable elements`() {
        val result = someSetup().some<Array<String?>>()

        assertEquals(String::class.java, result.javaClass.componentType)
    }

    @Test
    fun `ArrayResolver throws error on star projection`() {
        val resolver = ArrayResolver(DefaultStrategyProvider(), Random.Default)

        assertFailsWith<IllegalStateException> {
            resolver.resolve(typeOf<Array<*>>(), defaultTestChain)
        }
    }
}
