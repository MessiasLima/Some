package dev.appoutlet.some.resolver

import dev.appoutlet.some.config.DateTimeStrategy
import dev.appoutlet.some.core.Resolver
import dev.appoutlet.some.core.ResolverChain
import dev.appoutlet.some.core.StrategyProvider
import dev.appoutlet.some.core.get
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.random.Random
import kotlin.reflect.KType
import kotlin.reflect.typeOf

private const val NEAR_WINDOW_YEARS = 10L
private const val SECONDS_PER_DAY = 86_400L

/**
 * Resolves [LocalDate] instances.
 *
 * Generated values are controlled by the active [DateTimeStrategy], with the window interpreted in UTC. By default,
 * dates fall between 1970-01-01 and 2100-01-01. Windows that reach beyond [LocalDate.MIN] or [LocalDate.MAX] are
 * limited to those dates.
 *
 * @param strategyProvider Provider of configured strategies.
 * @param random The random source used for generation.
 */
internal class LocalDateResolver(
    private val strategyProvider: StrategyProvider,
    private val random: Random,
) : Resolver {
    private val supportedEpochDays = LocalDate.MIN.toEpochDay()..LocalDate.MAX.toEpochDay()

    override fun canResolve(type: KType): Boolean {
        return type == typeOf<LocalDate>()
    }

    override fun resolve(type: KType, chain: ResolverChain): Any {
        val strategy = strategyProvider.get<DateTimeStrategy>() ?: DateTimeStrategy.default
        val now = Instant.now()

        val (min, max) = when (strategy) {
            DateTimeStrategy.Default -> DateTimeStrategy.Default.min to DateTimeStrategy.Default.max
            DateTimeStrategy.NearPast -> now.atZone(ZoneOffset.UTC).minusYears(NEAR_WINDOW_YEARS).toInstant() to now
            DateTimeStrategy.NearFuture -> now to now.atZone(ZoneOffset.UTC).plusYears(NEAR_WINDOW_YEARS).toInstant()
            DateTimeStrategy.DistantPast -> Instant.MIN to now
            DateTimeStrategy.DistantFuture -> now to Instant.MAX
            is DateTimeStrategy.Range -> strategy.min to strategy.max
        }

        val minEpochDay = Math.floorDiv(min.epochSecond, SECONDS_PER_DAY).coerceIn(supportedEpochDays)
        val maxEpochDay = Math.floorDiv(max.epochSecond, SECONDS_PER_DAY).coerceIn(supportedEpochDays)

        return LocalDate.ofEpochDay(random.nextLong(minEpochDay, maxEpochDay + 1))
    }
}
