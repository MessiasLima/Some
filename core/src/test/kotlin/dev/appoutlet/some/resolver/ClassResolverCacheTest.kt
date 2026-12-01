package dev.appoutlet.some.resolver

import dev.appoutlet.some.exception.SomeCircularReferenceException
import dev.appoutlet.some.exception.SomeInstantiationException
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.reflect.KFunction
import kotlin.reflect.KTypeParameter
import kotlin.reflect.full.createType
import kotlin.reflect.typeOf
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

private class GenericHolder<T>

class ClassResolverCacheTest {
    @BeforeTest
    fun clearCache() {
        ClassResolverCache.clear()
    }

    @Test
    fun `isConstructableClass caches the resolvability of a type`() {
        assertTrue(typeOf<SimpleDataClass>().isConstructableClass)
        assertTrue(typeOf<SimpleDataClass>().isConstructableClass)

        assertEquals(1, ClassResolverCache.resolvableTypeCount)
    }

    @Test
    fun `isConstructableClass rejects types handled by other resolvers`() {
        assertFalse(typeOf<String>().isConstructableClass)
        assertFalse(typeOf<Int>().isConstructableClass)
        assertFalse(typeOf<List<String>>().isConstructableClass)
        assertFalse(typeOf<AbstractClass>().isConstructableClass)
        assertFalse(typeOf<TestSealed>().isConstructableClass)
        assertFalse(typeOf<String>().isConstructableClass)

        assertEquals(5, ClassResolverCache.resolvableTypeCount)
    }

    @Test
    fun `isConstructableClass caches types without class classifier`() {
        val typeParameterType = GenericHolder::class.typeParameters.single().createType()

        assertFalse(typeParameterType.isConstructableClass)

        assertEquals(1, ClassResolverCache.resolvableTypeCount)
    }

    @Test
    fun `constructors reuses cached constructors for the same type`() {
        val first = typeOf<SimpleDataClass>().constructors
        val second = typeOf<SimpleDataClass>().constructors

        assertSame(first, second)
        assertEquals(1, ClassResolverCache.size)
    }

    @Test
    fun `constructors keeps distinct classes independent`() {
        val simple = typeOf<SimpleDataClass>().constructors
        val empty = typeOf<EmptyConstructorClass>().constructors

        assertEquals(SimpleDataClass::class.constructors.toList(), simple)
        assertEquals(EmptyConstructorClass::class.constructors.toList(), empty)
        assertEquals(2, ClassResolverCache.size)
    }

    @Test
    fun `constructors preserves constructor declaration order`() {
        assertEquals(FallbackClass::class.constructors.toList(), typeOf<FallbackClass>().constructors)
    }

    @Test
    fun `constructors returns empty list for types without class classifier`() {
        val typeParameterType = GenericHolder::class.typeParameters.single().createType()

        assertTrue(typeParameterType.classifier is KTypeParameter)
        assertTrue(typeParameterType.constructors.isEmpty())
        assertEquals(0, ClassResolverCache.size)
    }

    @Test
    fun `validConstructor is null until a constructor is cached`() {
        assertNull(typeOf<SimpleDataClass>().validConstructor)
        assertEquals(0, ClassResolverCache.validConstructorCount)
    }

    @Test
    fun `validConstructor exposes the cached constructor`() {
        val constructor = SimpleDataClass::class.constructors.single()

        ClassResolverCache.cacheValidConstructor(typeOf<SimpleDataClass>(), constructor)

        assertSame(constructor, typeOf<SimpleDataClass>().validConstructor)
        assertEquals(1, ClassResolverCache.validConstructorCount)
    }

    @Test
    fun `validConstructor keeps distinct types independent`() {
        val simpleConstructor = SimpleDataClass::class.constructors.single()
        val fallbackConstructor = FallbackClass::class.constructors.last()

        ClassResolverCache.cacheValidConstructor(typeOf<SimpleDataClass>(), simpleConstructor)

        assertSame(simpleConstructor, typeOf<SimpleDataClass>().validConstructor)
        assertNull(typeOf<FallbackClass>().validConstructor)
        assertEquals(1, ClassResolverCache.validConstructorCount)

        ClassResolverCache.cacheValidConstructor(typeOf<FallbackClass>(), fallbackConstructor)

        assertSame(fallbackConstructor, typeOf<FallbackClass>().validConstructor)
        assertEquals(2, ClassResolverCache.validConstructorCount)
    }

