package dev.appoutlet.some.resolver

import dev.appoutlet.some.config.DateTimeStrategy
import dev.appoutlet.some.config.ZonedDateTimeStrategy
import dev.appoutlet.some.core.Resolver
import dev.appoutlet.some.core.ResolverChain
import dev.appoutlet.some.core.StrategyProvider
import dev.appoutlet.some.core.get
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.random.Random
import kotlin.reflect.KType
import kotlin.reflect.typeOf

private const val NEAR_WINDOW_YEARS = 10L
private const val MAX_ZONE_OFFSET_HOURS = 18L

/**
 * Resolves [ZonedDateTime] instances.
 *
 * The instant is controlled by the active [DateTimeStrategy]. By default, values fall between
 * 1970-01-01T00:00:00Z and 2100-01-01T00:00:00Z. Values have second precision and both bounds are inclusive.
 * The zone is resolved through the chain as a [ZoneId], so a `factory(ZoneId::class) { ... }` pins it; otherwise a
 * random available JVM zone is used.
 *
 * For backward compatibility, a registered [ZonedDateTimeStrategy] takes precedence over [DateTimeStrategy].
 *
 * @param strategyProvider Provider of configured strategies.
 * @param random The random source used for generation.
 */
internal class JavaZonedDateTimeResolver(
    private val strategyProvider: StrategyProvider,
    private val random: Random,
) : Resolver {
    /**
     * Instants that can be converted to a [ZonedDateTime] in any zone. Zone offsets range from -18:00 to +18:00, so
     * the [LocalDateTime] range is narrowed by that amount on each side.
     */
    private val supportedRange = Duration.ofHours(MAX_ZONE_OFFSET_HOURS).let { maxOffset ->
        val earliest = LocalDateTime.MIN.toInstant(ZoneOffset.UTC).plus(maxOffset)
        val latest = LocalDateTime.MAX.toInstant(ZoneOffset.UTC).minus(maxOffset)
        earliest..latest
    }

    override fun canResolve(type: KType): Boolean {
        return type == typeOf<ZonedDateTime>()
    }

    @Suppress("DEPRECATION")
    override fun resolve(type: KType, chain: ResolverChain): Any {
        val legacyStrategy = strategyProvider.get<ZonedDateTimeStrategy>()
        val strategy = legacyStrategy?.toDateTimeStrategy()
            ?: strategyProvider.get<DateTimeStrategy>()
            ?: DateTimeStrategy.default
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

        val zoneId = (legacyStrategy as? ZonedDateTimeStrategy.Range)?.zoneId
            ?: chain.resolve(typeOf<ZoneId>()) as ZoneId

        return ZonedDateTime.ofInstant(instant, zoneId)
    }

    @Suppress("DEPRECATION")
    private fun ZonedDateTimeStrategy.toDateTimeStrategy(): DateTimeStrategy = when (this) {
        ZonedDateTimeStrategy.Default -> DateTimeStrategy.Default
        ZonedDateTimeStrategy.NearPast -> DateTimeStrategy.NearPast
        ZonedDateTimeStrategy.NearFuture -> DateTimeStrategy.NearFuture
        ZonedDateTimeStrategy.DistantPast -> DateTimeStrategy.DistantPast
        ZonedDateTimeStrategy.DistantFuture -> DateTimeStrategy.DistantFuture
        is ZonedDateTimeStrategy.Range -> DateTimeStrategy.Range(min, max)
    }
}
