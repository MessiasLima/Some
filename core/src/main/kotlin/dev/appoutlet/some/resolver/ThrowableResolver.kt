package dev.appoutlet.some.resolver

import dev.appoutlet.some.config.DefaultStrategyProvider
import dev.appoutlet.some.config.StringStrategy
import dev.appoutlet.some.config.ThrowableStrategy
import dev.appoutlet.some.core.Resolver
import dev.appoutlet.some.core.ResolverChain
import dev.appoutlet.some.core.StrategyProvider
import dev.appoutlet.some.core.get
import kotlin.random.Random
import kotlin.reflect.KType
import kotlin.reflect.typeOf

/**
 * Resolves [Throwable] and [Exception] instances using the active [ThrowableStrategy].
 *
 * Both types resolve to an [Exception], which is a [Throwable] subtype and therefore satisfies either request. The
 * message is produced by a [StringResolver] configured with [ThrowableStrategy.messageStrategy], and the cause follows
 * [ThrowableStrategy.causeStrategy].
 *
 * This resolver exists because [ClassResolver] would instantiate these types through one of their constructors that
 * accept another [Throwable] as `cause`, which creates a circular reference under `NullableStrategy.NeverNull`.
 *
 * @param strategyProvider Provider of all configured generation strategies.
 * @param random Random source shared with the message resolver.
 */
internal class ThrowableResolver(
    strategyProvider: StrategyProvider,
    random: Random,
) : Resolver {
    private val throwableStrategy =
        strategyProvider.get<ThrowableStrategy>() ?: ThrowableStrategy.default
    private val messageResolver = StringResolver(
        strategyProvider = DefaultStrategyProvider(
            mapOf(StringStrategy::class to throwableStrategy.messageStrategy)
        ),
        random = random,
    )

    override fun canResolve(type: KType): Boolean =
        type == typeOf<Throwable>() || type == typeOf<Exception>()

    override fun resolve(type: KType, chain: ResolverChain): Any {
        val message = generateMessage(chain)
        val cause = generateCause(chain)

        return Exception(message, cause)
    }

    private fun generateCause(chain: ResolverChain): Throwable? {
        return when (val causeStrategy = throwableStrategy.causeStrategy) {
            ThrowableStrategy.CauseStrategy.Null -> null
            ThrowableStrategy.CauseStrategy.Generate -> Throwable(generateMessage(chain))
            is ThrowableStrategy.CauseStrategy.Cause -> causeStrategy.throwable
        }
    }

    private fun generateMessage(chain: ResolverChain): String {
        return messageResolver.resolve(typeOf<String>(), chain) as String
    }
}
