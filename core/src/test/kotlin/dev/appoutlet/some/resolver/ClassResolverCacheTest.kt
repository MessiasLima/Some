package dev.appoutlet.some.resolver

import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.reflect.KFunction
import kotlin.reflect.KTypeParameter
import kotlin.reflect.full.createType
import kotlin.reflect.typeOf
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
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
    fun `validConstructor stores the constructor for the type`() {
        val constructor = SimpleDataClass::class.constructors.single()

        typeOf<SimpleDataClass>().validConstructor = constructor

        assertSame(constructor, typeOf<SimpleDataClass>().validConstructor)
        assertEquals(1, ClassResolverCache.validConstructorCount)
    }

    @Test
    fun `validConstructor keeps distinct types independent`() {
        val simpleConstructor = SimpleDataClass::class.constructors.single()
        val fallbackConstructor = FallbackClass::class.constructors.last()

        typeOf<SimpleDataClass>().validConstructor = simpleConstructor

        assertSame(simpleConstructor, typeOf<SimpleDataClass>().validConstructor)
        assertNull(typeOf<FallbackClass>().validConstructor)
        assertEquals(1, ClassResolverCache.validConstructorCount)

        typeOf<FallbackClass>().validConstructor = fallbackConstructor

        assertSame(fallbackConstructor, typeOf<FallbackClass>().validConstructor)
        assertEquals(2, ClassResolverCache.validConstructorCount)
    }

    @Test
    fun `validConstructor keeps generic instantiations independent`() {
        val constructor = Wrapper::class.constructors.first()

        typeOf<Wrapper<String>>().validConstructor = constructor

        assertSame(constructor, typeOf<Wrapper<String>>().validConstructor)
        assertNull(typeOf<Wrapper<Int>>().validConstructor)
        assertEquals(1, ClassResolverCache.validConstructorCount)

        typeOf<Wrapper<Int>>().validConstructor = constructor

        assertEquals(2, ClassResolverCache.validConstructorCount)
    }

    @Test
    fun `clear removes cached constructors and valid constructors`() {
        val type = typeOf<SimpleDataClass>()
        type.constructors
        type.validConstructor = SimpleDataClass::class.constructors.single()

        ClassResolverCache.clear()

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
                    typeOf<SimpleDataClass>().validConstructor = constructor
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
