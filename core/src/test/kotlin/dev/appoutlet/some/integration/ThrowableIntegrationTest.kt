package dev.appoutlet.some.integration

import dev.appoutlet.some.config.NullableStrategy
import dev.appoutlet.some.config.ThrowableStrategy
import dev.appoutlet.some.some
import dev.appoutlet.some.someSetup
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ThrowableIntegrationTest {
    sealed interface Content {
        data class Error(val throwable: Throwable) : Content
        data object Empty : Content
    }

    data class Failure(val throwable: Throwable)

    @Test
    fun `Exception is generated under NeverNull`() {
        val some = someSetup { strategy(NullableStrategy.NeverNull) }

        val exception = some.some<Exception>()

        assertIs<Exception>(exception)
    }

    @Test
    fun `Throwable is generated under NeverNull`() {
        val some = someSetup { strategy(NullableStrategy.NeverNull) }

        val throwable = some.some<Throwable>()

        assertIs<Throwable>(throwable)
    }

    @Test
    fun `sealed subtype with Throwable property is generated under NeverNull`() {
        val error = some<Content.Error> {
            strategy(NullableStrategy.NeverNull)
        }

        assertIs<Throwable>(error.throwable)
    }

    @Test
    fun `data class with Throwable property is generated under NeverNull`() {
        val failure = some<Failure> {
            strategy(NullableStrategy.NeverNull)
        }

        assertNotNull(failure.throwable)
    }

    @Test
    fun `ThrowableStrategy controls the generated exception`() {
        val exception = some<Exception> {
            strategy(ThrowableStrategy(causeStrategy = ThrowableStrategy.CauseStrategy.Generate))
        }

        assertIs<Exception>(exception)
        assertNotNull(exception.cause)
        assertNull(exception.cause?.cause)
    }
}
