package dev.appoutlet.some.resolver

import dev.appoutlet.some.config.DateTimeStrategy
import dev.appoutlet.some.core.Resolver
import dev.appoutlet.some.core.ResolverChain
import dev.appoutlet.some.core.StrategyProvider
import dev.appoutlet.some.core.get
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.random.Random
import kotlin.reflect.KType
import kotlin.reflect.typeOf

private const val NEAR_WINDOW_YEARS = 10L

/**
 * Resolves [LocalDateTime] instances.
 *
 * Generated values are controlled by the active [DateTimeStrategy], with the window interpreted in UTC. By default,
 * values fall between 1970-01-01T00:00:00 and 2100-01-01T00:00:00. Values have second precision, both bounds are
 * inclusive, and windows that reach beyond [LocalDateTime.MIN] or [LocalDateTime.MAX] are limited to those values.
 *
 * @param strategyProvider Provider of configured strategies.
 * @param random The random source used for generation.
 */
internal class LocalDateTimeResolver(
    private val strategyProvider: StrategyProvider,
    private val random: Random,
) : Resolver {
    private val supportedRange =
        LocalDateTime.MIN.toInstant(ZoneOffset.UTC)..LocalDateTime.MAX.toInstant(ZoneOffset.UTC)

    override fun canResolve(type: KType): Boolean {
        return type == typeOf<LocalDateTime>()
    }

    override fun resolve(type: KType, chain: ResolverChain): Any {
        val strategy = strategyProvider.get<DateTimeStrategy>() ?: DateTimeStrategy.default
        val now = Instant.now()

        val (windowMin, windowMax) = when (strategy) {
            DateTimeStrategy.Default -> DateTimeStrategy.Default.min to DateTimeStrategy.Default.max
            DateTimeStrategy.NearPast -> now.atZone(ZoneOffset.UTC).minusYears(NEAR_WINDOW_YEARS).toInstant() to now
            DateTimeStrategy.NearFuture -> now to now.atZone(ZoneOffset.UTC).plusYears(NEAR_WINDOW_YEARS).toInstant()
            DateTimeStrategy.DistantPast -> Instant.MIN to now
            DateTimeStrategy.DistantFuture -> now to Instant.MAX
            is DateTimeStrategy.Range -> strategy.min to strategy.max
        }

        val min = windowMin.coerceIn(supportedRange)
        val max = windowMax.coerceIn(supportedRange)
        val lowerSecond = if (min.nano == 0) min.epochSecond else min.epochSecond + 1
        val upperSecond = max.epochSecond

        // The window is narrower than one whole second, so no second-precision value fits in it.
        val instant = if (lowerSecond > upperSecond) {
            min
        } else {
            Instant.ofEpochSecond(random.nextLong(lowerSecond, upperSecond + 1))
        }

        return instant.atOffset(ZoneOffset.UTC).toLocalDateTime()
    }
}
