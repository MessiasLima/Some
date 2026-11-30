package dev.appoutlet.some.core

import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.reflect.typeOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SubtypeRelationCacheTest {
    @Test
    fun `isSubtypeOf returns the same result as a direct subtype check`() {
        assertTrue(SubtypeRelationCache.isSubtypeOf(typeOf<MutableList<String>>(), typeOf<List<*>>()))
        assertTrue(SubtypeRelationCache.isSubtypeOf(typeOf<List<String>>(), typeOf<List<Any>>()))
        assertTrue(SubtypeRelationCache.isSubtypeOf(typeOf<String>(), typeOf<String?>()))
        assertTrue(SubtypeRelationCache.isSubtypeOf(typeOf<List<*>>(), typeOf<List<*>>()))
        assertFalse(SubtypeRelationCache.isSubtypeOf(typeOf<List<String>>(), typeOf<MutableList<*>>()))
        assertFalse(SubtypeRelationCache.isSubtypeOf(typeOf<String?>(), typeOf<String>()))
        assertFalse(SubtypeRelationCache.isSubtypeOf(typeOf<List<Any>>(), typeOf<List<String>>()))
    }

    @Test
    fun `isSubtypeOf returns consistent results for repeated lookups`() {
        repeat(5) {
            assertTrue(SubtypeRelationCache.isSubtypeOf(typeOf<String>(), typeOf<String?>()))
            assertFalse(SubtypeRelationCache.isSubtypeOf(typeOf<String?>(), typeOf<String>()))
        }
    }

    @Test
    fun `isSubtypeOf keeps subtype and supertype pairs independent`() {
        assertTrue(SubtypeRelationCache.isSubtypeOf(typeOf<MutableList<String>>(), typeOf<List<*>>()))
        assertTrue(SubtypeRelationCache.isSubtypeOf(typeOf<List<String>>(), typeOf<List<Any>>()))
        assertFalse(SubtypeRelationCache.isSubtypeOf(typeOf<List<*>>(), typeOf<MutableList<*>>()))
        assertFalse(SubtypeRelationCache.isSubtypeOf(typeOf<List<Any>>(), typeOf<List<String>>()))
    }

    @Test
    fun `isSubtypeOf is safe when shared across threads`() {
        val executor = Executors.newFixedThreadPool(4)

        try {
            val tasks = List(64) { index ->
                Callable {
                    if (index % 2 == 0) {
                        SubtypeRelationCache.isSubtypeOf(typeOf<String>(), typeOf<String?>())
                    } else {
                        SubtypeRelationCache.isSubtypeOf(typeOf<String?>(), typeOf<String>())
                    }
                }
            }
            val results = executor.invokeAll(tasks).map { it.get() }

            results.forEachIndexed { index, result ->
                assertEquals(index % 2 == 0, result)
            }
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun `isSubtypeOfCached delegates to the shared cache`() {
        assertTrue(typeOf<MutableList<String>>().isSubtypeOfCached(typeOf<List<*>>()))
        assertTrue(typeOf<String>().isSubtypeOfCached(typeOf<String?>()))
        assertFalse(typeOf<List<String>>().isSubtypeOfCached(typeOf<MutableList<*>>()))
    }
}
