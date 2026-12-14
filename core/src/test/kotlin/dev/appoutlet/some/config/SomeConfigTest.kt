package dev.appoutlet.some.config

import dev.appoutlet.some.core.ResolverChain
import dev.appoutlet.some.resolver.SealedClassResolver
import dev.appoutlet.some.resolver.ZoneIdResolver
import dev.appoutlet.some.resolver.ZoneOffsetResolver
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.reflect.typeOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

val String.extensionPropertyForSomeConfigTest: Int
    get() = length

class SomeConfigTest {
    @Test
    fun `SomeConfig with seed produces deterministic results`() {
        val config1 = SomeConfig(seed = 42L)
        val chain1 = ResolverChain(config1.buildResolvers(), config1[NullableStrategy::class])

        val config2 = SomeConfig(seed = 42L)
        val chain2 = ResolverChain(config2.buildResolvers(), config2[NullableStrategy::class])

        val result1 = chain1.resolve(typeOf<Int>())
        val result2 = chain2.resolve(typeOf<Int>())

        assertEquals(result1, result2)
    }

    @Test
    fun `SomeConfig toBuilder creates pre-populated builder`() {
        val config = SomeConfig(
            seed = 99L,
            strategies = mapOf(NullableStrategy::class to NullableStrategy.NeverNull),
        )
        val builder = config.toBuilder()
        val rebuilt = builder.build()

        assertEquals(99L, rebuilt.seed)
    }

    @Test
    fun `SomeConfig toBuilder preserves type factories`() {
        val config = SomeConfig(
            typeFactories = mapOf(typeOf<List<Int>>() to { listOf(1, 2) }),
        )

        val rebuilt = config.toBuilder().build()

        assertEquals(config.typeFactories, rebuilt.typeFactories)
    }

    @Test
    fun `class and reified factories share the same key for a non-generic class`() {
        data class Simple(val text: String)

        val fromClass = buildSomeConfig { factory(Simple::class) { Simple("class") } }
        val fromReified = buildSomeConfig { factory<Simple> { Simple("reified") } }

        assertEquals(typeOf<Simple>(), fromClass.typeFactories.keys.single())
        assertEquals(typeOf<Simple>(), fromReified.typeFactories.keys.single())
    }

    @Test
    fun `SomeConfig toBuilder preserves subtype mappings`() {
        val config = SomeConfig(
            subTypes = mapOf(CharSequence::class to String::class),
        )

        val rebuilt = config.toBuilder().build()

        assertEquals(config.subTypes, rebuilt.subTypes)
    }

    @Test
    fun `SomeConfigBuilder rejects properties without an instance parameter`() {
        val property = String::extensionPropertyForSomeConfigTest

        assertFailsWith<IllegalStateException> {
            SomeConfigBuilder().property(property) { 1 }
        }
    }

    @Test
    fun `zone resolvers handle zone types before SealedClassResolver`() {
        val resolvers = SomeConfig().buildResolvers()

        assertIs<ZoneIdResolver>(resolvers.first { it.canResolve(typeOf<ZoneId>()) })
        assertIs<ZoneOffsetResolver>(resolvers.first { it.canResolve(typeOf<ZoneOffset>()) })
        assertTrue(
            resolvers.indexOfFirst { it is ZoneIdResolver } < resolvers.indexOfFirst { it is SealedClassResolver },
        )
    }

    @Test
    fun `DefaultValueStrategy Random validates probability bounds`() {
        assertEquals(0.5f, DefaultValueStrategy.Random().probability)
        assertFailsWith<IllegalArgumentException> { DefaultValueStrategy.Random(-0.1f) }
        assertFailsWith<IllegalArgumentException> { DefaultValueStrategy.Random(1.1f) }
    }
}
