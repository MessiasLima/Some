package dev.appoutlet.some.resolver

import dev.appoutlet.some.config.UrlStrategy
import dev.appoutlet.some.core.Resolver
import dev.appoutlet.some.core.ResolverChain
import dev.appoutlet.some.core.StrategyProvider
import dev.appoutlet.some.core.get
import java.net.URI
import java.net.URL
import kotlin.random.Random
import kotlin.reflect.KType
import kotlin.reflect.typeOf

private const val HTTP_SCHEME = "http"
private const val HTTPS_SCHEME = "https"
private const val FILE_SCHEME = "file"

private val ALLOWED_SCHEMES = listOf(HTTP_SCHEME, HTTPS_SCHEME, FILE_SCHEME)

private val LETTERS = ('a'..'z').toList()
private val URL_COMPATIBLE_CHARS = LETTERS + ('0'..'9')

private const val MIN_HOST_LENGTH = 3
private const val MAX_HOST_LENGTH = 8
private const val MIN_TLD_LENGTH = 2
private const val MAX_TLD_LENGTH = 3
private const val MIN_PATH_SEGMENTS = 1
private const val MAX_PATH_SEGMENTS = 3
private const val MIN_SEGMENT_LENGTH = 2
private const val MAX_SEGMENT_LENGTH = 6
private const val MIN_QUERY_PAIRS = 1
private const val MAX_QUERY_PAIRS = 3
private const val MIN_QUERY_PART_LENGTH = 2
private const val MAX_QUERY_PART_LENGTH = 5
private const val MIN_FRAGMENT_LENGTH = 2
private const val MAX_FRAGMENT_LENGTH = 6

/**
 * Resolves [java.net.URL] types using the active [UrlStrategy].
 *
 * Generated URLs are absolute, have a `label.tld` host and a path of one or more segments. HTTP and HTTPS URLs may
 * also carry a query string and a fragment. No connection is ever opened to a generated URL.
 *
 * @param strategyProvider Provider of all configured generation strategies.
 * @param random Random source used when generating random URL components.
 */
internal class JavaUrlResolver(
    strategyProvider: StrategyProvider,
    private val random: Random
) : Resolver {
    private val urlStrategy = strategyProvider.get<UrlStrategy>() ?: UrlStrategy.default

    override fun canResolve(type: KType): Boolean = type == typeOf<URL>()

    override fun resolve(type: KType, chain: ResolverChain): Any {
        val scheme = when (urlStrategy) {
            is UrlStrategy.Random -> ALLOWED_SCHEMES.random(random)
            is UrlStrategy.Http -> HTTP_SCHEME
            is UrlStrategy.Https -> HTTPS_SCHEME
            is UrlStrategy.File -> FILE_SCHEME
        }

        val builder = StringBuilder()
            .append(scheme)
            .append("://")
            .append(generateHost())
            .append(generatePath())

        if (scheme != FILE_SCHEME) {
            if (random.nextBoolean()) builder.append('?').append(generateQuery())
            if (random.nextBoolean()) builder.append('#').append(generateFragment())
        }

        return URI(builder.toString()).toURL()
    }

    private fun generateHost(): String {
        val label = urlCompatibleString(MIN_HOST_LENGTH, MAX_HOST_LENGTH)
        val tld = randomString(LETTERS, MIN_TLD_LENGTH, MAX_TLD_LENGTH)
        return "$label.$tld"
    }

    private fun generatePath(): String {
        val segments = random.nextInt(MIN_PATH_SEGMENTS, MAX_PATH_SEGMENTS + 1)
        return List(segments) { urlCompatibleString(MIN_SEGMENT_LENGTH, MAX_SEGMENT_LENGTH) }
            .joinToString(prefix = "/", separator = "/")
    }

    private fun generateQuery(): String {
        val pairs = random.nextInt(MIN_QUERY_PAIRS, MAX_QUERY_PAIRS + 1)
        return List(pairs) {
            val key = urlCompatibleString(MIN_QUERY_PART_LENGTH, MAX_QUERY_PART_LENGTH)
            val value = urlCompatibleString(MIN_QUERY_PART_LENGTH, MAX_QUERY_PART_LENGTH)
            "$key=$value"
        }.joinToString(separator = "&")
    }

    private fun generateFragment(): String = urlCompatibleString(MIN_FRAGMENT_LENGTH, MAX_FRAGMENT_LENGTH)

    private fun urlCompatibleString(minLength: Int, maxLength: Int): String =
        randomString(URL_COMPATIBLE_CHARS, minLength, maxLength)

    private fun randomString(chars: List<Char>, minLength: Int, maxLength: Int): String {
        val length = random.nextInt(minLength, maxLength + 1)
        return List(length) { chars.random(random) }.joinToString("")
    }
}
