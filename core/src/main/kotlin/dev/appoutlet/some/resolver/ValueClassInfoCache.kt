package dev.appoutlet.some.resolver

import java.util.concurrent.ConcurrentHashMap
import kotlin.reflect.KClass
import kotlin.reflect.KFunction
import kotlin.reflect.KType
import kotlin.reflect.full.primaryConstructor

/**
 * Process-wide cache for value class constructor information.
 *
 * Value class constructors and parameter types are fixed after class loading, so the information for a given value
 * class never changes. Memoizing it avoids repeating the primary constructor lookup and parameter reflection on every
 * resolution.
 *
 * The cache is backed by a [ConcurrentHashMap] and is safe to use from multiple threads.
 */
internal object ValueClassInfoCache {
    private val cache = ConcurrentHashMap<KClass<*>, ValueClassInfo>()

    /**
     * Returns the constructor information for [kClass], computing and caching it on first use.
     *
     * @param kClass Value class whose constructor information should be returned.
     * @return The cached constructor information.
     */
    fun infoFor(kClass: KClass<*>): ValueClassInfo {
        return cache.computeIfAbsent(kClass) { valueClass ->
            createValueClassInfo(valueClass)
        }
    }

    /**
     * Number of value classes with cached constructor information. Intended for tests.
     */
    internal val size: Int
        get() = cache.size

    /**
     * Removes all cached constructor information. Intended for tests.
     */
    internal fun clear() {
        cache.clear()
    }

    private fun createValueClassInfo(kClass: KClass<*>): ValueClassInfo {
        val constructor = kClass.primaryConstructor
            ?: error("Value class ${kClass.simpleName} has no primary constructor")

        val parameter = constructor.parameters.firstOrNull()
            ?: error("Value class ${kClass.simpleName} has no constructor parameters")

        return ValueClassInfo(constructor, parameter.type)
    }

    internal data class ValueClassInfo(
        val constructor: KFunction<*>,
        val parameterType: KType,
    )
}
