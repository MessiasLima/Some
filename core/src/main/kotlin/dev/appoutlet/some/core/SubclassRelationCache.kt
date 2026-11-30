package dev.appoutlet.some.core

import java.util.concurrent.ConcurrentHashMap
import kotlin.reflect.KClass
import kotlin.reflect.full.isSubclassOf

/**
 * Process-wide cache for [KClass.isSubclassOf] results.
 *
 * Class hierarchies are fixed after class loading, so the result of a subclass check never changes for a given
 * subclass/superclass pair. Memoizing those results avoids repeating the reflection traversal that
 * [KClass.isSubclassOf] performs over `KClass.supertypes` on every resolver check.
 *
 * The cache is backed by a [ConcurrentHashMap] and is safe to use from multiple threads, which is required because
 * resolver instances created for the default configuration are shared across top-level `some` calls.
 *
 * Entries live for the process lifetime, so the cache size is bounded by the number of distinct class pairs a
 * process actually resolves.
 */
internal object SubclassRelationCache {
    private val relations = ConcurrentHashMap<Relation, Boolean>()

    /**
     * Returns whether [subclass] is the same class as, or a subclass of, [superclass].
     *
     * The first lookup for a pair computes the relation with [KClass.isSubclassOf] and stores it; later lookups
     * reuse the stored value without recomputing. Results match [KClass.isSubclassOf] exactly, including
     * self-relations and interface supertypes.
     *
     * @param subclass Class to check.
     * @param superclass Base class or interface to check against.
     * @return `true` when [subclass] is [superclass] or a subclass of it, `false` otherwise.
     */
    fun isSubclassOf(subclass: KClass<*>, superclass: KClass<*>): Boolean {
        return relations.computeIfAbsent(Relation(subclass, superclass)) {
            subclass.isSubclassOf(superclass)
        }
    }

    /**
     * Key identifying a cached subclass/superclass relation.
     *
     * @param subclass Class being checked.
     * @param superclass Base class or interface it was checked against.
     */
    private data class Relation(
        val subclass: KClass<*>,
        val superclass: KClass<*>,
    )
}

/**
 * Returns whether this class is the same class as, or a subclass of, [base], reusing
 * [SubclassRelationCache] results.
 *
 * Prefer this helper over importing `kotlin.reflect.full.isSubclassOf` directly so repeated checks across
 * resolvers reuse cached results. The shared detekt configuration flags direct imports of that function.
 *
 * @param base Base class or interface to check against.
 * @return `true` when this class is [base] or a subclass of it, `false` otherwise.
 */
internal fun KClass<*>.isSubclassOfCached(base: KClass<*>): Boolean {
    return SubclassRelationCache.isSubclassOf(this, base)
}
