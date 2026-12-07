# ZonedDateTime Strategy

!!! warning "Deprecated"

    `ZonedDateTimeStrategy` is deprecated. Use [DateTime Strategy](date-time-strategy.md), which applies the same
    time windows to every built-in date and time type, and register a `ZoneId` factory to pin the zone.

`ZonedDateTimeStrategy` still works for `java.time.ZonedDateTime`. When it is registered, it takes precedence over `DateTimeStrategy` for `ZonedDateTime` values.

## Migrating

| `ZonedDateTimeStrategy` | Replacement |
|-------------------------|-------------|
| `Default` | `DateTimeStrategy.Default` |
| `NearPast` | `DateTimeStrategy.NearPast` |
| `NearFuture` | `DateTimeStrategy.NearFuture` |
| `DistantPast` | `DateTimeStrategy.DistantPast` |
| `DistantFuture` | `DateTimeStrategy.DistantFuture` |
| `Range(min, max)` | `DateTimeStrategy.Range(min, max)` |
| `Range(min, max, zoneId)` | `DateTimeStrategy.Range(min, max)` plus `factory(ZoneId::class) { zoneId }` |

Before:

```kotlin
someSetup {
    strategy(
        ZonedDateTimeStrategy.Range(
            min = Instant.parse("2024-01-01T00:00:00Z"),
            max = Instant.parse("2024-12-31T23:59:59Z"),
            zoneId = ZoneId.of("Europe/London"),
        )
    )
}
```

After:

```kotlin
someSetup {
    strategy(
        DateTimeStrategy.Range(
            min = Instant.parse("2024-01-01T00:00:00Z"),
            max = Instant.parse("2024-12-31T23:59:59Z"),
        )
    )
    factory(ZoneId::class) { ZoneId.of("Europe/London") }
}
```

## Behaviour change after 0.6.0

`ZonedDateTimeStrategy.Default` now generates values from `1970-01-01T00:00:00Z` to `2100-01-01T00:00:00Z`, like `DateTimeStrategy.Default`. It previously covered the full `Instant` range, which made `toInstant().toEpochMilli()` overflow for almost every value.
