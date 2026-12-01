package dev.appoutlet.some.resolver

import java.util.concurrent.ConcurrentHashMap
import kotlin.reflect.KClass
import kotlin.reflect.KFunction
import kotlin.reflect.KType

/**
 * Process-wide cache for constructor metadata used by [ClassResolver].
 *
 * Reflection information about a class never changes after class loading, so it can be shared between every
 * [ClassResolver] instance instead of being rebuilt per resolver. Two kinds of information are memoized:
 *
 * - The constructor list of a class, keyed by [KClass]. Declaration order is preserved.
 * - The constructor that last successfully instantiated a type, keyed by [KType]. Generic arguments are part of the
 *   key, so `Box<String>` and `Box<Int>` keep independent selections.
 *
 * Caching a valid constructor only changes the order in which constructors are attempted: it is always tried first,
 * but a failure still falls through to the remaining constructors and the next successful one becomes the new entry.
 * Constructor arguments, constructed objects, default-value decisions, property factories, and random constructor
 * failures therefore keep their per-resolution behavior.
 *
 * The cache is backed by [ConcurrentHashMap]s and is safe to use from multiple threads, which is required because
 * resolver instances created for the default configuration are shared across top-level `some` calls.
 *
 * Entries live for the process lifetime, so the cache size is bounded by the number of distinct classes and types a
 * process actually resolves.
 */
internal object ClassResolverCache {
    private val constructors = ConcurrentHashMap<KClass<*>, List<KFunction<*>>>()
    private val validConstructors = ConcurrentHashMap<KType, KFunction<*>>()

    /**
     * Returns the constructors of [kClass] in declaration order, computing and caching them on first use.
     *
     * @param kClass Class whose constructors should be returned.
     * @return The cached constructor list.
     */
    fun constructorsFor(kClass: KClass<*>): List<KFunction<*>> {
        return constructors.computeIfAbsent(kClass) { reflectedClass ->
            reflectedClass.constructors.toList()
        }
    }

    /**
     * Returns the constructor last known to instantiate [type], or `null` when none succeeded yet.
     *
     * @param type Type whose cached constructor should be returned.
     * @return The cached constructor, or `null`.
     */
    fun validConstructorFor(type: KType): KFunction<*>? {
        return validConstructors[type]
    }

    /**
     * Stores [constructor] as the constructor known to instantiate [type].
     *
     * @param type Type the constructor successfully instantiated.
     * @param constructor Constructor that produced the instance.
     */
    fun cacheValidConstructor(type: KType, constructor: KFunction<*>) {
        validConstructors[type] = constructor
    }

    /**
     * Number of classes with cached constructor metadata. Intended for tests.
     */
    internal val size: Int
        get() = constructors.size

    /**
     * Number of types with a cached valid constructor. Intended for tests.
     */
    internal val validConstructorCount: Int
        get() = validConstructors.size

    /**
     * Removes all cached constructor metadata. Intended for tests.
     */
    internal fun clear() {
        constructors.clear()
        validConstructors.clear()
    }
}

/**
 * Returns the constructors of this type's classifier, reusing [ClassResolverCache] metadata.
 *
 * Types without a [KClass] classifier have no constructors and resolve to an empty list.
 */
internal val KType.constructors: List<KFunction<*>>
    get() {
        val kClass = classifier as? KClass<*> ?: return emptyList()
        return ClassResolverCache.constructorsFor(kClass)
    }

/**
 * Constructor last known to instantiate this type, reusing [ClassResolverCache] results.
 *
 * Reading returns `null` until a constructor succeeds. Assigning a constructor stores it so subsequent resolutions
 * of this exact type (including its generic arguments) can skip failing constructors.
 */
internal var KType.validConstructor: KFunction<*>?
    get() = ClassResolverCache.validConstructorFor(this)
    set(value) {
        if (value != null) {
            ClassResolverCache.cacheValidConstructor(this, value)
        }
    }
