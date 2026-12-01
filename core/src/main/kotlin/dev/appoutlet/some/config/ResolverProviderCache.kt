package dev.appoutlet.some.config

import dev.appoutlet.some.core.ResolverProvider
import dev.appoutlet.some.core.StrategyProvider
import dev.appoutlet.some.logging.logger
import java.util.ServiceLoader
import kotlin.random.Random

/**
 * Process-wide cache for [ResolverProvider]s discovered via [ServiceLoader].
 *
 * The set of providers is a property of the classpath, so it cannot change while the process runs: discovery only
 * needs to happen once. Caching here keeps every new [SomeConfig] -- created for each `someSetup { ... }` call or
 * per-call configuration override -- from rescanning `META-INF/services` and reinstantiating providers.
 *
 * Only the provider instances are cached. Resolvers returned by [ResolverProvider.createResolvers] are created on
 * every [SomeConfig.buildResolvers] call because they bind to the [StrategyProvider] and [Random] supplied at build
 * time.
 *
 * Discovery is guarded so concurrent builds instantiate each provider once. Cached providers are shared for the
 * rest of the process, so implementations must be stateless or thread-safe.
 */
internal object ResolverProviderCache {
    private val lock = Any()
    private val logger by logger()

    @Volatile
    private var cachedProviders: List<ResolverProvider>? = null

    /**
     * Providers discovered on first access, in [ServiceLoader] order.
     *
     * The list is computed once and reused. A provider that fails to load is skipped, and total discovery failure
     * yields an empty list so the library always falls back to the built-in resolver chain.
     */
    val providers: List<ResolverProvider>
        get() {
            cachedProviders?.let { return it }

            return synchronized(lock) {
                cachedProviders ?: discover().also { cachedProviders = it }
            }
        }

    /**
     * Clears the cached providers so the next access rediscovers them.
     *
     * Exposed for tests that need to observe a cold cache; production code never calls it.
     */
    fun reset() {
        synchronized(lock) {
            cachedProviders = null
        }
    }

    /**
     * Discovers [ResolverProvider]s from third-party libraries via [ServiceLoader].
     *
     * A provider that fails during loading is skipped so the remaining providers still load. Total discovery
     * failure is swallowed and returns an empty list so the library always falls back to the built-in resolver
     * chain.
     *
     * @return Discovered providers in [ServiceLoader] order.
     */
    @Suppress("TooGenericExceptionCaught")
    private fun discover(): List<ResolverProvider> {
        val providers = mutableListOf<ResolverProvider>()

        try {
            val loader = ServiceLoader.load(ResolverProvider::class.java)
            val iterator = loader.iterator()

            while (iterator.hasNext()) {
                try {
                    providers.add(iterator.next())
                } catch (e: Throwable) {
                    logger.w(e) { "Failed to load a TypeResolverProvider implementation" }
                }
            }
        } catch (e: Throwable) {
            logger.w(e) { "Failed to discover resolver providers" }
            return emptyList()
        }

        return providers
    }
}
