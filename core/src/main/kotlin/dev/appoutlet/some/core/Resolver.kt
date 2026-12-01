package dev.appoutlet.some.core

import kotlin.reflect.KType

/**
 * Resolves a requested [KType] into a generated value.
 */
interface Resolver {
    /**
     * Returns whether this resolver can generate a value for [type].
     *
     * Implementations must be deterministic for a fixed resolver configuration: the result is cached per
     * [KType], so this method may be called only once per type and configuration.
     *
     * @param type Type being checked by the resolver chain.
     * @return `true` when this resolver can generate a value for [type].
     */
    fun canResolve(type: KType): Boolean

    /**
     * Generates a value for [type], delegating to [chain] for nested types when needed.
     */
    fun resolve(type: KType, chain: ResolverChain): Any?
}
