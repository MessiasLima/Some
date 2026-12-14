package dev.appoutlet.some.resolver

import dev.appoutlet.some.core.Resolver
import dev.appoutlet.some.core.ResolverChain
import java.time.Duration
import kotlin.random.Random
import kotlin.reflect.KType
import kotlin.reflect.typeOf

internal class JavaDurationResolver(val random: Random) : Resolver {
    override fun canResolve(type: KType): Boolean {
        return type == typeOf<Duration>()
    }

    override fun resolve(type: KType, chain: ResolverChain): Any {
        val maxSeconds = Duration.ofDays(1).seconds
        val seconds = random.nextLong(0, maxSeconds)
        return Duration.ofSeconds(seconds)
    }
}
