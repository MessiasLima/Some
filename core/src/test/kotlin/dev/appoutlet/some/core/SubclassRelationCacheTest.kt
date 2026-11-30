package dev.appoutlet.some.core

import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private interface Marker

private class Marked : Marker

class SubclassRelationCacheTest {
    @Test
    fun `isSubclassOf returns the same result as a direct subclass check`() {
        assertTrue(SubclassRelationCache.isSubclassOf(String::class, CharSequence::class))
        assertTrue(SubclassRelationCache.isSubclassOf(ArrayList::class, List::class))
        assertTrue(SubclassRelationCache.isSubclassOf(Marked::class, Marker::class))
        assertTrue(SubclassRelationCache.isSubclassOf(Int::class, Number::class))
        assertTrue(SubclassRelationCache.isSubclassOf(String::class, String::class))
        assertTrue(SubclassRelationCache.isSubclassOf(String::class, Any::class))
        assertFalse(SubclassRelationCache.isSubclassOf(List::class, Set::class))
        assertFalse(SubclassRelationCache.isSubclassOf(String::class, Int::class))
    }

    @Test
    fun `isSubclassOf returns consistent results for repeated lookups`() {
        repeat(5) {
            assertTrue(SubclassRelationCache.isSubclassOf(String::class, CharSequence::class))
            assertFalse(SubclassRelationCache.isSubclassOf(String::class, Int::class))
        }
    }

    @Test
    fun `isSubclassOf keeps subclass and superclass pairs independent`() {
        assertTrue(SubclassRelationCache.isSubclassOf(ArrayList::class, List::class))
        assertTrue(SubclassRelationCache.isSubclassOf(ArrayList::class, Collection::class))
        assertFalse(SubclassRelationCache.isSubclassOf(List::class, ArrayList::class))
        assertFalse(SubclassRelationCache.isSubclassOf(Set::class, List::class))
    }

    @Test
    fun `isSubclassOf is safe when shared across threads`() {
        val executor = Executors.newFixedThreadPool(4)

        try {
            val tasks = List(64) { index ->
                Callable {
                    if (index % 2 == 0) {
                        SubclassRelationCache.isSubclassOf(String::class, CharSequence::class)
                    } else {
                        SubclassRelationCache.isSubclassOf(List::class, Set::class)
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
    fun `isSubclassOfCached delegates to the shared cache`() {
        assertTrue(String::class.isSubclassOfCached(CharSequence::class))
        assertTrue(ArrayList::class.isSubclassOfCached(List::class))
        assertTrue(Marked::class.isSubclassOfCached(Marker::class))
        assertFalse(List::class.isSubclassOfCached(Set::class))
    }
}
