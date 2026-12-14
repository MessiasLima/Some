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

class JavaUrlResolverTest {
    @Test
    fun `JavaUrlResolver generates URL values`() {
        val resolver = JavaUrlResolver(DefaultStrategyProvider(), Random.Default)

        val result = resolver.resolve(typeOf<URL>(), defaultTestChain)

        assertIs<URL>(result)
    }

    @Test
    fun `JavaUrlResolver canResolve detects URL type`() {
        val resolver = JavaUrlResolver(DefaultStrategyProvider(), Random.Default)
        assertTrue(resolver.canResolve(typeOf<URL>()))
    }

    @Test
    fun `JavaUrlResolver rejects non-URL types`() {
        val resolver = JavaUrlResolver(DefaultStrategyProvider(), Random.Default)
        assertFalse(resolver.canResolve(typeOf<String>()))
        assertFalse(resolver.canResolve(typeOf<URI>()))
        assertFalse(resolver.canResolve(typeOf<Int>()))
    }

    @Test
    fun `generated URLs are absolute URIs with a scheme and a host`() {
        val resolver = JavaUrlResolver(DefaultStrategyProvider(), Random.Default)

        repeat(50) {
            val url = resolver.resolve(typeOf<URL>(), defaultTestChain) as URL
            assertAbsoluteWithHost(url)
        }
    }

    @Test
    fun `Default strategy is Random and uses the allowed schemes`() {
        assertEquals(UrlStrategy.Random, UrlStrategy.default)

        val resolver = JavaUrlResolver(DefaultStrategyProvider(), Random(42))
        val schemes = List(100) { (resolver.resolve(typeOf<URL>(), defaultTestChain) as URL).protocol }.toSet()

        assertEquals(setOf("http", "https", "file"), schemes)
    }

    @Test
    fun `UrlStrategy Http generates only http URLs`() {
        assertSchemeForStrategy(UrlStrategy.Http, "http")
    }

    @Test
    fun `UrlStrategy Https generates only https URLs`() {
        assertSchemeForStrategy(UrlStrategy.Https, "https")
    }

    @Test
    fun `UrlStrategy File generates only file URLs`() {
        assertSchemeForStrategy(UrlStrategy.File, "file")
    }

    @Test
    fun `JavaUrlResolver is a built-in resolver`() {
        val resolvers = SomeConfig().buildResolvers()
        assertIs<JavaUrlResolver>(resolvers.first { it.canResolve(typeOf<URL>()) && it !is NullableResolver })
    }

    @Test
    fun `some resolves URL with the default configuration`() {
        repeat(20) { assertAbsoluteWithHost(some<URL>()) }
    }

    @Test
    fun `someSetup resolves URL and honours the configured strategy`() {
        val fixtures = someSetup { strategy(UrlStrategy.Https) }

        repeat(20) {
            val url = fixtures.some<URL>()
            assertEquals("https", url.protocol)
            assertAbsoluteWithHost(url)
        }
    }

    @Test
    fun `seeded configuration generates reproducible URLs`() {
        val first = someSetup { seed = 42 }
        val second = someSetup { seed = 42 }

        repeat(20) { assertEquals(first.some<URL>().toString(), second.some<URL>().toString()) }
    }

    private fun assertSchemeForStrategy(strategy: UrlStrategy, expectedScheme: String) {
        val resolver = JavaUrlResolver(
            DefaultStrategyProvider(mapOf(UrlStrategy::class to strategy)),
            Random.Default,
        )

        repeat(20) {
            val url = resolver.resolve(typeOf<URL>(), defaultTestChain) as URL
            assertEquals(expectedScheme, url.protocol)
            assertAbsoluteWithHost(url)
        }
    }

    private fun assertAbsoluteWithHost(url: URL) {
        val uri = URI(url.toString())
        assertTrue(uri.isAbsolute, "Expected absolute URI, got $url")
        assertFalse(uri.scheme.isNullOrEmpty(), "Expected a scheme, got $url")
        assertFalse(uri.host.isNullOrEmpty(), "Expected a host, got $url")
    }
}