    @Test
    fun `validConstructor keeps generic instantiations independent`() {
        val constructor = Wrapper::class.constructors.first()

        ClassResolverCache.cacheValidConstructor(typeOf<Wrapper<String>>(), constructor)

        assertSame(constructor, typeOf<Wrapper<String>>().validConstructor)
        assertNull(typeOf<Wrapper<Int>>().validConstructor)
        assertEquals(1, ClassResolverCache.validConstructorCount)

        ClassResolverCache.cacheValidConstructor(typeOf<Wrapper<Int>>(), constructor)

        assertEquals(2, ClassResolverCache.validConstructorCount)
    }

    @Test
    fun `instantiate caches the constructor that succeeds`() {
        val attemptedParameterCounts = mutableListOf<Int>()
        val attempt: (KFunction<*>) -> Any = { constructor ->
            attemptedParameterCounts += constructor.parameters.size
            if (constructor.parameters.size > 1) error("Primary constructor cannot be used")
            FallbackClass("name")
        }

        val first = typeOf<FallbackClass>().instantiate(attempt)
        val second = typeOf<FallbackClass>().instantiate(attempt)

        assertTrue(first is FallbackClass)
        assertTrue(second is FallbackClass)
        assertEquals(listOf(2, 1, 1), attemptedParameterCounts)
        assertEquals(1, ClassResolverCache.validConstructorCount)
    }

    @Test
    fun `instantiate rethrows circular references without caching a constructor`() {
        assertFailsWith<SomeCircularReferenceException> {
            typeOf<SimpleDataClass>().instantiate {
                throw SomeCircularReferenceException(typeOf<SimpleDataClass>(), emptyList())
            }
        }

        assertEquals(0, ClassResolverCache.validConstructorCount)
    }

    @Test
    fun `instantiate summarizes every failure when all constructors fail`() {
        val exception = assertFailsWith<SomeInstantiationException> {
            typeOf<FallbackClass>().instantiate { constructor ->
                error("Cannot construct ${constructor.parameters.map { it.name }}")
            }
        }

        assertTrue(exception.message!!.contains("All constructors failed"))
        assertTrue(exception.message!!.contains("[name, extra]"))
        assertTrue(exception.message!!.contains("[name]"))
        assertEquals(0, ClassResolverCache.validConstructorCount)
    }

    @Test
    fun `clear removes cached reflection data`() {
        val type = typeOf<SimpleDataClass>()
        type.isConstructableClass
        type.constructors
        ClassResolverCache.cacheValidConstructor(type, SimpleDataClass::class.constructors.single())

        ClassResolverCache.clear()

        assertEquals(0, ClassResolverCache.resolvableTypeCount)
        assertEquals(0, ClassResolverCache.size)
        assertEquals(0, ClassResolverCache.validConstructorCount)
        assertNull(type.validConstructor)
    }

    @Test
    fun `constructors is safe when shared across threads`() {
        val executor = Executors.newFixedThreadPool(4)

        try {
            val tasks = List(32) {
                Callable { typeOf<SimpleDataClass>().constructors }
            }
            val results: List<List<KFunction<*>>> = executor.invokeAll(tasks).map { it.get() }

            assertTrue(results.all { it === results.first() })
            assertEquals(1, ClassResolverCache.size)
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun `validConstructor is safe when shared across threads`() {
        val constructor = SimpleDataClass::class.constructors.single()
        val executor = Executors.newFixedThreadPool(4)

        try {
            val tasks = List(32) {
                Callable {
                    ClassResolverCache.cacheValidConstructor(typeOf<SimpleDataClass>(), constructor)
                    typeOf<SimpleDataClass>().validConstructor
                }
            }
            val results = executor.invokeAll(tasks).map { it.get() }

            assertTrue(results.all { it === constructor })
            assertEquals(1, ClassResolverCache.validConstructorCount)
        } finally {
            executor.shutdownNow()
        }
    }
}
