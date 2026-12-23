package dev.appoutlet.some.resolver

import dev.appoutlet.some.config.CollectionStrategy
import dev.appoutlet.some.core.Resolver
import dev.appoutlet.some.core.ResolverChain
import dev.appoutlet.some.core.StrategyProvider
import dev.appoutlet.some.core.get
import kotlin.random.Random
import kotlin.reflect.KClass
import kotlin.reflect.KType
import java.lang.reflect.Array as ReflectArray

/**
 * Resolves [Array] types using the active [CollectionStrategy].
 *
 * @param strategyProvider Provider of all configured generation strategies.
 * @param random Random source used for determining array size within the configured range.
 */
internal class ArrayResolver(
    strategyProvider: StrategyProvider,
    private val random: Random
) : Resolver {
    private val collectionStrategy = strategyProvider.get<CollectionStrategy>() ?: CollectionStrategy.default

    override fun canResolve(type: KType): Boolean {
        val kClass = type.classifier as? KClass<*> ?: return false
        return kClass.qualifiedName == "kotlin.Array"
    }

    override fun resolve(type: KType, chain: ResolverChain): Any {
        val elementType = type.arguments.firstOrNull()?.type
            ?: error("Star projection not supported in Array")

        val size = random.nextInt(
            collectionStrategy.sizeRange.first,
            collectionStrategy.sizeRange.last + 1
        )

        val array = ReflectArray.newInstance(arrayComponentType(elementType), size)
        for (index in 0 until size) {
            ReflectArray.set(array, index, chain.resolve(elementType))
        }
        return array
    }

    /**
     * Returns the runtime component type for an array whose elements have [elementType].
     *
     * Primitive Kotlin types are boxed so the created array matches the reified `Array<T>` type at the call site,
     * and nested `Array` element types recurse to the matching array class.
     */
    private fun arrayComponentType(elementType: KType): Class<*> {
        val kClass = elementType.classifier as? KClass<*>
        val nestedElementType = elementType.arguments.firstOrNull()?.type
        return when {
            kClass == null -> Any::class.java
            kClass.qualifiedName == "kotlin.Array" && nestedElementType != null ->
                ReflectArray.newInstance(arrayComponentType(nestedElementType), 0).javaClass
            kClass.qualifiedName == "kotlin.Array" -> Any::class.java
            else -> kClass.javaObjectType
        }
    }
}
