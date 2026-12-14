package dev.appoutlet.some.resolver

import dev.appoutlet.some.core.FixtureContext
import dev.appoutlet.some.core.Resolver
import dev.appoutlet.some.core.ResolverChain
import dev.appoutlet.some.core.StrategyProvider
import kotlin.random.Random
import kotlin.reflect.KClass
import kotlin.reflect.KType

/**
 * Resolves types that have user-registered type factories.
 *
 * This resolver is intentionally first in the default resolver chain so explicit user configuration takes precedence
 * over every built-in resolver. Type factories are keyed by the complete [KType], so a factory can target one generic
 * instantiation or a whole class. A class-wide factory is registered with star projections (`MyType<*>`), which is
 * what `SomeConfigBuilder.factory(MyType::class)` produces.
 *
 * Matching precedence is:
 * 1. An exact [KType] match in [typeFactories].
 * 2. For a nullable request, the same type with only its outer nullability removed.
 * 3. A class-wide factory whose arguments are all star projections, matched by classifier.
 *
 * When resolved, the matching factory is invoked directly and no further resolver delegation happens for that type.
 * Type factories receive a [FixtureContext] containing the active random source, resolution stack, and strategy
 * provider. This lets user code produce values that still respect the current fixture configuration.
 *
 * @param strategyProvider Provides all registered generation strategies to type factories through [FixtureContext].
 * @param typeFactories Map of complete types to user-provided type factory functions.
 * @param random Random source exposed to type factories through [FixtureContext].
 */
internal class CustomFactoryResolver(
    private val strategyProvider: StrategyProvider,
    private val typeFactories: Map<KType, FixtureContext.() -> Any?>,
    private val random: Random,
) : Resolver {
    /**
     * Class-wide factories derived from [typeFactories].
     *
     * A key made only of star projections describes the whole class, so it applies to every instantiation. The index
     * is derived once per resolver instance instead of scanning the map on every lookup.
     */
    private val classFactories: Map<KClass<*>, FixtureContext.() -> Any?> by lazy {
        typeFactories.entries
            .filter { (key, _) -> key.isClassWide() }
            .mapNotNull { (key, typeFactory) -> (key.classifier as? KClass<*>)?.let { it to typeFactory } }
            .toMap()
    }

    /**
     * Returns whether [type] has a registered type factory.
     *
     * A complete [KType] match is checked first. A nullable request also falls back to the same type without its
     * outer nullability, which lets a factory for `List<Number>` apply to `List<Number>?`. Finally, a class-wide
     * registration such as `List<*>` is matched by classifier.
     *
     * @param type Type being checked by the resolver chain.
     * @return `true` when an exact type, non-null fallback, or class-wide factory matches [type].
     */
    override fun canResolve(type: KType): Boolean = findFactory(type) != null

    /**
     * Invokes the registered type factory for [type].
     *
     * The generated [FixtureContext] uses an immutable snapshot of [chain]'s current resolution stack so type factories
     * can inspect the active resolution path without mutating resolver state.
     *
     * @param type Type to resolve.
     * @param chain Resolver chain providing the current resolution stack.
     * @return The value produced by the registered type factory, or `null` if no type factory is found.
     */
    override fun resolve(type: KType, chain: ResolverChain): Any? {
        val typeFactory = findFactory(type) ?: return null

        val context = FixtureContext(
            random = random,
            resolutionStack = chain.stack.toList(),
            strategyProvider = strategyProvider,
        )

        return typeFactory.invoke(context)
    }

    /**
     * Finds the factory that applies to [type] using the documented precedence.
     */
    private fun findFactory(type: KType): (FixtureContext.() -> Any?)? {
        val match = typeFactories[type]
            ?: if (type.isMarkedNullable) typeFactories[NonNullTypeCache.nonNullTypeFor(type)] else null

        return match ?: classFactories[type.classifier as? KClass<*>]
    }

    /**
     * Returns whether this type describes a whole class: non-null and made only of star projections.
     *
     * A class without type parameters also qualifies because its argument list is empty.
     */
    private fun KType.isClassWide(): Boolean = !isMarkedNullable && arguments.all { it.type == null }
}
