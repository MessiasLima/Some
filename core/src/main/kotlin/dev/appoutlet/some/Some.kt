package dev.appoutlet.some

import dev.appoutlet.some.config.NullableStrategy
import dev.appoutlet.some.config.SomeConfig
import dev.appoutlet.some.config.SomeConfigBuilder
import dev.appoutlet.some.config.buildSomeConfig
import dev.appoutlet.some.core.Resolver
import dev.appoutlet.some.core.ResolverChain
import dev.appoutlet.some.core.Resolvers
import kotlin.random.Random
import kotlin.reflect.KType
import kotlin.reflect.typeOf

/**
 * Fixture generator configured with a resolver chain and shared random source.
 *
 * Instances are created by [someSetup] and can be reused to generate multiple values with the same configuration.
 * Reusing one instance also reuses its resolver set, so repeated generation does not rescan the resolver list
 * for types that were already resolved.
 *
 * Instances are not thread-safe: they share a [Random] and a resolver set. Use one instance per thread for
 * parallel generation.
 *
 * @param resolvers Resolver set used to generate values.
 * @param random Random source shared by resolvers created for this instance.
 * @property config Configuration used by this generator. Derive a variant with [SomeConfig.toBuilder].
 */
class Some internal constructor(
    internal val resolvers: Resolvers,
    internal val random: Random,
    val config: SomeConfig,
) {
    /**
     * Creates a generator backed by a resolver set local to this instance.
     *
     * @param resolvers Ordered resolver list used to generate values.
     * @param random Random source shared by resolvers created for this instance.
     * @param config Configuration used by this generator.
     */
    internal constructor(
        resolvers: List<Resolver>,
        random: Random,
        config: SomeConfig,
    ) : this(Resolvers(resolvers), random, config)

    /**
     * Generates a fixture value of type [T] using this instance's configuration.
     *
     * @param T Type to generate.
     * @return Generated value of type [T].
     */
    @Suppress("MemberNameEqualsClassName")
    inline fun <reified T> some(): T = resolve(typeOf<T>()) as T

    /**
     * Generates a fixture value of type [T].
     *
     * Enables concise usage such as `some<User>()` when `some` is a [Some] instance.
     *
     * @param T Type to generate.
     * @return Generated value of type [T].
     */
    inline operator fun <reified T> invoke(): T = some()

    /**
     * Generates a fixture value of type [T] with per-call configuration overrides.
     *
     * Overrides are applied to a copy of this instance's configuration and do not mutate the original [Some].
     * The resulting generator has its own resolver set because it uses a freshly built resolver list.
     *
     * @param T Type to generate.
     * @param config Configuration overrides for this call.
     * @return Generated value of type [T].
     */
    inline operator fun <reified T> invoke(noinline config: SomeConfigBuilder.() -> Unit = {}): T =
        resolveWithOverrides(typeOf<T>(), config) as T

    /**
     * Resolves [type] with this instance's resolver set and configuration.
     *
     * Exposed for the public inline [some] so it can reach the resolver set without widening the public API.
     *
     * @param type Type to generate.
     * @return A generated value of [type].
     */
    @PublishedApi
    internal fun resolve(type: KType): Any? =
        ResolverChain(resolvers, config[NullableStrategy::class]).resolve(type)

    /**
     * Resolves [type] with this instance's configuration plus [overrides], sharing this instance's [random].
     *
     * Exposed for the public inline [invoke] so it can build resolvers without widening the public API.
     *
     * @param type Type to generate.
     * @param overrides Configuration overrides applied to a copy of [config].
     * @return A generated value of [type].
     */
    @PublishedApi
    internal fun resolveWithOverrides(type: KType, overrides: SomeConfigBuilder.() -> Unit): Any? {
        val aggregatedConfig = config.toBuilder().apply(overrides).build()
        return Some(aggregatedConfig.buildResolvers(random), random, aggregatedConfig).resolve(type)
    }
}

/**
 * Creates a reusable [Some] generator.
 *
 * Use this when multiple fixtures should share the same configuration, random source, and resolver set.
 *
 * @param config Configuration applied to the created generator.
 * @return A configured [Some] instance.
 */
fun someSetup(config: SomeConfigBuilder.() -> Unit = {}): Some {
    val someConfig = buildSomeConfig(config)
    val random = someConfig.buildRandom()
    return Some(Resolvers(someConfig.buildResolvers(random)), random, someConfig)
}

/**
 * Lazily-created default configuration used by top-level [some].
 */
private val defaultConfig: SomeConfig by lazy { SomeConfig() }

/**
 * Resolver set shared by all top-level [some] calls.
 *
 * The default configuration is immutable and unique, so the resolver set can live for the process lifetime.
 */
private val defaultResolvers: Resolvers by lazy { Resolvers(defaultConfig.buildResolvers()) }

/**
 * Resolves [type] with the default configuration, reusing the shared default resolver set.
 *
 * Exposed for the public inline [some] so it can reach the resolver set without widening the public API.
 *
 * @param type Type to generate.
 * @return A generated value of [type].
 */
@PublishedApi
internal fun someDefault(type: KType): Any? =
    ResolverChain(defaultResolvers, defaultConfig[NullableStrategy::class]).resolve(type)

/**
 * Generates a fixture value using the default configuration.
 *
 * @param T Type to generate.
 * @return Generated value of type [T].
 */
inline fun <reified T> some(): T = someDefault(typeOf<T>()) as T

/**
 * Generates a fixture value using one-off configuration overrides.
 *
 * @param T Type to generate.
 * @param config Configuration applied only to this generation call.
 * @return Generated value of type [T].
 */
inline fun <reified T> some(noinline config: SomeConfigBuilder.() -> Unit = {}): T {
    val someSetup = someSetup(config)
    return someSetup.some<T>()
}
