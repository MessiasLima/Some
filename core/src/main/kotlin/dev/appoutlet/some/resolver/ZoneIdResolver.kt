package dev.appoutlet.some.resolver

import dev.appoutlet.some.core.Resolver
import dev.appoutlet.some.core.ResolverChain
import java.time.ZoneId
import kotlin.random.Random
import kotlin.reflect.KType
import kotlin.reflect.typeOf

/**
 * Resolves [ZoneId] instances by picking one of the zones available on the JVM.
 *
 * [JavaZonedDateTimeResolver] resolves its zone through the chain, so registering
 * `factory(ZoneId::class) { ZoneId.of("Europe/London") }` pins the zone of every generated
 * [java.time.ZonedDateTime].
 *
 * @param random The random source used to pick a zone.
 */
internal class ZoneIdResolver(private val random: Random) : Resolver {
    // Sorted so that a seeded random source always picks the same zone, whatever the set's iteration order.
    private val zoneIds by lazy { ZoneId.getAvailableZoneIds().sorted() }

    override fun canResolve(type: KType): Boolean {
        return type == typeOf<ZoneId>()
    }

    override fun resolve(type: KType, chain: ResolverChain): Any {
        return ZoneId.of(zoneIds.random(random))
    }
}
