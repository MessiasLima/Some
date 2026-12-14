---
icon: lucide/settings
---
# Configuration

Some works with no configuration, but every generation call can be customized when a test needs deterministic output, different null behavior, constrained collections, or custom factories.

Configuration is written inside `some {}` or `someSetup {}` blocks. Register strategies or factories in the block:

```kotlin
val user = some<User> {
    seed = 12345L
    strategy(StringStrategy.Readable)
    strategy(NullableStrategy.NeverNull)
    factory(Email::class) { Email("test@example.com") }
}
```

## One-Off Configuration

Use `some<T> { ... }` when a configuration only applies to one generated value.

```kotlin
val user = some<User> {
    strategy(NullableStrategy.AlwaysNull)
    strategy(StringStrategy.Readable)
}
```

Inline configuration does not change the defaults used by later `some<T>()` calls.

## Reusable Configuration

Use `someSetup { ... }` when many generated values should share the same configuration.

```kotlin
val some = someSetup {
    seed = 12345L
    strategy(StringStrategy.Uuid)
    strategy(CollectionStrategy(3..7))
}

val user = some<User>()
val order = some<Order>()
```

This is useful in test suites where several fixtures should follow the same rules.

## Building blocks

The configuration DSL is intentionally small:

| Setting | Purpose |
|---------|---------|
| `seed = ...` | Reproduce the same generated values for an unchanged setup ([what a seed guarantees](#what-a-seed-guarantees)) |
| `strategy(...)` | Override how a built-in type is generated |
| `factory(...)` | Override generation for a class or an exact type |
| `subType(...)` | Force a specific concrete subtype when a supertype is requested |
| `property(...)` | Override generation for one constructor property |

## Per-Call Overrides

Reusable configurations can be overridden for a single call. The base instance is copied before the override is applied, so later calls still use the original setup.

```kotlin
val baseSome = someSetup {
    strategy(NullableStrategy.NeverNull)
    strategy(StringStrategy.Readable)
}

val result: Person = baseSome {
    strategy(NullableStrategy.AlwaysNull)
}

// baseSome still uses NeverNull and Readable strings
val stillNeverNull: Person = baseSome()
```

## Reproducible Data

Set `seed` when a test should produce predictable values.

```kotlin
val some1 = someSetup { seed = 12345L }
val some2 = someSetup { seed = 12345L }

some1<User>() == some2<User>()  // true
```

Without a seed, values can vary between runs.

### What a seed guarantees

A seed makes generation predictable for a fixed setup only: the same seed, the same Some version and the same code
produce the same values in the same order. Use it to rerun a failing test and get back the exact data that broke it.

A seed does **not** keep values stable when anything changes. Any of the following can change the values a seed
produces:

- **Upgrading Some**, including patch and minor releases. A resolver may start using a different range, string
  length or default.
- **Changing the generated classes**, for example adding, removing or reordering constructor parameters.
- **Changing the test code**, for example adding a strategy, factory or property override, or calling the same
  `someSetup` instance in a different order or with an extra call before an existing one. Calls on one instance share
  a single random source, so each call shifts the values of the calls after it.
- **Upgrading Kotlin or the JDK**. Kotlin only guarantees the same `Random(seed)` sequence within one runtime
  version, and the JDK decides which time zones exist.

Do not snapshot seeded output or hard-code values copied from it. Assert on properties of the generated data instead,
and pin the values a test depends on with `factory(...)` or `property(...)`.

## Related Docs

- Use [Strategies](strategies/index.md) for the built-in defaults and strategy behavior.
- Use [Supported Types](supported-types.md) for the shared type coverage.
- Use [Type and Property Factories](custom-factories.md) for custom generation rules.
- Use [Android](android/index.md) or [Kotest integration](kotest.md) when you need platform-specific dependency guidance.
