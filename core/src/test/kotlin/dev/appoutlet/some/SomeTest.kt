package dev.appoutlet.some

import dev.appoutlet.some.config.SomeConfig
import dev.appoutlet.some.core.Resolver
import dev.appoutlet.some.core.ResolverChain
import dev.appoutlet.some.exception.SomeUnresolvableTypeException
import kotlin.random.Random
import kotlin.reflect.KType
import kotlin.reflect.typeOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SomeTest {
    @Test
    fun `repeated generation reuses the resolver lookup`() {
        val resolver = CountingResolver()
        val some = Some(listOf(resolver), Random.Default, SomeConfig())

        assertEquals("resolved", some.some<String>())
        assertEquals("resolved", some.some<String>())

        assertEquals(listOf(typeOf<String>()), resolver.checkedTypes)
        assertEquals(2, resolver.resolveCount)
    }

    @Test
    fun `separate generators keep resolver lookups isolated`() {
        val firstResolver = CountingResolver()
        val secondResolver = CountingResolver()
        val first = Some(listOf(firstResolver), Random.Default, SomeConfig())
        val second = Some(listOf(secondResolver), Random.Default, SomeConfig())

        first.some<String>()
        first.some<String>()
        second.some<String>()
        second.some<String>()

        assertEquals(1, firstResolver.checkedTypes.size)
        assertEquals(1, secondResolver.checkedTypes.size)
    }

    @Test
    fun `repeated unsupported type reuses the negative lookup`() {
        val resolver = CountingResolver(supported = false)
        val some = Some(listOf(resolver), Random.Default, SomeConfig())

        assertFailsWith<SomeUnresolvableTypeException> { some.some<String>() }
        assertFailsWith<SomeUnresolvableTypeException> { some.some<String>() }

        assertEquals(listOf(typeOf<String>()), resolver.checkedTypes)
    }

    @Test
    fun `configuration overrides use freshly built resolvers`() {
        val some = Some(listOf(CountingResolver()), Random.Default, SomeConfig())

        val fixed = some<String> { factory(String::class) { "fixed" } }

        assertEquals("fixed", fixed)
    }
}

private class CountingResolver(
    private val supported: Boolean = true,
) : Resolver {
    val checkedTypes = mutableListOf<KType>()
    var resolveCount = 0
        private set

    override fun canResolve(type: KType): Boolean {
        checkedTypes += type
        return supported
    }

    override fun resolve(type: KType, chain: ResolverChain): Any {
        resolveCount++
        return "resolved"
    }
}
