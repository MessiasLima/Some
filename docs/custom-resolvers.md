---
icon: lucide/puzzle
---
# Custom Resolvers

Some discovers custom `Resolver` implementations at runtime through Java's `ServiceLoader` mechanism. This lets you extend Some with support for domain-specific, third-party, or internal application types **without requiring every consumer to write configuration code**.

If you only need to override how a single type is generated in your own tests, a [custom factory](custom-factories.md) is simpler. Use a custom resolver when you are **building a library** that others will depend on, **adding support for internal types in your own application**, or when the type needs its own resolution logic that delegates to the resolver chain.

The `some-android` module is a complete working example: it ships a `ResolverProvider`, several resolvers, a strategy, and the `META-INF/services` descriptor that registers them.

## How it works

Some defines the `ResolverProvider` service-provider interface in `core/src/main/kotlin/dev/appoutlet/some/core/ResolverProvider.kt`. Providers are discovered at runtime with `ServiceLoader.load(ResolverProvider::class.java)`. Discovery runs once per process and the provider instances are cached for the lifetime of the process, so every configuration built afterwards reuses them instead of rescanning the classpath. Each provider returns a list of `Resolver` instances that are inserted into the resolver chain.

The resolver chain order is:

1. **Custom type factories** — explicit user factories registered with `factory()`.
2. **Nullable resolver** — handles nullable wrappers before concrete types.
3. **Discovered resolvers** — contributed by `ResolverProvider` implementations.
4. **Built-in resolvers** — standard types like `String`, `Int`, `List`, etc.
5. **Class resolver** — fallback for data classes and other constructable types.

Because discovered resolvers sit between nullable handling and built-in resolvers, a third-party resolver for `String` would take precedence over the built-in `StringResolver`, while still allowing a user-registered type factory to override everything.

Misbehaving providers are silently skipped. If a provider throws during discovery or resolver creation, Some continues with the remaining providers and built-in chain. A provider that fails to load stays out of the cached list, so the remaining providers keep working.

Because provider instances are cached per process and reused across configurations, `createResolvers` may be called more than once, including concurrently. Keep providers stateless or thread-safe; do not cache resolvers or mutable state on the provider itself, since resolvers must bind to the strategies and random source supplied to each `createResolvers` call.

## The interfaces

Both interfaces live in `core/src/main/kotlin/dev/appoutlet/some/core`:

```kotlin
interface Resolver {
    fun canResolve(type: KType): Boolean
    fun resolve(type: KType, chain: ResolverChain): Any?
}

interface ResolverProvider {
    fun createResolvers(
        strategyProvider: StrategyProvider,
        random: Random,
    ): List<Resolver>
}
```

- Use `typeOf<T>()` for exact type matching. Avoid `type.toString().contains(...)` — it can cause false positives.
- `canResolve` must be deterministic for a fixed configuration: the result is cached per `KType`.
- `resolve` returns the generated value. Delegate nested type resolution to `chain.resolve(type)` when needed.
- `createResolvers` receives the `StrategyProvider` and `Random` of the current configuration, so every contributed resolver stays consistent with the rest of the chain.

## Resolving a type: `UriResolver`

`android/src/main/java/dev/appoutlet/some/android/resolver/UriResolver.kt` shows how a contributed resolver connects the requested type, its strategy, and the shared random source:

```kotlin
internal class UriResolver(
    strategyProvider: StrategyProvider,
    private val random: Random
) : Resolver {
    private val uriStrategy = strategyProvider.get<UriStrategy>() ?: UriStrategy.default

    override fun canResolve(type: KType): Boolean = type == typeOf<Uri>()

    override fun resolve(type: KType, chain: ResolverChain): Any {
        val scheme = when (uriStrategy) {
            is UriStrategy.Random -> ALLOWED_SCHEMES.random(random)
            is UriStrategy.Content -> CONTENT_SCHEME
            is UriStrategy.File -> FILE_SCHEME
            is UriStrategy.Url -> HTTPS_SCHEME
        }

        // Builds the rest of the URI from random host, path, query, and fragment.
        return Uri.parse("$scheme://...")
    }
}
```

The snippet is trimmed; the full implementation also generates host, path, query, and fragment before calling `Uri.parse`. The strategy is fetched once in the constructor and falls back to its default, so the resolver behaves sensibly when no strategy is registered.

Keep resolvers `internal`. `ServiceLoader` only instantiates the `ResolverProvider`, so the provider is the only class that has to be public. Internal resolvers keep your library's public API small, and you can change them without breaking consumers.

## Contributing resolvers: `AndroidResolverProvider`

`android/src/main/java/dev/appoutlet/some/android/AndroidResolverProvider.kt` returns every Android resolver, passing the `StrategyProvider` only to the resolvers that need a strategy:

