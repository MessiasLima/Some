package dev.appoutlet.some.resolver

import dev.appoutlet.some.config.DefaultValueStrategy
import dev.appoutlet.some.core.FixtureContext
import dev.appoutlet.some.core.Resolver
import dev.appoutlet.some.core.ResolverChain
import dev.appoutlet.some.core.StrategyProvider
import dev.appoutlet.some.core.get
import dev.appoutlet.some.exception.SomeCircularReferenceException
import dev.appoutlet.some.exception.SomeInstantiationException
import kotlin.random.Random
import kotlin.reflect.KClass
import kotlin.reflect.KFunction
import kotlin.reflect.KParameter
import kotlin.reflect.KType
import kotlin.reflect.full.createType
import kotlin.reflect.jvm.isAccessible

/**
 * Resolves constructable Kotlin classes by calling their constructors with generated arguments.
 *
 * This resolver is the fallback for user-defined model types. A type is supported when its classifier is a
 * [KClass] with at least one constructor (primary or secondary), is not abstract, and is not one of the
 * built-in scalar or collection types handled by earlier resolvers in the chain.
 *
 * Reflection work is cached process-wide by [ClassResolverCache]: which types are constructable, the constructors of
 * each class, and the constructor that successfully instantiated each type. [resolve] therefore uses the cached
 * constructor directly instead of iterating over all constructors itself.
 *
 * The first constructor whose arguments can be fully resolved wins and is cached for later resolutions of the same
 * [KType]. Constructors are otherwise tried in declaration order, and if all of them fail a
 * [SomeInstantiationException] is thrown summarizing each failure.
 *
 * [SomeCircularReferenceException] is never caught by this resolver; it always propagates so callers receive
 * accurate circular-reference diagnostics.
 *
 * Constructor parameters are resolved as follows:
 * - If a property-specific factory exists for the parameter name, the factory value is used.
 * - If the parameter is required, its type is resolved through [ResolverChain].
 * - If the parameter has a default value, it is omitted so Kotlin can apply the default during `callBy`.
 *
 * Generic type arguments from the requested [KType] are mapped onto constructor parameter types before delegation,
 * allowing declarations such as `Box<String>` to resolve constructor parameters declared as `T`.
 *
 * @param strategyProvider Provides all registered generation strategies to property factories through [FixtureContext].
 * @param propertyFactories Per-property factories keyed by owning class and constructor parameter name.
 * @param random Random source exposed to property factories through [FixtureContext].
 */
internal class ClassResolver(
    private val strategyProvider: StrategyProvider,
    private val propertyFactories: Map<Pair<KClass<*>, String>, FixtureContext.() -> Any?> = emptyMap(),
    private val random: Random = Random.Default,
) : Resolver {
    private val defaultValueStrategy = strategyProvider.get<DefaultValueStrategy>() ?: DefaultValueStrategy.default

    /**
     * Returns whether [type] can be instantiated by this resolver.
     *
     * The result depends only on the type, so it is cached process-wide by [ClassResolverCache]. A type qualifies
     * when its classifier is a non-abstract [KClass] with at least one constructor and it is not a collection,
     * string, numeric, boolean, or character type, which are handled by more specific resolvers with generation rules
     * tailored to each type.
     *
     * @param type Type being checked by the resolver chain.
     * @return `true` when [type] is a constructable class that should be handled as a model object.
     */
    override fun canResolve(type: KType): Boolean = type.isConstructableClass

    /**
     * Creates an instance of [type] using the constructor cached for it.
     *
     * [ClassResolverCache] tries the cached constructor first and only searches the remaining constructors when it
     * fails, so this resolver never iterates over constructors itself.
     *
     * Property factories take precedence over generated values and receive a [FixtureContext] containing the current
     * random source, resolution stack, and configured generation strategies. Required parameters without custom
     * property factories are delegated back to [chain], while optional parameters are left out of the argument map so
     * their Kotlin default values are preserved.
     *
     * [SomeCircularReferenceException] is re-thrown immediately and is never absorbed into the failure summary,
     * ensuring that circular-reference diagnostics propagate to the caller.
     *
     * @param type Class type to instantiate.
     * @param chain Resolver chain used to generate required constructor parameter values.
     * @return A new instance of [type].
     * @throws SomeInstantiationException when all constructors fail to instantiate [type].
     */
    override fun resolve(type: KType, chain: ResolverChain): Any {
        val kClass = type.classifier as KClass<*>

        return type.instantiate { constructor ->
            constructor.isAccessible = true
            tryConstructor(constructor, kClass, type, chain)
        }
    }

    private fun tryConstructor(
        constructor: KFunction<*>,
        kClass: KClass<*>,
        type: KType,
        chain: ResolverChain,
    ): Any? {
        val args = constructor.parameters.mapNotNull { param ->
            val propertyFactory = propertyFactories[kClass to param.name]
            val shouldGenerate = when {
                !param.isOptional -> true
                defaultValueStrategy == DefaultValueStrategy.Generate -> true
                defaultValueStrategy is DefaultValueStrategy.Random ->
                    random.nextFloat() < defaultValueStrategy.probability
                else -> false
            }

            when {
                propertyFactory != null -> resolveByPropertyFactory(chain, param, propertyFactory)
                shouldGenerate -> resolveByResolvers(kClass, type, param, chain)
                else -> null
            }
        }.toMap()

        return constructor.callBy(args)
    }

    private fun resolveByResolvers(
        kClass: KClass<*>,
        type: KType,
        param: KParameter,
        chain: ResolverChain
    ): Pair<KParameter, Any?> {
        val typeArgMap = buildTypeArgMap(kClass, type)
        val paramType = param.type
        val resolvedType = typeArgMap[paramType.toString()] ?: paramType
        return param to chain.resolve(resolvedType)
    }

    private fun resolveByPropertyFactory(
        chain: ResolverChain,
        param: KParameter,
        propertyFactory: FixtureContext.() -> Any?
    ): Pair<KParameter, Any?> {
        val context = FixtureContext(
            random = random,
            resolutionStack = chain.stack.toList(),
            strategyProvider = strategyProvider,
        )

        return param to propertyFactory(context)
    }

    /**
     * Builds a mapping from class type parameter names to the concrete type arguments requested by [type].
     *
     * The map is keyed by parameter name because constructor parameter types for generic classes are represented as
     * type variables such as `T`. Star projections or missing projection types fall back to the type parameter's own
     * upper-bound-backed type so resolution can continue with the most specific information available.
     *
     * @param kClass Class declaring the type parameters.
     * @param type Requested type, potentially containing concrete generic arguments.
     * @return Mapping from type parameter name to concrete [KType].
     */
    private fun buildTypeArgMap(kClass: KClass<*>, type: KType): Map<String, KType> {
        return kClass.typeParameters
            .zip(type.arguments)
            .associate { (param, projection) ->
                param.name to (projection.type ?: param.createType(emptyList(), false))
            }
    }
}
