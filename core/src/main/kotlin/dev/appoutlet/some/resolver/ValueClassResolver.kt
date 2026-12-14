package dev.appoutlet.some.resolver

import dev.appoutlet.some.core.Resolver
import dev.appoutlet.some.core.ResolverChain
import kotlin.reflect.KClass
import kotlin.reflect.KType

/**
 * Resolves value classes by generating their underlying value and invoking the primary constructor.
 *
 * Value class constructor information is cached process-wide by [ValueClassInfoCache]. The underlying value is still
 * resolved through the chain on every call.
 */
internal class ValueClassResolver : Resolver {
    override fun canResolve(type: KType): Boolean {
        val kClass = type.classifier as? KClass<*> ?: return false
        return kClass.isValue
    }

    override fun resolve(type: KType, chain: ResolverChain): Any {
        val kClass = type.classifier as KClass<*>
        val info = ValueClassInfoCache.infoFor(kClass)

        val resolvedValue = chain.resolve(info.parameterType)

        return requireNotNull(info.constructor.call(resolvedValue)) {
            "Value class constructor returned null for ${kClass.simpleName}"
        }
    }
}
