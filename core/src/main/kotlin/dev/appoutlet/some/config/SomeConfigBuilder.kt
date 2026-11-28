package dev.appoutlet.some.config

import dev.appoutlet.some.core.FixtureContext
import kotlin.reflect.KClass
import kotlin.reflect.KProperty1
import kotlin.reflect.KType
import kotlin.reflect.full.instanceParameter
import kotlin.reflect.typeOf

/**
 * Mutable builder for creating immutable [SomeConfig] instances.
 *
 * Used as the receiver in DSL-style configuration lambdas such as [dev.appoutlet.some.someSetup]
 * and [dev.appoutlet.some.some] overrides. After configuration, call [build] to produce
 * an immutable [SomeConfig].
 *
 * ## Strategy registration
 *
 * Override built-in strategies or register custom ones using the [strategy] method:
 *
 * ```kotlin
 * someSetup {
 *     strategy(NullableStrategy.NeverNull)
 *     strategy(StringStrategy.Uuid)
 *     strategy(CollectionStrategy(5..10))
 *     strategy(FloatStrategy(0.0f..10.0f))
 * }
 * ```
 *
 * ## Factory registration
 *
 * Override type resolution with [factory]:
 *
 * ```kotlin
 * someSetup {
 *     factory(String::class) { "fixed-value" }
 *     factory<List<Int>> { listOf(1, 2, 3) }
 * }
 * ```
 *
 * A class factory registered with a [KClass] applies to every generic instantiation and nullable variant of that
 * class. An exact type factory registered with a [KType] applies only to the requested type, and takes precedence
 * over a class factory for the same classifier.
 */
class SomeConfigBuilder {
    private val _strategies: MutableMap<KClass<out Strategy>, Strategy> = mutableMapOf()

    /**
     * Seed for reproducible random generation.
     * If null, uses [kotlin.random.Random.Default].
     */
    var seed: Long? = null

    private val _typeFactories = mutableMapOf<KClass<*>, FixtureContext.() -> Any?>()
    private val _exactTypeFactories = mutableMapOf<KType, FixtureContext.() -> Any?>()
    private val _propertyFactories = mutableMapOf<Pair<KClass<*>, String>, FixtureContext.() -> Any?>()

    /**
     * Registers a strategy for fixture generation.
     *
     * The strategy replaces any previous strategy registered under the same base type.
     * When no strategy is explicitly registered, each resolver falls back to its own
     * sensible default (e.g. [NullableStrategy.NullOnCircularReference],
     * [StringStrategy.Random], [CollectionStrategy] with a range of 1..5).
     *
     * @param strategy The strategy instance to register.
     */
    infix fun strategy(strategy: Strategy) {
        _strategies[strategy.key] = strategy
    }

    /**
     * Registers a custom type factory function for type [T].
     *
     * Custom type factories take priority over built-in resolvers.
     *
     * @param T The type this type factory produces.
     * @param kClass The [KClass] of the type to override.
     * @param typeFactory Lambda receiving a [FixtureContext] and returning a value of type [T].
     */
    fun <T : Any> factory(kClass: KClass<T>, typeFactory: FixtureContext.() -> T) {
        _typeFactories[kClass] = typeFactory
    }

    /**
     * Registers an exact type factory for the reified type [T].
     *
     * The factory is registered against `typeOf<T>()`, so generic arguments and nullability are part of the match.
     * A factory registered for `List<Number>` does not apply to `List<String>`; it does apply to `List<Number>?` when
     * the nullable request resolves to a non-null value. Exact type factories take precedence over class factories
     * registered with [factory].
     *
     * Registering a nullable type, such as `factory<List<Int>?>`, bypasses [NullableStrategy] for that type: the
     * factory result is returned even when the strategy would choose `null`. Register the non-null type instead when
     * the strategy should still decide whether a value is generated.
     *
     * @param T The exact type this factory produces.
     * @param typeFactory Lambda receiving a [FixtureContext] and returning a value of type [T].
     */
    inline fun <reified T> factory(noinline typeFactory: FixtureContext.() -> T) {
        factory(typeOf<T>(), typeFactory)
    }

