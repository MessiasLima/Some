package dev.appoutlet.some.resolver

import java.util.concurrent.ConcurrentHashMap
import kotlin.reflect.KType
import kotlin.reflect.full.createType

/**
 * Process-wide cache for the non-null counterpart of nullable [KType]s.
 *
 * The non-null version of a type is derived only from the type itself, so it never changes and can be shared between
 * resolver instances. Memoizing it avoids repeating the `createType` call and its argument list work on every
 * nullable resolution.
 *
 * The cache is backed by a [ConcurrentHashMap] and is safe to use from multiple threads.
 *
 * Entries live for the process lifetime, so the cache size is bounded by the number of distinct nullable types a
 * process actually resolves.
 */
internal object NonNullTypeCache {
    private val cache = ConcurrentHashMap<KType, KType>()

    /**
     * Returns a copy of [type] with the nullable marker removed, computing and caching it on first use.
     *
     * Type arguments and their nested nullability are preserved unchanged. Types without a classifier are returned
     * as-is.
     *
     * @param type Nullable type whose non-null counterpart should be returned.
     * @return The cached non-null counterpart of [type].
     */
    fun nonNullTypeFor(type: KType): KType {
        return cache.computeIfAbsent(type) { nullableType ->
            nullableType.classifier?.createType(nullableType.arguments, false) ?: nullableType
        }
    }

    /**
     * Number of nullable types with a cached non-null counterpart. Intended for tests.
     */
    internal val size: Int
        get() = cache.size

    /**
     * Removes all cached non-null counterparts. Intended for tests.
     */
    internal fun clear() {
        cache.clear()
    }
}
