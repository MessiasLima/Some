package dev.appoutlet.some.resolver

import dev.appoutlet.some.core.Resolver
import dev.appoutlet.some.core.ResolverChain
import kotlin.random.Random
import kotlin.reflect.KType
import kotlin.reflect.typeOf

internal class ByteResolver(val random: Random) : Resolver {
    override fun canResolve(type: KType): Boolean = type == typeOf<Byte>()

    override fun resolve(type: KType, chain: ResolverChain): Any {
        return random.nextInt().toByte()
    }
}