    /**
     * Registers an exact type factory for the complete [KType].
     *
     * Matching is exact: the key must be equal to the requested type, including generic arguments, projections, and
     * nullability. Prefer `typeOf<T>()` when building keys; hand-built types must use the same projections as the
     * request to match.
     *
     * A nullable key bypasses [NullableStrategy] for that type. The value returned by the factory is not validated
     * against [kType] at runtime, so returning `null` is only meaningful for a nullable key.
     *
     * @param kType The exact type to override, including generic arguments and nullability.
     * @param typeFactory Lambda receiving a [FixtureContext] and returning a value assignable to [kType].
     */
    fun <T> factory(kType: KType, typeFactory: FixtureContext.() -> T) {
        @Suppress("UNCHECKED_CAST")
        _exactTypeFactories[kType] = typeFactory as FixtureContext.() -> Any?
    }

    /**
     * Registers a custom property factory function for a specific property of class [T].
     *
     * @param T The class containing the property.
     * @param V The type of the property.
     * @param property The [KProperty1] representing the property to override.
     * @param factory Lambda receiving a [FixtureContext] and returning a value of type [V].
     */
    fun <T : Any, V> property(property: KProperty1<T, V>, factory: FixtureContext.() -> V) {
        val kClass = property.instanceParameter?.type?.classifier as? KClass<*>
            ?: error("Could not determine class for property ${property.name}")
        _propertyFactories[kClass to property.name] = factory
    }

    /**
     * Populates the builder's strategy map with entries from an existing map.
     *
     * Used internally by [SomeConfig.toBuilder] to transfer strategy registrations.
     *
     * @param strategies Map of strategy registrations to copy into this builder.
     */
    internal fun populateStrategies(strategies: Map<KClass<out Strategy>, Strategy>) {
        _strategies.putAll(strategies)
    }

    /**
     * Populates the builder's class factory map with entries from an existing map.
     *
     * Used internally by [SomeConfig.toBuilder] to transfer class factory registrations.
     *
     * @param typeFactories Map of class factory registrations to copy into this builder.
     */
    internal fun populateTypeFactories(typeFactories: Map<KClass<*>, FixtureContext.() -> Any?>) {
        _typeFactories.putAll(typeFactories)
    }

    /**
     * Populates the builder's exact type factory map with entries from an existing map.
     *
     * Used internally by [SomeConfig.toBuilder] to transfer exact type factory registrations.
     *
     * @param exactTypeFactories Map of exact type factory registrations to copy into this builder.
     */
    internal fun populateExactTypeFactories(exactTypeFactories: Map<KType, FixtureContext.() -> Any?>) {
        _exactTypeFactories.putAll(exactTypeFactories)
    }

    /**
     * Populates the builder's property factory map with entries from an existing map.
     *
     * Used internally by [SomeConfig.toBuilder] to transfer property factory registrations.
     *
     * @param propertyFactories Map of property factory registrations to copy into this builder.
     */
    internal fun populatePropertyFactories(
        propertyFactories: Map<Pair<KClass<*>, String>, FixtureContext.() -> Any?>
    ) {
        _propertyFactories.putAll(propertyFactories)
    }

    /**
     * Builds an immutable [SomeConfig] from the current state of this builder.
     *
     * Strategies registered via [strategy] override the built-in defaults. Type and property
     * factories are copied as immutable maps.
     *
     * @return A new [SomeConfig] instance with the configured values.
     */
    fun build(): SomeConfig = SomeConfig(
        strategies = _strategies.toMap(),
        seed = seed,
        typeFactories = _typeFactories.toMap(),
        propertyFactories = _propertyFactories.toMap(),
        exactTypeFactories = _exactTypeFactories.toMap()
    )
}

fun buildSomeConfig(config: SomeConfigBuilder.() -> Unit = {}): SomeConfig =
    SomeConfigBuilder().apply(config).build()
