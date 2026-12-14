package dev.appoutlet.some.core

import kotlin.random.Random

/**
 * Service-provider interface for contributing [Resolver]s to the fixture generation chain.
 *
 * Implementations are discovered at runtime via [java.util.ServiceLoader]. Third-party libraries
 * can ship their own provider to extend `Some` without requiring users to write configuration.
 *
 * Contributed resolvers are inserted between the built-in nullable resolver and the remaining built-in resolvers,
 * giving them priority over built-in type handling while still allowing user-registered type factories to take
 * precedence.
 *
 * Providers are discovered once per process and the same instances are reused for every configuration built
 * afterwards, including concurrent builds. Implementations must therefore be stateless or thread-safe, and
 * [createResolvers] may be invoked more than once.
 *
 * Only the provider must be public, because [java.util.ServiceLoader] instantiates it. The resolvers it returns can
 * be `internal`. Use [strategyProviderOf] to call [createResolvers] from a unit test.
 */
interface ResolverProvider {
    /**
     * Creates resolvers to be contributed to the fixture generation chain.
     *
     * @param strategyProvider Provider of all configured generation strategies.
     * @param random Shared random source.
     * @return Ordered list of resolvers contributed by this provider.
     */
    fun createResolvers(
        strategyProvider: StrategyProvider,
        random: Random,
    ): List<Resolver>
}
