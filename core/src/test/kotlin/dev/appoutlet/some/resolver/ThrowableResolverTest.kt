package dev.appoutlet.some.resolver

import dev.appoutlet.some.config.StringStrategy
import dev.appoutlet.some.config.ThrowableStrategy
import dev.appoutlet.some.config.buildSomeConfig
import dev.appoutlet.some.test.defaultTestChain
import java.util.UUID
import kotlin.random.Random
import kotlin.reflect.typeOf
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ThrowableResolverTest {
    private fun resolver(throwableStrategy: ThrowableStrategy? = null): ThrowableResolver {
        val config = buildSomeConfig {
            if (throwableStrategy != null) strategy(throwableStrategy)
        }
        return ThrowableResolver(config, Random.Default)
    }

    @Test
    fun `ThrowableResolver generates Throwable values as an Exception`() {
        val result = resolver().resolve(typeOf<Throwable>(), defaultTestChain)

        assertIs<Exception>(result)
        assertTrue(result.message.orEmpty().isNotEmpty())
        assertNull(result.cause)
    }

    @Test
    fun `ThrowableResolver generates Exception values`() {
        val result = resolver().resolve(typeOf<Exception>(), defaultTestChain)

        assertIs<Exception>(result)
        assertTrue(result.message.orEmpty().isNotEmpty())
    }

    @Test
    fun `ThrowableResolver uses the configured message strategy`() {
        val readable = resolver(ThrowableStrategy(messageStrategy = StringStrategy.Readable))
            .resolve(typeOf<Exception>(), defaultTestChain)
        assertIs<Exception>(readable)
        assertTrue(readable.message!!.startsWith("string-"))

        val uuid = resolver(ThrowableStrategy(messageStrategy = StringStrategy.Uuid))
            .resolve(typeOf<Exception>(), defaultTestChain)
        assertIs<Exception>(uuid)
        assertIs<UUID>(UUID.fromString(uuid.message))
    }

    @Test
    fun `ThrowableResolver generates a leaf cause without its own cause`() {
        val result = resolver(ThrowableStrategy(causeStrategy = ThrowableStrategy.CauseStrategy.Generate))
            .resolve(typeOf<Exception>(), defaultTestChain)
        assertIs<Exception>(result)

        val cause = assertNotNull(result.cause)
        assertTrue(cause.message.orEmpty().isNotEmpty())
        assertNull(cause.cause)
    }

    @Test
    fun `ThrowableResolver uses the configured cause instance`() {
        val configuredCause = RuntimeException("boom")

        val result = resolver(
            ThrowableStrategy(causeStrategy = ThrowableStrategy.CauseStrategy.Cause(configuredCause))
        ).resolve(typeOf<Exception>(), defaultTestChain)
        assertIs<Exception>(result)

        assertSame(configuredCause, result.cause)
    }

    @Test
    fun `ThrowableResolver canResolve detects Throwable and Exception types`() {
        val resolver = resolver()

        assertTrue(resolver.canResolve(typeOf<Throwable>()))
        assertTrue(resolver.canResolve(typeOf<Exception>()))
    }

    @Test
    fun `ThrowableResolver rejects other Throwable subtypes`() {
        val resolver = resolver()

        assertFalse(resolver.canResolve(typeOf<RuntimeException>()))
        assertFalse(resolver.canResolve(typeOf<String>()))
        assertFalse(resolver.canResolve(typeOf<Int>()))
    }
}
