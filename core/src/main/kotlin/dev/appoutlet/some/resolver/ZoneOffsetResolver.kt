package dev.appoutlet.some.resolver

import dev.appoutlet.some.core.Resolver
import dev.appoutlet.some.core.ResolverChain
import java.time.ZoneOffset
import kotlin.random.Random
import kotlin.reflect.KType
import kotlin.reflect.typeOf

/**
 * Resolves [ZoneOffset] instances with a random total offset between -18:00 and +18:00, both inclusive.
 *
 * [ZoneOffset] has no accessible constructor, so it cannot be built by [ClassResolver].
 *
 * @param random The random source used to pick the offset.
 */
internal class ZoneOffsetResolver(private val random: Random) : Resolver {
    private val maxOffsetSeconds = ZoneOffset.MAX.totalSeconds

    override fun canResolve(type: KType): Boolean {
        return type == typeOf<ZoneOffset>()
    }

    override fun resolve(type: KType, chain: ResolverChain): Any {
        return ZoneOffset.ofTotalSeconds(random.nextInt(-maxOffsetSeconds, maxOffsetSeconds + 1))
    }
}
