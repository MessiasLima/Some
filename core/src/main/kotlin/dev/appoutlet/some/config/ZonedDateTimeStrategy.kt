@file:Suppress("DEPRECATION")

package dev.appoutlet.some.config

import java.time.Instant
import java.time.ZoneId

/**
 * Strategy for controlling how [java.time.ZonedDateTime] values are generated.
 *
 * Deprecated in favour of [DateTimeStrategy], which applies the same windows to every built-in date and time type.
 * To pin the zone, register a [ZoneId] factory instead of using [Range.zoneId]:
 *
 * ```kotlin
 * someSetup {
 *     strategy(DateTimeStrategy.Range(min, max))
 *     factory(ZoneId::class) { ZoneId.of("America/Sao_Paulo") }
 * }
 * ```
 *
 * When registered, this strategy still takes precedence over [DateTimeStrategy] for [java.time.ZonedDateTime].
 *
 * ## Available Strategies
 *
 * - [Default] – Generates instants between 1970-01-01T00:00:00Z and 2100-01-01T00:00:00Z, like
 *   [DateTimeStrategy.Default].
 * - [NearPast] – Generates instants from 10 years before now until now.
 * - [NearFuture] – Generates instants from now until 10 years after now.
 * - [DistantPast] – Generates instants from [Instant.MIN] until now.
 * - [DistantFuture] – Generates instants from now until [Instant.MAX].
 * - [Range] – Generates instants within user-defined bounds, optionally pinned to a specific [ZoneId].
 */
@Deprecated(
    message = "Use DateTimeStrategy for the time window, and factory(ZoneId::class) { ... } to pin the zone.",
    replaceWith = ReplaceWith("DateTimeStrategy", "dev.appoutlet.some.config.DateTimeStrategy"),
)
sealed interface ZonedDateTimeStrategy : Strategy {
    override val key get() = ZonedDateTimeStrategy::class

    /**
     * Generates instants between 1970-01-01T00:00:00Z and 2100-01-01T00:00:00Z, like [DateTimeStrategy.Default].
     */
    data object Default : ZonedDateTimeStrategy

    /**
     * Generates instants from 10 years before now until now.
     */
    data object NearPast : ZonedDateTimeStrategy

    /**
     * Generates instants from now until 10 years after now.
     */
    data object NearFuture : ZonedDateTimeStrategy

    /**
     * Generates instants from [Instant.MIN] until now.
     */
    data object DistantPast : ZonedDateTimeStrategy

    /**
     * Generates instants from now until [Instant.MAX].
     */
    data object DistantFuture : ZonedDateTimeStrategy

    /**
     * Generates instants within the inclusive range [[min], [max]], optionally pinned to [zoneId].
     *
     * When [zoneId] is `null`, the zone is resolved as for [DateTimeStrategy].
     *
     * @property min The inclusive lower bound of generated instants.
     * @property max The inclusive upper bound of generated instants.
     * @property zoneId The fixed zone to use, or `null` to resolve one.
     *
     * @throws IllegalArgumentException if [min] is greater than [max].
     */
    data class Range(
        val min: Instant,
        val max: Instant,
        val zoneId: ZoneId? = null,
    ) : ZonedDateTimeStrategy {
        init {
            require(min <= max) {
                "ZonedDateTimeStrategy.Range requires min <= max, but got min=$min and max=$max"
            }
        }
    }

    companion object {
        /**
         * The default [ZonedDateTimeStrategy].
         */
        val default: ZonedDateTimeStrategy get() = Default
    }
}
