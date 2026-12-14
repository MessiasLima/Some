package dev.appoutlet.some.resolver

import dev.appoutlet.some.config.DefaultStrategyProvider
import dev.appoutlet.some.config.SomeConfig
import dev.appoutlet.some.config.UrlStrategy
import dev.appoutlet.some.some
import dev.appoutlet.some.someSetup
import dev.appoutlet.some.test.defaultTestChain
import java.net.URI
import java.net.URL
import kotlin.random.Random
import kotlin.reflect.typeOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class JavaUriResolverTest {
    @Test
    fun `JavaUriResolver generates URI values`() {
        val resolver = JavaUriResolver(DefaultStrategyProvider(), Random.Default)

        val result = resolver.resolve(typeOf<URI>(), defaultTestChain)

        assertIs<URI>(result)
    }

    @Test
    fun `JavaUriResolver canResolve detects URI type`() {
        val resolver = JavaUriResolver(DefaultStrategyProvider(), Random.Default)
        assertTrue(resolver.canResolve(typeOf<URI>()))
    }

    @Test
    fun `JavaUriResolver rejects non-URI types`() {
        val resolver = JavaUriResolver(DefaultStrategyProvider(), Random.Default)
        assertFalse(resolver.canResolve(typeOf<URL>()))
        assertFalse(resolver.canResolve(typeOf<String>()))
        assertFalse(resolver.canResolve(typeOf<Int>()))
    }

    @Test
    fun `generated URIs round-trip as absolute URIs with a scheme and a host`() {
        val resolver = JavaUriResolver(DefaultStrategyProvider(), Random.Default)

        repeat(50) {
            val uri = resolver.resolve(typeOf<URI>(), defaultTestChain) as URI
            val roundTripped = URI.create(uri.toString())

            assertEquals(uri, roundTripped)
            assertAbsoluteWithHost(roundTripped)
        }
    }

    @Test
    fun `Default strategy is Random and uses the allowed schemes`() {
        assertEquals(UrlStrategy.Random, UrlStrategy.default)

        val resolver = JavaUriResolver(DefaultStrategyProvider(), Random(42))
        val schemes = List(100) { (resolver.resolve(typeOf<URI>(), defaultTestChain) as URI).scheme }.toSet()

        assertEquals(setOf("http", "https", "file"), schemes)
    }

    @Test
    fun `UrlStrategy Http generates only http URIs`() {
        assertSchemeForStrategy(UrlStrategy.Http, "http")
    }

    @Test
    fun `UrlStrategy Https generates only https URIs`() {
        assertSchemeForStrategy(UrlStrategy.Https, "https")
    }

    @Test
    fun `UrlStrategy File generates only file URIs`() {
        assertSchemeForStrategy(UrlStrategy.File, "file")
    }

    @Test
    fun `JavaUriResolver is a built-in resolver`() {
        val resolvers = SomeConfig().buildResolvers()
        assertIs<JavaUriResolver>(resolvers.first { it.canResolve(typeOf<URI>()) && it !is NullableResolver })
    }

    @Test
    fun `some resolves URI with the default configuration`() {
        repeat(20) { assertAbsoluteWithHost(some<URI>()) }
    }

    @Test
    fun `someSetup resolves URI and honours the configured strategy`() {
        val fixtures = someSetup { strategy(UrlStrategy.Https) }

        repeat(20) {
            val uri = fixtures.some<URI>()
            assertEquals("https", uri.scheme)
            assertAbsoluteWithHost(uri)
        }
    }

    @Test
    fun `seeded configuration generates reproducible URIs`() {
        val first = someSetup { seed = 42 }
        val second = someSetup { seed = 42 }

        repeat(20) { assertEquals(first.some<URI>(), second.some<URI>()) }
    }

    private fun assertSchemeForStrategy(strategy: UrlStrategy, expectedScheme: String) {
        val resolver = JavaUriResolver(
            DefaultStrategyProvider(mapOf(UrlStrategy::class to strategy)),
            Random.Default,
        )

        repeat(20) {
            val uri = resolver.resolve(typeOf<URI>(), defaultTestChain) as URI
            assertEquals(expectedScheme, uri.scheme)
            assertAbsoluteWithHost(uri)
        }
    }

    private fun assertAbsoluteWithHost(uri: URI) {
        assertTrue(uri.isAbsolute, "Expected absolute URI, got $uri")
        assertFalse(uri.scheme.isNullOrEmpty(), "Expected a scheme, got $uri")
        assertFalse(uri.host.isNullOrEmpty(), "Expected a host, got $uri")
    }
}
