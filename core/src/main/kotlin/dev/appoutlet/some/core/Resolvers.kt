package dev.appoutlet.some.core

import kotlin.reflect.KType

/**
 * Resolves and memoizes the first [Resolver] that supports each requested [KType].
 *
 * An instance owns the ordered resolver list it indexes, so a [ResolverChain] can delegate selection without
 * passing the list around. Create one instance per resolver configuration and share it across every chain built for
 * that configuration; repeated fixture generation then avoids rescanning the list for types already resolved.
 *
 * A `null` entry records that no resolver supports the type; it is distinct from an absent entry. Instances are not
 * thread-safe and should be shared only between chains that run on the same thread. Treat [resolvers] as immutable
 * after construction.
 *
 * @param resolvers Ordered resolver list. The first resolver that supports a type is used.
 */
internal class Resolvers(
    val resolvers: List<Resolver>,
) {
    private val cache = mutableMapOf<KType, Resolver?>()

    /**
     * Returns the cached resolver for [type], scanning [resolvers] on a miss.
     *
     * `null` is cached as a valid result and means "no resolver supports this type". A failed scan is not cached:
     * if [Resolver.canResolve] throws, the exception propagates and the next call scans again.
     *
     * @param type Type whose resolver should be selected.
     * @return The first matching resolver, or `null` when none supports [type].
     */
    @OptIn(ExperimentalStdlibApi::class)
    fun find(type: KType): Resolver? {
        return cache.getOrPutIfMissing(type) { findFromList(type) }
    }

    private fun findFromList(type: KType) = resolvers.find { it.canResolve(type) }
}
