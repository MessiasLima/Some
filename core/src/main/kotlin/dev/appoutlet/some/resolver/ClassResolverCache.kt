package dev.appoutlet.some.resolver

import dev.appoutlet.some.core.isSubclassOfCached
import dev.appoutlet.some.exception.SomeCircularReferenceException
import dev.appoutlet.some.exception.SomeInstantiationException
import dev.appoutlet.some.logging.logger
import java.lang.reflect.Modifier
import java.util.concurrent.ConcurrentHashMap
import kotlin.reflect.KClass
import kotlin.reflect.KFunction
import kotlin.reflect.KType

/**
 * Process-wide cache for the reflection work done by [ClassResolver].
 *
 * Reflection information about a class never changes after class loading, so it is shared between every
 * [ClassResolver] instance instead of being rebuilt or recomputed per resolver. The cache memoizes:
 *
 * - whether a type is a constructable class that [ClassResolver] should handle,
 * - the constructor list of a class, keyed by [KClass],
 * - the constructor that successfully instantiated a type, keyed by [KType]. Generic arguments are part of the key,
 *   so `Box<String>` and `Box<Int>` keep independent selections.
 *
 * [instantiate] owns the constructor search. The cached constructor is attempted first and, only when it fails, the
 * remaining constructors are tried in declaration order before the failure summary is thrown. Callers therefore make
 * a single call and never iterate over constructors themselves.
 *
 * Constructor arguments, constructed objects, default-value decisions, property factories, and random constructor
 * failures are never cached and keep their per-resolution behavior.
 *
 * The cache is backed by [ConcurrentHashMap]s and is safe to use from multiple threads, which is required because
 * resolver instances created for the default configuration are shared across top-level `some` calls.
 *
 * Entries live for the process lifetime, so the cache size is bounded by the number of distinct classes and types a
 * process actually resolves.
 */
internal object ClassResolverCache {
    private val logger by logger()
    private val resolvableTypes = ConcurrentHashMap<KType, Boolean>()
    private val constructors = ConcurrentHashMap<KClass<*>, List<KFunction<*>>>()
    private val validConstructors = ConcurrentHashMap<KType, KFunction<*>>()

    /**
     * Returns whether [type] is a constructable class, computing and caching it on first use.
     *
     * A type qualifies when its classifier is a non-abstract [KClass] with at least one constructor and it is not a
     * collection, string, number, boolean, or character type. Those are handled by more specific resolvers with
     * generation rules tailored to each type.
     *
     * @param type Type being checked by the resolver chain.
     * @return The cached resolvability of [type].
     */
    fun isResolvable(type: KType): Boolean {
        return resolvableTypes.computeIfAbsent(type) { computeIsResolvable(it) }
    }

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
     * Instantiates [type] with the first constructor that [attempt] can construct successfully.
     *
     * The cached constructor is attempted first; only when it fails are the remaining constructors tried in
     * declaration order. Every successful attempt updates the cached constructor for [type], so later resolutions
     * reuse it without searching again.
     *
     * [attempt] receives a constructor and returns the constructed instance. Failures are collected and summarized in
     * a [SomeInstantiationException] once every constructor fails. [SomeCircularReferenceException] is re-thrown
     * immediately instead of being absorbed into the summary, so circular-reference diagnostics reach the caller.
     *
     * @param type Class type to instantiate.
     * @param attempt Constructs an instance with the provided constructor, throwing when it is not possible.
     * @return The instance produced by the first constructor that succeeds.
     * @throws SomeInstantiationException when all constructors fail.
     */
    @Suppress("TooGenericExceptionCaught")
    fun instantiate(type: KType, attempt: (KFunction<*>) -> Any?): Any {
        val kClass = type.classifier as KClass<*>
        val failures = mutableListOf<String>()
        val cachedConstructor = validConstructorFor(type)

        if (cachedConstructor != null) {
            val result = attemptConstructor(type, cachedConstructor, attempt, failures, remember = false)
            if (result != null) return result
        }

        for (constructor in constructorsFor(kClass)) {
            if (constructor === cachedConstructor) continue
            val result = attemptConstructor(type, constructor, attempt, failures, remember = true)
            if (result != null) return result
        }

        throw allConstructorsFailed(kClass, failures)
    }

    @Suppress("TooGenericExceptionCaught")
    private fun attemptConstructor(
        type: KType,
        constructor: KFunction<*>,
        attempt: (KFunction<*>) -> Any?,
        failures: MutableList<String>,
        remember: Boolean,
    ): Any? {
        return try {
            val result = requireNotNull(attempt(constructor)) { "Constructor returned null" }
            if (remember) validConstructors[type] = constructor
            result
        } catch (e: SomeCircularReferenceException) {
            throw e
        } catch (e: Exception) {
            logger.d(e) { "Constructor failed for ${type.classifier as KClass<*>}" }
            failures.add(
                "Constructor ${constructor.parameters.map { it.name }}: ${e.message ?: e::class.simpleName}"
            )
            null
        }
    }

    private fun allConstructorsFailed(kClass: KClass<*>, failures: List<String>): SomeInstantiationException {
        logger.w { "All constructors failed for ${kClass.simpleName}" }
        return SomeInstantiationException(kClass, failures)
    }

    private fun computeIsResolvable(type: KType): Boolean {
        val kClass = type.classifier as? KClass<*> ?: return false

        return when {
            constructorsFor(kClass).isEmpty() -> false

            Modifier.isAbstract(kClass.java.modifiers) -> false

            kClass.isSubclassOfCached(List::class) -> false

            kClass.isSubclassOfCached(Set::class) -> false

            kClass.isSubclassOfCached(Map::class) -> false

            kClass.isSubclassOfCached(String::class) -> false

            kClass.isSubclassOfCached(Number::class) -> false

            kClass.isSubclassOfCached(Boolean::class) -> false

            kClass.isSubclassOfCached(Char::class) -> false

            else -> true
        }
    }

    /**
     * Number of types with cached resolvability. Intended for tests.
     */
    internal val resolvableTypeCount: Int
        get() = resolvableTypes.size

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
     * Removes all cached reflection data. Intended for tests.
     */
    internal fun clear() {
        resolvableTypes.clear()
        constructors.clear()
        validConstructors.clear()
    }
}

/**
 * Returns whether this type is a constructable class that [ClassResolver] should handle, reusing
 * [ClassResolverCache] results.
 */
internal val KType.isConstructableClass: Boolean
    get() = ClassResolverCache.isResolvable(this)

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
 * `null` until a constructor succeeds. Generic arguments are part of the lookup key, so each instantiation of a
 * generic class keeps its own entry.
 */
internal val KType.validConstructor: KFunction<*>?
    get() = ClassResolverCache.validConstructorFor(this)

/**
 * Instantiates this type with the first constructor that [attempt] can construct successfully.
 *
 * Delegates to [ClassResolverCache.instantiate], which tries the cached constructor first and falls back to the
 * remaining constructors in declaration order.
 *
 * @param attempt Constructs an instance with the provided constructor, throwing when it is not possible.
 * @return The instance produced by the first constructor that succeeds.
 * @throws SomeInstantiationException when all constructors fail.
 */
internal fun KType.instantiate(attempt: (KFunction<*>) -> Any?): Any {
    return ClassResolverCache.instantiate(this, attempt)
}
