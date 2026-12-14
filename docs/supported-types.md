---
icon: lucide/file-type
---
# Supported Types

Some resolves common Kotlin and Java types with zero configuration. Nullable variants (`T?`) are supported everywhere. Use [Nullable Strategy](strategies/nullable-strategy.md) to control when `null` is emitted.

These supported types are part of the shared API consumed through both `some-core` and `some-android`.

For Android-specific support, see [Android](android/index.md).

For Retrofit response support, see [Retrofit2 Integration](retrofit.md).

For types not listed here, register a [custom factory](custom-factories.md) or ship a [custom resolver](custom-resolvers.md).

## Reference

| Type | Usage | Notes |
|------|-------|-------|
| **Primitives** | | |
| `String` | `some<String>()` | See [String Strategy](strategies/string-strategy.md) |
| `Int` | `some<Int>()` | |
| `Long` | `some<Long>()` | |
| `Double` | `some<Double>()` | |
| `Float` | `some<Float>()` | See [Float Strategy](strategies/float-strategy.md) |
| `Boolean` | `some<Boolean>()` | |
| `Char` | `some<Char>()` | |
| `Byte` | `some<Byte>()` | |
| `Short` | `some<Short>()` | |
| `Number` | `some<Number>()` | Resolves to a random concrete numeric type (`Int`, `Long`, `Double`, `Float`, or `Short`) |
| **Standard Library** | | |
| `kotlin.uuid.Uuid` | `some<Uuid>()` | Requires `@OptIn(ExperimentalUuidApi::class)` |
| `java.util.UUID` | `some<UUID>()` | |
| `java.util.Optional<T>` | `some<Optional<String>>()` | See [Nullable Strategy](strategies/nullable-strategy.md) |
| `kotlin.time.Duration` | `some<Duration>()` | |
| `java.time.Duration` | `some<java.time.Duration>()` | |
| `kotlin.time.Instant` | `some<Instant>()` | See [DateTime Strategy](strategies/date-time-strategy.md) |
| `java.time.Instant` | `some<java.time.Instant>()` | See [DateTime Strategy](strategies/date-time-strategy.md) |
| `java.math.BigDecimal` | `some<BigDecimal>()` | |
| `java.math.BigInteger` | `some<BigInteger>()` | |
| `java.time.LocalDate` | `some<LocalDate>()` | See [DateTime Strategy](strategies/date-time-strategy.md) |
| `java.time.LocalDateTime` | `some<LocalDateTime>()` | See [DateTime Strategy](strategies/date-time-strategy.md) |
| `java.time.ZonedDateTime` | `some<ZonedDateTime>()` | See [DateTime Strategy](strategies/date-time-strategy.md) |
| `java.time.ZoneId` | `some<ZoneId>()` | Random available JVM zone |
| `java.time.ZoneOffset` | `some<ZoneOffset>()` | Random offset between `-18:00` and `+18:00` |
| `java.util.Date` | `some<Date>()` | See [DateTime Strategy](strategies/date-time-strategy.md) |
| `java.net.URL` | `some<URL>()` | See [URL Strategy](strategies/url-strategy.md) |
| `java.net.URI` | `some<URI>()` | See [URL Strategy](strategies/url-strategy.md) |
| `java.lang.Exception` | `some<Exception>()` | See [Throwable Strategy](strategies/throwable-strategy.md) |
| `java.lang.Throwable` | `some<Throwable>()` | See [Throwable Strategy](strategies/throwable-strategy.md) |
| **Collections** | | |
| `List<T>` | `some<List<String>>()` | See [Collection Strategy](strategies/collection-strategy.md) |
| `MutableList<T>` | `some<MutableList<Int>>()` | |
| `Set<T>` | `some<Set<String>>()` | |
| `MutableSet<T>` | `some<MutableSet<String>>()` | |
| `Map<K, V>` | `some<Map<String, Int>>()` | |
| `MutableMap<K, V>` | `some<MutableMap<String, Int>>()` | |
| `Array<T>` | `some<Array<String>>()` | |
| **Retrofit** | | |
| `retrofit2.Response<T>` | `some<Response<User>>()` | Requires `some-retrofit` and Retrofit |
| **Android & Compose** | | |
| Android framework | `some<Uri>()`, `some<Rect>()`, ... | See [Android](android/index.md) |
| Jetpack Compose | `some<Dp>()`, `some<Offset>()`, ... | See [Compose](android/compose.md) |
| **Kotlin constructs** | | |
| Data classes | `some<MyDataClass>()` | |
| Sealed classes/interfaces | `some<MySealed>()` | Random subclass, including `object` variants |
| Enums | `some<MyEnum>()` | Random constant |
| Value classes | `some<MyValue>()` | Unwraps to the underlying type |
| Object singletons | `some<MyObject>()` | Returns the singleton instance |
| Generics | `some<Box<User>>()` | Recursively resolves type arguments |

## Custom types

Classes that don't have a primary constructor, require special construction logic, or are third-party types need a custom type factory:

```kotlin
data class Email(val value: String)

someSetup {
    factory(Email::class) { Email("user${random.nextInt(1000)}@example.com") }
}
```

See [Type and Property Factories](custom-factories.md) for more.

For library authors or application developers who want to bundle resolver logic for a custom type, see [Custom Resolvers](custom-resolvers.md) to learn about `ResolverProvider`.
