package dev.appoutlet.some.resolver

import dev.appoutlet.some.core.Resolver
import dev.appoutlet.some.core.ResolverChain
import kotlin.random.Random
import kotlin.reflect.KClass
import kotlin.reflect.KType
import kotlin.reflect.full.createType

/**
 * Resolves sealed classes and interfaces by selecting a random leaf subclass.
 *
 * Leaf subclasses are cached process-wide by [SealedClassResolverCache]. Selection still happens on every
 * resolution, and the generated instance is created through the resolver chain.
 *
 * @param random Random source used to select a leaf subclass.
 */
internal class SealedClassResolver(val random: Random) : Resolver {
    override fun canResolve(type: KType): Boolean {
        val kClass = type.classifier as? KClass<*> ?: return false
        return kClass.isSealed
    }

    override fun resolve(type: KType, chain: ResolverChain): Any? {
        val kClass = type.classifier as KClass<*>
        val leafSubclasses = SealedClassResolverCache.leafSubclassesFor(kClass)
        val chosenSubclass = leafSubclasses.random(random)
        return chain.resolve(chosenSubclass.createType(emptyList(), false))
    }
}
