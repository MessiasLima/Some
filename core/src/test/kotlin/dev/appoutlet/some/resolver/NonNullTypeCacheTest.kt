package dev.appoutlet.some.resolver

import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.reflect.typeOf
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private class VarianceBox<T>

class NonNullTypeCacheTest {
    @BeforeTest
    fun clearCache() {
        NonNullTypeCache.clear()
    }

    @Test
    fun `NonNullTypeCache caches the non-null type per nullable type`() {
        val first = NonNullTypeCache.nonNullTypeFor(typeOf<List<String?>?>())
        val second = NonNullTypeCache.nonNullTypeFor(typeOf<List<String?>?>())

        assertEquals(typeOf<List<String?>>(), first)
        assertEquals(first, second)
        assertEquals(1, NonNullTypeCache.size)
    }

    @Test
    fun `NonNullTypeCache keeps distinct nullable types independent`() {
        NonNullTypeCache.nonNullTypeFor(typeOf<String?>())
        NonNullTypeCache.nonNullTypeFor(typeOf<List<String?>?>())

        assertEquals(2, NonNullTypeCache.size)
    }

    @Test
    fun `NonNullTypeCache preserves nested nullability and variance`() {
        assertEquals(
            typeOf<VarianceBox<out String?>>(),
            NonNullTypeCache.nonNullTypeFor(typeOf<VarianceBox<out String?>?>()),
        )
    }

    @Test
    fun `NonNullTypeCache is safe when shared across threads`() {
        val executor = Executors.newFixedThreadPool(4)

        try {
            val tasks = List(32) {
                Callable { NonNullTypeCache.nonNullTypeFor(typeOf<List<String?>?>()) }
            }
            val results = executor.invokeAll(tasks).map { it.get() }

            assertTrue(results.all { it == typeOf<List<String?>>() })
            assertEquals(1, NonNullTypeCache.size)
        } finally {
            executor.shutdownNow()
        }
    }
}
