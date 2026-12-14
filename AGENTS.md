# AGENTS.md - Coding Agent Instructions for "some"

## Project Overview

"some" is a Kotlin test data generation library that creates random instances of data classes,
sealed classes/interfaces, collections, and primitive types. It uses a resolver chain pattern
where each Resolver handles specific types.

**Tech Stack:**
- Kotlin (JVM)
- Gradle (Kotlin DSL)
- JUnit 5 (via kotlin-test)
- kotlin-reflect for runtime type introspection

---

## Useful Commands

```bash
# Run all tests
./gradlew test

# Run a single test class
./gradlew test --tests "*IntResolverTest"

# Run a single test method (use full method name with backticks escaped)
./gradlew test --tests "*IntResolverTest.IntResolver generates int values"

# Run tests in a specific package
./gradlew test --tests "dev.appoutlet.some.resolver.*"

# Run tests with fresh execution (ignore cache)
./gradlew test --rerun-tasks

# Check the public API of every published module against its committed dump
./gradlew checkKotlinAbi

# Regenerate the API dumps after an intended public API change
./gradlew updateKotlinAbi
```

### Public API dumps

Every published module has a committed dump of its public API in `<module>/api/<module>.api`. CI runs
`checkKotlinAbi` on every pull request and before every release, and fails when the public API differs from the dump.

- After an **intended** public API change (adding, removing or changing a public or `@PublishedApi` declaration),
  run `./gradlew updateKotlinAbi` and commit the updated `.api` files with the change. Reviewers check the dump diff.
- If `checkKotlinAbi` fails and you did not mean to change the public API, fix the code (usually a missing
  `internal`) instead of updating the dump.
- Kotlin/JVM modules use KGP's built-in ABI validation (configured in the root `build.gradle.kts`). The `android`
  module uses the `dev.appoutlet.some.android-abi-validation` plugin in `build-logic/`, because KGP's ABI validation
  does not support AGP's built-in Kotlin yet. It dumps the `release` variant with the same ABI tools.
- `inline reified` functions are not part of the binary ABI, so they do not appear in dumps (`kotest.api` is empty
  for this reason). Changes to them are not caught by `checkKotlinAbi`, so review them by hand.

---

## Project Structure

The project is split into Gradle modules:

- `core` — Main library (`some-core`)
- `android` — Android integration (`some-android`)
- `kotest` — Kotest property-based testing integration (`some-kotest`)

Published artifacts are intended to be used as follows:

- `some-core` — Base `some` / `someSetup` API for Java and Kotlin/JVM projects
- `some-android` — Android artifact that re-exports the core API, so consumers should not add `some-core` separately
- `some-kotest` — Kotest `Arb` integration that should be added alongside either `some-core` or `some-android`

Documentation pages are under `docs/` and the site config is in `zensical.toml`.
---

## Code Style Guidelines

### File Organization
- **One class per file** - Each resolver, exception, and config class has its own file
- **File name matches class name** - `IntResolver.kt` contains `class IntResolver`
- **Package structure mirrors functionality** - resolvers in `resolver/`, config in `config/`

### Public API
- **Built-in resolvers are `internal`** in every module (`core`, `android`, `retrofit`). Only `ResolverProvider`
  implementations stay public, because `ServiceLoader` instantiates them.
- Keep internals (caches, logging, resolver sets, config plumbing) `internal`. A public inline function that needs an
  internal goes through a `@PublishedApi internal` helper, as `Some.kt` does.
- Tests outside `core` build a `StrategyProvider` with `strategyProviderOf(...)` and a chain with
  `ResolverChain(listOf(...), nullableStrategy)`.

### Naming Conventions
- **Resolvers**: `{Type}Resolver` (e.g., `IntResolver`, `ListResolver`)
- **Kotlin vs Java types**: Prefix with language (e.g., `KotlinDurationResolver`, `JavaDurationResolver`)

### Strategy Registration Pattern
Strategies are registered via `SomeConfigBuilder.strategy()` (for strategies) and `SomeConfigBuilder.factory()` (for type factories):

```kotlin
someSetup {
    // Strategy registration - overrides generation behavior
    strategy(NullableStrategy.NeverNull)
    strategy(StringStrategy.Uuid)
    strategy(CollectionStrategy(5..10))

    // Factory registration - overrides type resolution
    factory(String::class) { "fixed-value" }
}
```

Resolvers receive only the strategy they need (nullable, falling back to the strategy default).
Custom factories access strategies through `FixtureContext.strategyProvider` using the idiomatic `get()` extension:

```kotlin
factory(MyType::class) {
    val strategy = strategyProvider.get<StringStrategy>()
    MyType(strategy is StringStrategy.Readable)
}
```

### Type Detection Pattern
**Always use `typeOf<T>()` for exact type matching**, not `toString().contains()`:
```kotlin
// CORRECT
override fun canResolve(type: KType): Boolean = type == typeOf<Int>()

// WRONG - unreliable, causes false positives
override fun canResolve(type: KType): Boolean = type.toString().contains("Int")
```

### Test Pattern for Resolvers
Each resolver should have 3+ tests:
```kotlin
class MyTypeResolverTest {
    @Test
    fun `MyTypeResolver generates MyType values`() {
        val resolver = MyTypeResolver(strategyProviderOf(MyStrategy()), Random.Default)
        val result = resolver.resolve(typeOf<MyType>(), defaultTestChain)
        assertIs<MyType>(result)
    }
    
    @Test
    fun `MyTypeResolver canResolve detects MyType type`() {
        val resolver = MyTypeResolver(random = Random.Default)
        assertTrue(resolver.canResolve(typeOf<MyType>()))
    }
    
    @Test
    fun `MyTypeResolver rejects non-MyType types`() {
        val resolver = MyTypeResolver(random = Random.Default)
        assertFalse(resolver.canResolve(typeOf<String>()))
        assertFalse(resolver.canResolve(typeOf<Int>()))
    }
}
```

### Error Handling
- Use custom exceptions in `dev.appoutlet.some.exception` package
- Exception classes extend `Exception` with descriptive messages

### Resolver Registration Order (in SomeConfig)
Order matters - first match wins:
1. CustomTypeFactoryResolver (user overrides)
2. NullableResolver
3. ObjectResolver, EnumResolver, ZoneIdResolver, ZoneOffsetResolver, SealedClassResolver, ValueClassResolver
   - **JDK types that are `sealed` on some JDK versions** (e.g. `java.time.ZoneId` on JDK 25) must be resolved
     *before* SealedClassResolver, or it picks a JDK-internal subclass that the module system won't let us construct.
4. Primitive resolvers (String, Int, Long, etc.)
5. **Kotlin native types FIRST** (KotlinUuidResolver, KotlinInstantResolver, KotlinDurationResolver, ... and so)
6. **Java types SECOND** (JavaUuidResolver, JavaInstantResolver, JavaDurationResolver, ... and so)
7. Collection resolvers (List, Set, Map, Array)
8. ClassResolver (fallback for classes with constructors)
