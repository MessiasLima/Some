# DateTime Strategy

Controls the time window of every generated date and time value:

- `java.time.Instant`
- `kotlin.time.Instant`
- `java.time.LocalDate`
- `java.time.LocalDateTime`
- `java.time.ZonedDateTime`
- `java.util.Date`

This strategy is part of the shared API available through both `some-core` and `some-android`.

`LocalDate` and `LocalDateTime` are derived from the generated instant in UTC. Values have second precision, and both bounds of every window are inclusive.

## Variants

### `Default`

Generates values from `1970-01-01T00:00:00Z` to `2100-01-01T00:00:00Z`.

```kotlin
some {
    strategy(DateTimeStrategy.Default)
}
```

This is the default strategy. The window doesn't depend on the current time, so a seeded configuration always produces the same values. Every value can be converted to epoch milliseconds, so `Instant.toEpochMilli()` and similar APIs never overflow.

The bounds are available as `DateTimeStrategy.Default.min` and `DateTimeStrategy.Default.max`.

### `NearPast`

Generates values from 10 years before now until now.

```kotlin
some {
    strategy(DateTimeStrategy.NearPast)
}
```

Use it for recent historical data, such as imported records, audit events or recently completed jobs.

### `NearFuture`

Generates values from now until 10 years after now.

```kotlin
some {
    strategy(DateTimeStrategy.NearFuture)
}
```

Use it for bookings, scheduled notifications, expiry dates or other forward-looking values.

### `DistantPast`

Generates values from `Instant.MIN` until now.

```kotlin
some {
    strategy(DateTimeStrategy.DistantPast)
}
```

### `DistantFuture`

Generates values from now until `Instant.MAX`.

```kotlin
some {
    strategy(DateTimeStrategy.DistantFuture)
}
```

!!! warning "Values outside the epoch millisecond range"

    `DistantPast` and `DistantFuture` reach years around ±1,000,000,000, so `Instant.toEpochMilli()` throws
    `ArithmeticException` for most of their values. Use them only when your code is meant to handle such dates.
    `LocalDate` and `LocalDateTime` are limited to the range they can represent, and `java.util.Date` is limited
    to the epoch millisecond range.

### `Range`

Generates values between a custom `min` and `max` `Instant`.

```kotlin
some {
    strategy(
        DateTimeStrategy.Range(
            min = Instant.parse("2024-01-01T00:00:00Z"),
            max = Instant.parse("2024-12-31T23:59:59Z"),
        )
    )
}
```

Use `Range` when your test should stay inside a business window such as a quarter, a release cycle or a reporting period.

`Range` throws `IllegalArgumentException` when `min` is after `max`.

## Zone of `ZonedDateTime`

`ZonedDateTime` values use a random available JVM `ZoneId`. To pin the zone, register a `ZoneId` factory:

```kotlin
val fixtures = someSetup {
    strategy(
        DateTimeStrategy.Range(
            min = Instant.parse("2024-01-01T00:00:00Z"),
            max = Instant.parse("2024-12-31T23:59:59Z"),
        )
    )
    factory(ZoneId::class) { ZoneId.of("Europe/London") }
}

val startedAt: ZonedDateTime = fixtures()
```

## Summary table

| Strategy | Behaviour |
|----------|-----------|
| `Default` | From `1970-01-01T00:00:00Z` to `2100-01-01T00:00:00Z` (default) |
| `NearPast` | From 10 years before now until now |
| `NearFuture` | From now until 10 years after now |
| `DistantPast` | From `Instant.MIN` until now |
| `DistantFuture` | From now until `Instant.MAX` |
| `Range(min, max)` | Custom inclusive range |
