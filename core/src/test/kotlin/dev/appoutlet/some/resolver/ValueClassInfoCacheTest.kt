package dev.appoutlet.some.resolver

import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.reflect.typeOf
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

// Test value classes
@JvmInline
value class CachedUserId(val id: Int)

@JvmInline
value class CachedEmail(val value: String)

class ValueClassInfoCacheTest {
    @BeforeTest
    fun clearCache() {
        ValueClassInfoCache.clear()
    }

    @Test
    fun `ValueClassInfoCache caches constructor information per value class`() {
        val first = ValueClassInfoCache.infoFor(CachedUserId::class)
        val second = ValueClassInfoCache.infoFor(CachedUserId::class)

        assertSame(first, second)
        assertEquals(1, ValueClassInfoCache.size)
    }

    @Test
    fun `ValueClassInfoCache keeps distinct value classes independent`() {
        val userIdInfo = ValueClassInfoCache.infoFor(CachedUserId::class)
        val emailInfo = ValueClassInfoCache.infoFor(CachedEmail::class)

        assertEquals(2, ValueClassInfoCache.size)
        assertEquals(typeOf<Int>(), userIdInfo.parameterType)
        assertEquals(typeOf<String>(), emailInfo.parameterType)
    }

    @Test
    fun `ValueClassInfoCache stores constructor parameter type`() {
        val info = ValueClassInfoCache.infoFor(CachedUserId::class)

        assertEquals(typeOf<Int>(), info.parameterType)
        assertEquals(typeOf<Int>(), info.constructor.parameters.single().type)
    }

    @Test
    fun `ValueClassInfoCache is safe when shared across threads`() {
        val executor = Executors.newFixedThreadPool(4)

        try {
            val tasks = List(32) {
                Callable {
                    ValueClassInfoCache.infoFor(CachedUserId::class)
                }
            }
            val results = executor.invokeAll(tasks).map { it.get() }

            assertTrue(results.all { it === results.first() })
            assertEquals(1, ValueClassInfoCache.size)
        } finally {
            executor.shutdownNow()
        }
    }
}
