package dev.appoutlet.some.resolver

import dev.appoutlet.some.config.DateTimeStrategy
import dev.appoutlet.some.core.Resolver
import dev.appoutlet.some.core.ResolverChain
import dev.appoutlet.some.core.StrategyProvider
import dev.appoutlet.some.core.get
import java.time.Instant
import java.time.ZoneOffset
import java.util.Date
import kotlin.random.Random
import kotlin.reflect.KType
import kotlin.reflect.typeOf

private const val NEAR_WINDOW_YEARS = 10L
private const val MILLIS_PER_SECOND = 1000L

/**
 * Resolves [java.util.Date] instances.
 *
 * Generated values are controlled by the active [DateTimeStrategy]. By default, values fall between
 * 1970-01-01T00:00:00Z and 2100-01-01T00:00:00Z. Values have second precision, both bounds are inclusive, and windows
 * that reach beyond the epoch millisecond range a [Date] can hold are limited to that range.
 *
 * Only `java.util.Date` itself is resolved. Subclasses such as `java.sql.Date` are left to other resolvers.
 *
 * @param strategyProvider Provider of configured strategies.
 * @param random The random source used for generation.
 */
internal class DateResolver(
    strategyProvider: StrategyProvider,
    private val random: Random,
) : Resolver {
    private val strategy = strategyProvider.get<DateTimeStrategy>() ?: DateTimeStrategy.default
    private val supportedRange = Instant.ofEpochMilli(Long.MIN_VALUE)..Instant.ofEpochMilli(Long.MAX_VALUE)

    override fun canResolve(type: KType): Boolean {
        return type == typeOf<Date>()
    }

    override fun resolve(type: KType, chain: ResolverChain): Any {
        val (windowMin, windowMax) = when (strategy) {
            DateTimeStrategy.Default -> DateTimeStrategy.Default.min to DateTimeStrategy.Default.max
            DateTimeStrategy.NearPast -> {
                val now = Instant.now()
                now.atZone(ZoneOffset.UTC).minusYears(NEAR_WINDOW_YEARS).toInstant() to now
            }
            DateTimeStrategy.NearFuture -> {
                val now = Instant.now()
                now to now.atZone(ZoneOffset.UTC).plusYears(NEAR_WINDOW_YEARS).toInstant()
            }
            DateTimeStrategy.DistantPast -> Instant.MIN to Instant.now()
            DateTimeStrategy.DistantFuture -> Instant.now() to Instant.MAX
            is DateTimeStrategy.Range -> strategy.min to strategy.max
        }

        val min = windowMin.coerceIn(supportedRange)
        val max = windowMax.coerceIn(supportedRange)
        val lowerSecond = if (min.nano == 0) min.epochSecond else min.epochSecond + 1
        val upperSecond = max.epochSecond

        // The window is narrower than one whole second, so no second-precision value fits in it.
        if (lowerSecond > upperSecond) return Date.from(min)

        return Date(random.nextLong(lowerSecond, upperSecond + 1) * MILLIS_PER_SECOND)
    }
}
