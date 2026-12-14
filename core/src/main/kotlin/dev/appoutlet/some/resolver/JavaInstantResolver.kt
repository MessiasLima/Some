package dev.appoutlet.some.resolver

import dev.appoutlet.some.config.DateTimeStrategy
import dev.appoutlet.some.core.Resolver
import dev.appoutlet.some.core.ResolverChain
import dev.appoutlet.some.core.StrategyProvider
import dev.appoutlet.some.core.get
import java.time.Instant
import java.time.ZoneOffset
import kotlin.random.Random
import kotlin.reflect.KType
import kotlin.reflect.typeOf

private const val NEAR_WINDOW_YEARS = 10L

/**
 * Resolves [java.time.Instant] instances.
 *
 * Generated values are controlled by the active [DateTimeStrategy]. By default, values fall between
 * 1970-01-01T00:00:00Z and 2100-01-01T00:00:00Z. Values have second precision and both bounds are inclusive.
 *
 * @param strategyProvider Provider of configured strategies.
 * @param random The random source used for generation.
 */
internal class JavaInstantResolver(
    private val strategyProvider: StrategyProvider,
    private val random: Random,
) : Resolver {
    private val strategy = strategyProvider.get<DateTimeStrategy>() ?: DateTimeStrategy.default

    override fun canResolve(type: KType): Boolean {
        return type == typeOf<Instant>()
    }

    override fun resolve(type: KType, chain: ResolverChain): Any {
        val now = Instant.now()

        val (min, max) = when (strategy) {
            DateTimeStrategy.Default -> DateTimeStrategy.Default.min to DateTimeStrategy.Default.max
            DateTimeStrategy.NearPast -> now.atZone(ZoneOffset.UTC).minusYears(NEAR_WINDOW_YEARS).toInstant() to now
            DateTimeStrategy.NearFuture -> now to now.atZone(ZoneOffset.UTC).plusYears(NEAR_WINDOW_YEARS).toInstant()
            DateTimeStrategy.DistantPast -> Instant.MIN to now
            DateTimeStrategy.DistantFuture -> now to Instant.MAX
            is DateTimeStrategy.Range -> strategy.min to strategy.max
        }

        val lowerSecond = if (min.nano == 0) min.epochSecond else min.epochSecond + 1
        val upperSecond = max.epochSecond

        // The window is narrower than one whole second, so no second-precision value fits in it.
        if (lowerSecond > upperSecond) return min

        return Instant.ofEpochSecond(random.nextLong(lowerSecond, upperSecond + 1))
    }
}
