package dev.appoutlet.some.resolver

import dev.appoutlet.some.config.DefaultStrategyProvider
import dev.appoutlet.some.core.FixtureContext
import dev.appoutlet.some.test.defaultTestChain
import kotlin.random.Random
import kotlin.reflect.KType
import kotlin.reflect.KTypeProjection
import kotlin.reflect.full.createType
import kotlin.reflect.typeOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

data class CustomFactoryClass(val value: String)

private class TypeParameterContainer<T>

class CustomTypeFactoryResolverTest {
    @Test
    fun `CustomTypeFactoryResolver canResolve detects registered types`() {
        val resolver = CustomFactoryResolver(
            DefaultStrategyProvider(),
            mapOf(typeOf<CustomFactoryClass>() to { CustomFactoryClass("test") }),
            Random.Default
        )
        assertTrue(resolver.canResolve(typeOf<CustomFactoryClass>()))
    }

    @Test
    fun `CustomTypeFactoryResolver canResolve rejects unregistered types`() {
        val resolver = CustomFactoryResolver(
            DefaultStrategyProvider(),
            mapOf(typeOf<CustomFactoryClass>() to { CustomFactoryClass("test") }),
            Random.Default
        )
        assertFalse(resolver.canResolve(typeOf<String>()))
        assertFalse(resolver.canResolve(typeOf<Int>()))
    }

    @Test
    fun `CustomTypeFactoryResolver resolve returns factory result`() {
        val resolver = CustomFactoryResolver(
            DefaultStrategyProvider(),
            mapOf(typeOf<CustomFactoryClass>() to { CustomFactoryClass("from-factory") }),
            Random.Default
        )
        val result = resolver.resolve(typeOf<CustomFactoryClass>(), defaultTestChain)
        assertNotNull(result)
        assertTrue(result is CustomFactoryClass)
    }

    @Test
    fun `CustomTypeFactoryResolver resolve returns null for an unregistered type`() {
        val resolver = CustomFactoryResolver(
            DefaultStrategyProvider(),
            emptyMap(),
            Random.Default
        )

        assertNull(resolver.resolve(typeOf<String>(), defaultTestChain))
    }

    @Test
    fun `CustomTypeFactoryResolver matches an exact generic type`() {
        val resolver = createResolver(
            typeFactories = mapOf(typeOf<List<Number>>() to { listOf<Number>(1, 2) }),
        )

        assertTrue(resolver.canResolve(typeOf<List<Number>>()))
        assertEquals(listOf<Number>(1, 2), resolver.resolve(typeOf<List<Number>>(), defaultTestChain))
    }

    @Test
    fun `CustomTypeFactoryResolver rejects a different generic instantiation`() {
        val resolver = createResolver(
            typeFactories = mapOf(typeOf<List<Number>>() to { listOf<Number>(1, 2) }),
        )

        assertFalse(resolver.canResolve(typeOf<List<String>>()))
        assertNull(resolver.resolve(typeOf<List<String>>(), defaultTestChain))
    }

    @Test
    fun `CustomTypeFactoryResolver supports a non-null fallback for nullable requests`() {
        val resolver = createResolver(
            typeFactories = mapOf(typeOf<List<Number>>() to { listOf<Number>(1, 2) }),
        )

        assertTrue(resolver.canResolve(typeOf<List<Number>?>()))
        assertEquals(listOf<Number>(1, 2), resolver.resolve(typeOf<List<Number>?>(), defaultTestChain))
    }

    @Test
    fun `CustomTypeFactoryResolver prefers an exact nullable key over the non-null fallback`() {
        val resolver = createResolver(
            typeFactories = mapOf(
                typeOf<List<Int>>() to { listOf(1) },
                typeOf<List<Int>?>() to { listOf(2) },
            ),
        )

        assertEquals(listOf(1), resolver.resolve(typeOf<List<Int>>(), defaultTestChain))
        assertEquals(listOf(2), resolver.resolve(typeOf<List<Int>?>(), defaultTestChain))
    }

    @Test
    fun `CustomTypeFactoryResolver ignores a nullable key for a non-null request`() {
        val resolver = createResolver(
            typeFactories = mapOf(typeOf<List<Int>?>() to { listOf(9) }),
        )

        assertFalse(resolver.canResolve(typeOf<List<Int>>()))
        assertNull(resolver.resolve(typeOf<List<Int>>(), defaultTestChain))
    }

    @Test
    fun `CustomTypeFactoryResolver matches an explicit KType built at runtime`() {
        val key = List::class.createType(listOf(KTypeProjection.invariant(typeOf<Int>())))
        val resolver = createResolver(
            typeFactories = mapOf(key to { listOf(42) }),
        )

        assertTrue(resolver.canResolve(typeOf<List<Int>>()))
        assertEquals(listOf(42), resolver.resolve(typeOf<List<Int>>(), defaultTestChain))
    }

    @Test
    fun `CustomTypeFactoryResolver applies a class-wide key to every instantiation`() {
        val resolver = createResolver(
            typeFactories = mapOf(typeOf<List<*>>() to { listOf("class-factory") }),
        )

        assertEquals(listOf("class-factory"), resolver.resolve(typeOf<List<Number>>(), defaultTestChain))
        assertEquals(listOf("class-factory"), resolver.resolve(typeOf<List<String>>(), defaultTestChain))
        assertEquals(listOf("class-factory"), resolver.resolve(typeOf<List<String>?>(), defaultTestChain))
    }

    @Test
    fun `CustomTypeFactoryResolver prefers an exact registration over a class-wide one`() {
        val resolver = createResolver(
            typeFactories = mapOf(
                typeOf<List<*>>() to { listOf("class-factory") },
                typeOf<List<Number>>() to { listOf<Number>(1, 2) },
            ),
        )

        assertEquals(listOf<Number>(1, 2), resolver.resolve(typeOf<List<Number>>(), defaultTestChain))
        assertEquals(listOf("class-factory"), resolver.resolve(typeOf<List<String>>(), defaultTestChain))
    }

    @Test
    fun `CustomTypeFactoryResolver rejects a type parameter classifier`() {
        val typeParameter = TypeParameterContainer::class.typeParameters.single().createType()
        val resolver = createResolver(
            typeFactories = mapOf(typeOf<List<Int>>() to { listOf(1) }),
        )

        assertFalse(resolver.canResolve(typeParameter))
        assertNull(resolver.resolve(typeParameter, defaultTestChain))
    }

    private fun createResolver(
        typeFactories: Map<KType, FixtureContext.() -> Any?> = emptyMap(),
    ) = CustomFactoryResolver(
        strategyProvider = DefaultStrategyProvider(),
        typeFactories = typeFactories,
        random = Random.Default,
    )
}
