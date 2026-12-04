package dev.appoutlet.some.config

/**
 * Strategy for generating [Throwable] and [Exception] values.
 *
 * Two aspects are configurable:
 *
 * - [messageStrategy] controls how the message is generated. Any [StringStrategy] can be used.
 * - [causeStrategy] controls the cause. Use [CauseStrategy.Null] for no cause, [CauseStrategy.Generate] to build a
 *   simple leaf cause without its own cause, or [CauseStrategy.Cause] to attach a specific [Throwable].
 *
 * ## Example Usage
 *
 * ```kotlin
 * someSetup {
 *     strategy(ThrowableStrategy(messageStrategy = StringStrategy.Uuid))
 * }
 *
 * // Attach a generated cause
 * someSetup {
 *     strategy(ThrowableStrategy(causeStrategy = ThrowableStrategy.CauseStrategy.Generate))
 * }
 *
 * // Attach a specific cause
 * someSetup {
 *     strategy(ThrowableStrategy(causeStrategy = ThrowableStrategy.CauseStrategy.Cause(RuntimeException("boom"))))
 * }
 * ```
 *
 * @property messageStrategy Strategy used to generate the exception message.
 * @property causeStrategy Strategy used to generate the cause.
 */
data class ThrowableStrategy(
    val messageStrategy: StringStrategy = StringStrategy.default,
    val causeStrategy: CauseStrategy = CauseStrategy.Null,
) : Strategy {
    override val key get() = ThrowableStrategy::class

    /**
     * Strategy for the cause of a generated throwable.
     */
    sealed interface CauseStrategy {
        /**
         * The generated throwable has no cause.
         */
        data object Null : CauseStrategy

        /**
         * Generates a simple leaf throwable as the cause, without a cause of its own.
         */
        data object Generate : CauseStrategy

        /**
         * Uses [throwable] as the cause exactly as provided.
         *
         * @property throwable The cause to attach to the generated throwable.
         */
        data class Cause(val throwable: Throwable) : CauseStrategy
    }

    companion object {
        /**
         * The default throwable strategy: a random message and no cause.
         */
        val default: ThrowableStrategy get() = ThrowableStrategy()
    }
}
