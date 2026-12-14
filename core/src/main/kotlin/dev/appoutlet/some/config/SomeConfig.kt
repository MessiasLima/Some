package dev.appoutlet.some.config

import dev.appoutlet.some.core.FixtureContext
import dev.appoutlet.some.core.Resolver
import dev.appoutlet.some.core.StrategyProvider
import dev.appoutlet.some.logging.logger
import dev.appoutlet.some.resolver.ArrayResolver
import dev.appoutlet.some.resolver.BigDecimalResolver
import dev.appoutlet.some.resolver.BigIntegerResolver
import dev.appoutlet.some.resolver.BooleanResolver
import dev.appoutlet.some.resolver.ByteResolver
import dev.appoutlet.some.resolver.CharResolver
import dev.appoutlet.some.resolver.ClassResolver
import dev.appoutlet.some.resolver.CustomFactoryResolver
import dev.appoutlet.some.resolver.DateResolver
import dev.appoutlet.some.resolver.DoubleResolver
import dev.appoutlet.some.resolver.EnumResolver
import dev.appoutlet.some.resolver.FloatResolver
import dev.appoutlet.some.resolver.IntResolver
import dev.appoutlet.some.resolver.JavaDurationResolver
import dev.appoutlet.some.resolver.JavaInstantResolver
import dev.appoutlet.some.resolver.JavaUriResolver
import dev.appoutlet.some.resolver.JavaUrlResolver
import dev.appoutlet.some.resolver.JavaUuidResolver
import dev.appoutlet.some.resolver.JavaZonedDateTimeResolver
import dev.appoutlet.some.resolver.KotlinDurationResolver
import dev.appoutlet.some.resolver.KotlinInstantResolver
import dev.appoutlet.some.resolver.KotlinUuidResolver
import dev.appoutlet.some.resolver.ListResolver
import dev.appoutlet.some.resolver.LocalDateResolver
import dev.appoutlet.some.resolver.LocalDateTimeResolver
import dev.appoutlet.some.resolver.LongResolver
import dev.appoutlet.some.resolver.MapResolver
import dev.appoutlet.some.resolver.NullableResolver
import dev.appoutlet.some.resolver.NumberResolver
import dev.appoutlet.some.resolver.ObjectResolver
import dev.appoutlet.some.resolver.OptionalResolver
import dev.appoutlet.some.resolver.SealedClassResolver
import dev.appoutlet.some.resolver.SetResolver
import dev.appoutlet.some.resolver.ShortResolver
import dev.appoutlet.some.resolver.StringResolver
import dev.appoutlet.some.resolver.SubtypeResolver
import dev.appoutlet.some.resolver.ThrowableResolver
import dev.appoutlet.some.resolver.ValueClassResolver
import dev.appoutlet.some.resolver.ZoneIdResolver
import dev.appoutlet.some.resolver.ZoneOffsetResolver
import kotlin.random.Random
import kotlin.reflect.KClass
import kotlin.reflect.KType

/**
 * Immutable configuration for fixture generation behavior.
 *
 * Use [SomeConfigBuilder] through `someSetup { ... }` or `some<T> { ... }` to configure.
 * Direct construction is useful for tests that need to explicitly assemble configurations.
 * Use [toBuilder] to derive a mutable copy of this configuration.
 *
 * @param strategies Map of registered strategy instances.
 * @param seed Seed for reproducible random generation, for the same Some version and the same code. When `null`,
 * [Random.Default] is used.
 * @param typeFactories Type factories keyed by the complete [KType]. Class-wide factories are stored with star
 * projections (`MyType<*>`), so they keep applying to every generic instantiation and nullable variant of the class.
 * @param propertyFactories Custom property factories keyed by class and property name.
 * @param subTypes Mapping from a supertype to the concrete subtype that should be generated for it.
 */
