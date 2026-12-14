package dev.appoutlet.some.resolver

import dev.appoutlet.some.core.Resolver
import dev.appoutlet.some.core.ResolverChain
import kotlin.random.Random
import kotlin.reflect.KType
import kotlin.reflect.typeOf

internal class BooleanResolver(val random: Random) : Resolver {
    override fun canResolve(type: KType): Boolean = type == typeOf<Boolean>()

    override fun resolve(type: KType, chain: ResolverChain): Any {
        return random.nextBoolean()
    }
}
