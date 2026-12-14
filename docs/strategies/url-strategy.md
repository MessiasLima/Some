# URL Strategy

Controls which scheme is used when generating `java.net.URL` values.

This strategy is part of the shared API available through both `some-core` and `some-android`.

Every generated URL is absolute and has a non-empty host and path, for example `https://k3fqz.io/ab/x9q2?pk=lm1#frag`. HTTP and HTTPS URLs may also carry a query string and a fragment. No connection is ever opened to a generated URL.

## Variants

### `Random`

Picks a scheme from `http`, `https` and `file` for each URL. This is the default.

```kotlin
// e.g., "http://abcd.io/xy/zt", "file://qwe.dev/docs"
some<URL> { strategy(UrlStrategy.Random) }
```

### `Http`

Generates only `http://...` URLs.

```kotlin
some<URL> { strategy(UrlStrategy.Http) }
```

### `Https`

Generates only `https://...` URLs.

```kotlin
some<URL> { strategy(UrlStrategy.Https) }
```

### `File`

Generates only `file://...` URLs. File URLs never include a query string or fragment.

```kotlin
some<URL> { strategy(UrlStrategy.File) }
```

## Summary table

| Strategy | Behaviour |
|----------|-----------|
| `Random` | Random scheme from `http`, `https` and `file` (default) |
| `Http` | `http://` URLs only |
| `Https` | `https://` URLs only |
| `File` | `file://` URLs only |

## Affected types

- `java.net.URL`

For `android.net.Uri`, see [Uri](../android/uri.md).
