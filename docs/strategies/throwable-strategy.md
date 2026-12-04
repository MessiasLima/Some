# Throwable Strategy

Controls how `Throwable` and `Exception` values are generated.

This strategy is part of the shared API available through both `some-core` and `some-android`.

## Configuration

`ThrowableStrategy` has two parameters:

- `messageStrategy` — any [`StringStrategy`](string-strategy.md) used to generate the exception message.
- `causeStrategy` — one of `CauseStrategy.Null`, `CauseStrategy.Generate`, or `CauseStrategy.Cause`.

```kotlin
// Default: random message, no cause
some { strategy(ThrowableStrategy()) }

// UUID messages
some { strategy(ThrowableStrategy(messageStrategy = StringStrategy.Uuid)) }

// Attach a generated cause
some { strategy(ThrowableStrategy(causeStrategy = ThrowableStrategy.CauseStrategy.Generate)) }

// Attach a specific cause
some {
    strategy(
        ThrowableStrategy(
            causeStrategy = ThrowableStrategy.CauseStrategy.Cause(IllegalStateException("boom"))
        )
    )
}
```

## Cause strategies

| Cause strategy | Result |
|----------------|--------|
| `CauseStrategy.Null` | The generated exception has no cause. This is the default. |
| `CauseStrategy.Generate` | The generated exception has a simple leaf cause. The leaf cause has no cause of its own. |
| `CauseStrategy.Cause(throwable)` | The provided `throwable` is attached as the cause. |

## Default

| Property | Default value |
|----------|---------------|
| `messageStrategy` | `StringStrategy.Random()` |
| `causeStrategy` | `ThrowableStrategy.CauseStrategy.Null` |

## Affected types

- `kotlin.Throwable`
- `java.lang.Exception`

Both resolve to an `Exception`, since `Exception` is a `Throwable`.

## Example

```kotlin
val exception = some<Exception> {
    strategy(ThrowableStrategy(causeStrategy = ThrowableStrategy.CauseStrategy.Generate))
}

exception.cause // generated leaf throwable
exception.cause?.cause // null
```