data class SomeConfig(
    val strategies: Map<KClass<out Strategy>, Strategy> = emptyMap(),
    val seed: Long? = null,
    val typeFactories: Map<KType, FixtureContext.() -> Any?> = emptyMap(),
    val propertyFactories: Map<Pair<KClass<*>, String>, FixtureContext.() -> Any?> = emptyMap(),
    val subTypes: Map<KClass<*>, KClass<*>> = emptyMap(),
) : StrategyProvider {
    private val strategyProvider: StrategyProvider = DefaultStrategyProvider(strategies)
    private val logger by logger()

    /**
     * Returns the strategy registered for [key].
     *
     * @param key The [KClass] of the strategy to retrieve (e.g. [NullableStrategy::class]).
     * @return The registered strategy instance.
     * @throws NoSuchElementException when no strategy is registered for [key].
     */
    override fun <T : Strategy> get(key: KClass<T>): T? = strategyProvider[key]

    /**
     * Creates a [SomeConfigBuilder] pre-populated with this configuration's values.
     *
     * The returned builder receives copies of the strategy, factory, and property maps,
     * so changing it does not mutate this immutable configuration.
     *
     * @return A [SomeConfigBuilder] containing this configuration's current state.
     */
    fun toBuilder(): SomeConfigBuilder = SomeConfigBuilder().apply {
        populateStrategies(this@SomeConfig.strategies)
        seed = this@SomeConfig.seed
        populateTypeFactories(this@SomeConfig.typeFactories)
        populatePropertyFactories(this@SomeConfig.propertyFactories)
        populateSubTypes(this@SomeConfig.subTypes)
    }

    /**
     * Creates the resolver chain used to generate fixture values.
     *
     * Resolver order defines precedence: the first resolver that supports a type is used.
     *
     * 1. [CustomFactoryResolver] is first so explicit user factories override everything.
     * 2. [NullableResolver] handles nullable wrappers before any concrete type resolver.
     * 3. Third-party resolvers discovered via [java.util.ServiceLoader] come next, allowing external libraries to
     *    override built-in behavior for basic types.
     * 4. Built-in resolvers handle remaining standard types. [SubtypeResolver] comes first among them so configured
     *    mappings take precedence over random sealed selection.
     * 5. [ClassResolver] is last because it is the fallback for constructable model classes and is also where
     *    property factories are applied.
     *
     * Resolvers that need strategies receive a [StrategyProvider]; the rest receive only the shared [Random] source.
     * This keeps resolver construction free of strategy-specific knowledge.
     *
     * @param random Random source shared by resolvers that generate randomized values.
     * @return The ordered [Resolver] list for this configuration.
     */
    internal fun buildResolvers(random: Random = buildRandom()): List<Resolver> {
        val builtInResolvers = listOf(
            SubtypeResolver(subTypes),
            ObjectResolver(),
            EnumResolver(random),
            ZoneIdResolver(random),
            ZoneOffsetResolver(random),
            SealedClassResolver(random),
            ValueClassResolver(),
            ThrowableResolver(strategyProvider, random),
            StringResolver(strategyProvider, random),
            IntResolver(random),
            LongResolver(random),
            DoubleResolver(random),
            FloatResolver(strategyProvider, random),
            BooleanResolver(random),
            CharResolver(random),
            ByteResolver(random),
            ShortResolver(random),
            NumberResolver(random),
            KotlinUuidResolver(),
            KotlinInstantResolver(strategyProvider, random),
            KotlinDurationResolver(random),
            JavaUuidResolver(),
            JavaInstantResolver(strategyProvider, random),
            JavaDurationResolver(random),
            JavaZonedDateTimeResolver(strategyProvider, random),
            JavaUrlResolver(strategyProvider, random),
            JavaUriResolver(strategyProvider, random),
            OptionalResolver(strategyProvider, random),
            BigDecimalResolver(random),
            BigIntegerResolver(random),
            LocalDateResolver(strategyProvider, random),
            LocalDateTimeResolver(strategyProvider, random),
            DateResolver(strategyProvider, random),
            ListResolver(strategyProvider, random),
            SetResolver(strategyProvider, random),
            MapResolver(strategyProvider, random),
            ArrayResolver(strategyProvider, random),
        )

        val discoveredResolvers = createDiscoveredResolvers(strategyProvider, random)

        return listOf(
            CustomFactoryResolver(strategyProvider, typeFactories, random),
            NullableResolver(strategyProvider, random),
        ) + discoveredResolvers + builtInResolvers + ClassResolver(strategyProvider, propertyFactories, random)
    }

    /**
     * Creates resolvers from the process-wide provider cache in [ResolverProviderCache].
     *
     * Providers are discovered once per process, but their `createResolvers` method is invoked on every call so
     * resolvers receive the current [strategyProvider] and [random].
     *
     * @param strategyProvider Provider of all configured generation strategies.
     * @param random Random source shared by discovered resolvers.
     * @return Ordered list of resolvers contributed by the cached providers.
     */
    @Suppress("TooGenericExceptionCaught")
    private fun createDiscoveredResolvers(
        strategyProvider: StrategyProvider,
        random: Random,
    ): List<Resolver> {
        return ResolverProviderCache.providers.flatMap { provider ->
            try {
                provider.createResolvers(strategyProvider, random)
            } catch (e: Throwable) {
                logger.w(e) { "Failed to instantiate resolver provider: ${provider::class.simpleName}" }
                emptyList()
            }
        }
    }

    /**
     * Creates a [Random] instance for this configuration.
     *
     * A configured [seed] makes fixture generation reproducible for all resolvers sharing the returned random source.
     * Without a seed, the non-deterministic [Random.Default] source is used.
     *
     * @return [Random] seeded with [seed] if set, or [Random.Default] otherwise.
     */
    internal fun buildRandom(): Random = seed?.let { Random(it) } ?: Random.Default
}
