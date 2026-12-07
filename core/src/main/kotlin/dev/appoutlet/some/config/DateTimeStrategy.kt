package dev.appoutlet.some.config

import java.time.Instant

/**
 * Strategy for controlling the time window of generated date and time values.
 *
 * The strategy is shared by every built-in date and time resolver:
 * [java.time.Instant], [kotlin.time.Instant], [java.time.LocalDate], [java.time.LocalDateTime],
 * [java.time.ZonedDateTime], and [java.util.Date]. Local types are derived from the generated instant in UTC.
 *
 * ## Available Strategies
 *
 * - [Default] – (Default) Generates values from [Default.min] (1970-01-01T00:00:00Z) to [Default.max]
 *   (2100-01-01T00:00:00Z). The window is fixed, so seeded generation stays reproducible, and every value can be
 *   converted to epoch milliseconds.
 * - [NearPast] – Generates values from 10 years before now until now.
 * - [NearFuture] – Generates values from now until 10 years after now.
 * - [DistantPast] – Generates values from [Instant.MIN] until now.
 * - [DistantFuture] – Generates values from now until [Instant.MAX].
 * - [Range] – Generates values within user-defined inclusive bounds.
 *
 * [DistantPast] and [DistantFuture] reach far beyond the range representable in epoch milliseconds, so
 * [Instant.toEpochMilli] will usually overflow for the values they produce. [java.util.Date] values are limited to
 * the epoch millisecond range.
 *
 * ## Example Usage
 *
 * ```kotlin
 * // Values from the last 10 years
 * some { strategy(DateTimeStrategy.NearPast) }
 *
 * // Custom inclusive range
 * some {
 *     strategy(
 *         DateTimeStrategy.Range(
 *             min = Instant.parse("2024-01-01T00:00:00Z"),
 *             max = Instant.parse("2024-12-31T23:59:59Z"),
 *         )
 *     )
 * }
 * ```
 */
sealed interface DateTimeStrategy : Strategy {
    override val key get() = DateTimeStrategy::class

    /**
     * Generates values between [min] (1970-01-01T00:00:00Z) and [max] (2100-01-01T00:00:00Z).
     *
     * The window does not depend on the current time, so a seeded configuration always produces the same values.
     */
    data object Default : DateTimeStrategy {
        /**
         * The inclusive lower bound used by [Default]: 1970-01-01T00:00:00Z.
         */
        val min: Instant = Instant.EPOCH

        /**
         * The inclusive upper bound used by [Default]: 2100-01-01T00:00:00Z.
         */
        val max: Instant = Instant.parse("2100-01-01T00:00:00Z")
    }

    /**
     * Generates values from 10 years before now until now.
     */
    data object NearPast : DateTimeStrategy

    /**
     * Generates values from now until 10 years after now.
     */
    data object NearFuture : DateTimeStrategy

    /**
     * Generates values from [Instant.MIN] until now.
     *
     * Local types are limited to the range they can represent.
     */
    data object DistantPast : DateTimeStrategy

    /**
     * Generates values from now until [Instant.MAX].
     *
     * Local types are limited to the range they can represent.
     */
    data object DistantFuture : DateTimeStrategy

    /**
     * Generates values within the inclusive range [[min], [max]].
     *
     * Values are generated with second precision. For [java.time.LocalDate] and [java.time.LocalDateTime], the bounds
     * are interpreted in UTC.
     *
     * @property min The inclusive lower bound of generated values.
     * @property max The inclusive upper bound of generated values.
     *
     * @throws IllegalArgumentException if [min] is greater than [max].
     */
    data class Range(
        val min: Instant,
        val max: Instant,
    ) : DateTimeStrategy {
        init {
            require(min <= max) {
                "DateTimeStrategy.Range requires min <= max, but got min=$min and max=$max"
            }
        }
    }

    companion object {
        /**
         * The default [DateTimeStrategy].
         */
        val default: DateTimeStrategy get() = Default
    }
}
