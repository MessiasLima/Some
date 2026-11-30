package dev.appoutlet.some.resolver

import java.util.concurrent.ConcurrentHashMap
import kotlin.reflect.KClass

/**
 * Process-wide cache for the leaf subclasses of sealed classes.
 *
 * Sealed hierarchies are fixed after class loading, so the leaf list for a given sealed class never changes.
 * Memoizing it avoids repeating the recursive `sealedSubclasses` walk and its intermediate list allocations on every
 * resolution.
 *
 * The cache is backed by a [ConcurrentHashMap] and is safe to use from multiple threads, which is required because
 * resolver instances created for the default configuration are shared across top-level `some` calls.
 *
 * Entries live for the process lifetime, so the cache size is bounded by the number of distinct sealed classes a
 * process actually resolves.
 */
internal object SealedClassResolverCache {
    private val leafSubclasses = ConcurrentHashMap<KClass<*>, List<KClass<*>>>()

    /**
     * Returns the leaf subclasses of [kClass], computing and caching them on first use.
     *
     * A class without sealed subclasses is considered a leaf itself. Nested sealed hierarchies are flattened, so
     * the returned list only contains classes that can be instantiated.
     *
     * @param kClass Sealed class or interface whose leaf subclasses should be returned.
     * @return The cached leaf subclass list.
     */
    fun leafSubclassesFor(kClass: KClass<*>): List<KClass<*>> {
        return leafSubclasses.computeIfAbsent(kClass) { sealedClass ->
            collectLeafSubclasses(sealedClass)
        }
    }

    private fun collectLeafSubclasses(kClass: KClass<*>): List<KClass<*>> {
        val directSubclasses = kClass.sealedSubclasses
        if (directSubclasses.isEmpty()) {
            return listOf(kClass)
        }
        return directSubclasses.flatMap { subclass ->
            collectLeafSubclasses(subclass)
        }
    }
}
