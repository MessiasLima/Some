package dev.appoutlet.some.core

import java.util.concurrent.ConcurrentHashMap
import kotlin.reflect.KType
import kotlin.reflect.full.isSubtypeOf

/**
 * Process-wide cache for [KType.isSubtypeOf] results.
 *
 * Types are stable values, so the result of a subtype check never changes for a given subtype/supertype pair.
 * Memoizing those results avoids repeating the reflection traversal that [KType.isSubtypeOf] performs over the
 * type's classifier and arguments on every resolver check.
 *
 * The cache is backed by a [ConcurrentHashMap] and is safe to use from multiple threads, which is required because
 * resolver instances created for the default configuration are shared across top-level `some` calls.
 *
 * Entries live for the process lifetime, so the cache size is bounded by the number of distinct type pairs a
 * process actually resolves.
 */
internal object SubtypeRelationCache {
    private val relations = ConcurrentHashMap<Relation, Boolean>()

    /**
     * Returns whether [subtype] is the same type as, or a subtype of, [supertype].
     *
     * The first lookup for a pair computes the relation with [KType.isSubtypeOf] and stores it; later lookups
     * reuse the stored value without recomputing. Results match [KType.isSubtypeOf] exactly, including type
     * arguments, variance, and nullability.
     *
     * @param subtype Type to check.
     * @param supertype Base type or star projection to check against.
     * @return `true` when [subtype] is [supertype] or a subtype of it, `false` otherwise.
     */
    fun isSubtypeOf(subtype: KType, supertype: KType): Boolean {
        return relations.computeIfAbsent(Relation(subtype, supertype)) {
            subtype.isSubtypeOf(supertype)
        }
    }

    /**
     * Key identifying a cached subtype/supertype relation.
     *
     * @param subtype Type being checked.
     * @param supertype Base type or star projection it was checked against.
     */
    private data class Relation(
        val subtype: KType,
        val supertype: KType,
    )
}

/**
 * Returns whether this type is the same type as, or a subtype of, [base], reusing
 * [SubtypeRelationCache] results.
 *
 * Prefer this helper over importing `kotlin.reflect.full.isSubtypeOf` directly so repeated checks across
 * resolvers reuse cached results. The shared detekt configuration flags direct imports of that function.
 *
 * @param base Base type or star projection to check against.
 * @return `true` when this type is [base] or a subtype of it, `false` otherwise.
 */
internal fun KType.isSubtypeOfCached(base: KType): Boolean {
    return SubtypeRelationCache.isSubtypeOf(this, base)
}
