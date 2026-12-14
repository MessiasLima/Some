package dev.appoutlet.some.config

/**
 * Strategy for generating [java.net.URL] values.
 *
 * Every generated URL is absolute and has a non-empty host. The strategy only selects the scheme.
 *
 * Available strategies:
 * - [Random] – generates URLs with any scheme from `[http, https, file]` (default)
 * - [Http] – generates only `http://...` URLs
 * - [Https] – generates only `https://...` URLs
 * - [File] – generates only `file://...` URLs
 *
 * Example usage:
 * ```kotlin
 * someSetup {
 *     strategy(UrlStrategy.Https)
 * }
 * ```
 */
sealed interface UrlStrategy : Strategy {
    override val key get() = UrlStrategy::class

    /**
     * Generates URLs with a random scheme from `[http, https, file]`.
     */
    data object Random : UrlStrategy

    /**
     * Generates only `http://...` URLs.
     */
    data object Http : UrlStrategy

    /**
     * Generates only `https://...` URLs.
     */
    data object Https : UrlStrategy

    /**
     * Generates only `file://...` URLs.
     */
    data object File : UrlStrategy

    companion object {
        /**
         * The default URL strategy.
         */
        val default: UrlStrategy get() = Random
    }
}
