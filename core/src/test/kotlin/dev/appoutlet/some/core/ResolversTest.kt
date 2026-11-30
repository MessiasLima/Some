package dev.appoutlet.some.core

import kotlin.reflect.KType
import kotlin.reflect.typeOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertSame

class ResolversTest {
    @Test
    fun `find caches the first matching resolver`() {
        val resolver = LookupRecordingResolver()
        val lookup = Resolvers(listOf(resolver))

        assertSame(resolver, lookup.find(typeOf<String>()))
        assertSame(resolver, lookup.find(typeOf<String>()))
        assertEquals(listOf(typeOf<String>()), resolver.checkedTypes)
    }

    @Test
    fun `find caches unsupported types`() {
        val resolver = LookupRecordingResolver(supported = { false })
        val lookup = Resolvers(listOf(resolver))

        assertNull(lookup.find(typeOf<String>()))
        assertNull(lookup.find(typeOf<String>()))

        assertEquals(listOf(typeOf<String>()), resolver.checkedTypes)
    }

    @Test
    fun `find preserves first-match-wins ordering`() {
        val first = LookupRecordingResolver(supported = { it == typeOf<Int>() })
        val second = LookupRecordingResolver()
        val lookup = Resolvers(listOf(first, second))

        assertSame(first, lookup.find(typeOf<Int>()))
        assertEquals(listOf(typeOf<Int>()), first.checkedTypes)
        assertEquals(emptyList(), second.checkedTypes)
    }

    @Test
    fun `find keys by the complete type including generics and nullability`() {
        val resolver = LookupRecordingResolver()
        val lookup = Resolvers(listOf(resolver))
        val types = listOf(
            typeOf<List<String>>(),
            typeOf<List<Int>>(),
            typeOf<List<String>?>(),
            typeOf<Set<String>>(),
        )

        types.forEach { assertSame(resolver, lookup.find(it)) }
        types.forEach { assertSame(resolver, lookup.find(it)) }

        assertEquals(types, resolver.checkedTypes)
    }

    @Test
    fun `find does not cache a scan that throws`() {
        val resolver = ThrowingOnceResolver()
        val lookup = Resolvers(listOf(resolver))

        assertFailsWith<IllegalStateException> { lookup.find(typeOf<String>()) }
        assertSame(resolver, lookup.find(typeOf<String>()))

        assertEquals(2, resolver.checkCount)
    }
}

private class LookupRecordingResolver(
    private val supported: (KType) -> Boolean = { true },
) : Resolver {
    val checkedTypes = mutableListOf<KType>()

    override fun canResolve(type: KType): Boolean {
        checkedTypes += type
        return supported(type)
    }

    override fun resolve(type: KType, chain: ResolverChain): Any = "resolved"
}

private class ThrowingOnceResolver : Resolver {
    var checkCount = 0
        private set

    override fun canResolve(type: KType): Boolean {
        checkCount++
        check(checkCount > 1) { "first scan fails" }
        return true
    }

    override fun resolve(type: KType, chain: ResolverChain): Any = "resolved"
}