```kotlin
class AndroidResolverProvider : ResolverProvider {
    override fun createResolvers(
        strategyProvider: StrategyProvider,
        random: Random
    ): List<Resolver> {
        return listOf(
            BundleResolver(random),
            ColorResolver(random),
            // ...
            UriResolver(strategyProvider, random),
            UserHandleResolver(random),
            // ...
        )
    }
}
```

## Registering the provider

Some discovers providers through the standard `ServiceLoader` descriptor. The Android module ships `android/src/main/resources/META-INF/services/dev.appoutlet.some.core.ResolverProvider`, which contains:

```
dev.appoutlet.some.android.AndroidResolverProvider
```

For your own library, create `META-INF/services/dev.appoutlet.some.core.ResolverProvider` under `src/main/resources` with the fully qualified name of your provider. Some discovers it automatically at runtime.

### Using @AutoService

Instead of maintaining the descriptor file manually, you can apply the [autoservice-ir](https://github.com/joshfriend/autoservice-ir) compiler plugin and annotate the provider class with `@AutoService` from `com.fueledbycaffeine.autoservice`. The plugin generates the descriptor at compile time.

```kotlin
plugins {
    id("com.fueledbycaffeine.autoservice") version "0.1.5"
}
```

## Custom strategies

A strategy is any class that implements the `Strategy` marker interface and provides a `key` property. `UriStrategy` in `android/src/main/java/dev/appoutlet/some/android/strategy/UriStrategy.kt` is a real example:

```kotlin
sealed interface UriStrategy : Strategy {
    override val key get() = UriStrategy::class

    data object Random : UriStrategy
    data object Content : UriStrategy
    data object File : UriStrategy
    data object Url : UriStrategy

    companion object {
        val default: UriStrategy get() = Random
    }
}
```

Register it like any built-in strategy:

```kotlin
someSetup {
    strategy(UriStrategy.Url)
}
```

`UriResolver` retrieves it with `strategyProvider.get<UriStrategy>() ?: UriStrategy.default` and picks the scheme from the active variant. This is the same pattern used by the built-in strategies in `core/src/main/kotlin/dev/appoutlet/some/config`.

## Delegating to the resolver chain

`resolve` can call `chain.resolve(type)` to let the rest of the chain generate nested values instead of constructing everything by hand. `ValueClassResolver` in `core/src/main/kotlin/dev/appoutlet/some/resolver/ValueClassResolver.kt` uses this to generate the underlying value of a value class before invoking its constructor.

Use delegation whenever your custom type wraps other types that Some already knows how to generate.

## Testing your resolver

Some's public API has two building blocks for unit tests, so you don't need a full `someSetup { ... }`:

- `ResolverChain(resolvers, nullableStrategy)` builds a chain from a list of resolvers. Pass stubs for the nested types your resolver delegates to.
- `strategyProviderOf(vararg strategies)` builds a `StrategyProvider` that returns the given strategies. With no arguments, every lookup returns `null`, so the resolver uses its default strategy.

```kotlin
class StubResolver(private val type: KType, private val value: Any) : Resolver {
    override fun canResolve(type: KType): Boolean = type == this.type
    override fun resolve(type: KType, chain: ResolverChain): Any = value
}

class PairResolverTest {
    @Test
    fun `PairResolver delegates both generic types to the chain`() {
        val chain = ResolverChain(
            listOf(StubResolver(typeOf<String>(), "first"), StubResolver(typeOf<Int>(), 42)),
            NullableStrategy.NullOnCircularReference,
        )

        val result = PairResolver(Random.Default).resolve(typeOf<Pair<String, Int>>(), chain)

        assertEquals("first" to 42, result)
    }

    @Test
    fun `UriResolver uses the registered strategy`() {
        val resolver = UriResolver(strategyProviderOf(UriStrategy.Url), Random.Default)

        val uri = resolver.resolve(typeOf<Uri>(), ResolverChain(emptyList(), null)) as Uri

        assertEquals("https", uri.scheme)
    }
}
```

`strategyProviderOf` is also the easiest way to test a provider: `MyResolverProvider().createResolvers(strategyProviderOf(), Random.Default)`.

## Custom factories vs. custom resolvers

| | Custom factory | Custom resolver |
|---|---|---|
| **Registered by** | Test code via `factory()` or `property()` | `ServiceLoader` (library or app module) |
| **Priority** | Highest — always wins | Between nullable and built-in |
| **Access to chain** | No (direct value construction) | Yes (can delegate via `chain.resolve`) |
| **Access to strategies** | Via `FixtureContext.strategyProvider` | Via `StrategyProvider` parameter |
| **Best for** | One-off overrides in test suites | Reusable extensions, internal app types, libraries |

## Error handling

If a `ResolverProvider` throws during discovery or resolver creation, Some catches the error and continues with the remaining providers. The built-in resolver chain is always available as a fallback. This means your application will still work even if an extension fails to load.
