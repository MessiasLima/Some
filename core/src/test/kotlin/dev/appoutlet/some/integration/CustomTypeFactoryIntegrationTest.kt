package dev.appoutlet.some.integration

import dev.appoutlet.some.config.NullableStrategy
import dev.appoutlet.some.some
import dev.appoutlet.some.someSetup
import kotlin.reflect.KTypeProjection
import kotlin.reflect.full.createType
import kotlin.reflect.typeOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class CustomTypeFactoryIntegrationTest {
    @Test
    fun `custom type factory overrides built-in resolver`() {
        val customSome = someSetup {
            factory(String::class) { "custom-value" }
        }

        data class Simple(val text: String)
        val result: Simple = customSome.some<Simple>()
        assertEquals("custom-value", result.text)
    }

    @Test
    fun `reified type factory applies only to the exact generic type`() {
        val customSome = someSetup {
            factory<List<Int>> { listOf(1, 2, 3) }
        }

        assertEquals(listOf(1, 2, 3), customSome.some<List<Int>>())

        val strings: List<String> = customSome.some()
        assertNotEquals<List<Any>>(listOf(1, 2, 3), strings)
    }

    @Test
    fun `class factory and reified factory both work for the same class`() {
        data class Simple(val text: String)

        val classFactory = someSetup {
            factory(Simple::class) { Simple("class-factory") }
        }
        val reifiedFactory = someSetup {
            factory<Simple> { Simple("reified-factory") }
        }

        assertEquals("class-factory", classFactory.some<Simple>().text)
        assertEquals("class-factory", classFactory.some<Simple?>()?.text)
        assertEquals("reified-factory", reifiedFactory.some<Simple>().text)
        assertEquals("reified-factory", reifiedFactory.some<Simple?>()?.text)
    }

    @Test
    fun `class factory and reified factory both work for a generic class`() {
        val classFactory = someSetup {
            factory(List::class) { listOf("class-factory") }
        }
        val reifiedFactory = someSetup {
            factory<List<Int>> { listOf(1) }
        }

        assertEquals(listOf("class-factory"), classFactory.some<List<String>>())
        assertEquals(listOf("class-factory"), classFactory.some<List<Int>>() as List<*>)
        assertEquals(listOf(1), reifiedFactory.some<List<Int>>())
        assertNotEquals<List<Any>>(listOf(1), reifiedFactory.some<List<String>>())
    }

    @Test
    fun `both registration forms can be used in the same setup`() {
        data class Simple(val text: String, val numbers: List<Int>)

        val customSome = someSetup {
            factory(String::class) { "class-factory" }
            factory<List<Int>> { listOf(7) }
        }

        val result = customSome.some<Simple>()
        assertEquals("class-factory", result.text)
        assertEquals(listOf(7), result.numbers)
    }

    @Test
    fun `type factory applies to a nullable request through the non-null fallback`() {
        val customSome = someSetup {
            factory<List<Number>> { listOf<Number>(1, 2) }
        }

        assertEquals(listOf<Number>(1, 2), customSome.some<List<Number>?>())
    }

    @Test
    fun `exact nullable type factory bypasses the nullable strategy`() {
        val customSome = someSetup {
            strategy(NullableStrategy.AlwaysNull)
            factory<List<Int>?> { listOf(1) }
        }

        assertEquals(listOf(1), customSome.some<List<Int>?>())
    }

    @Test
    fun `exact type registration applies to a generic data class property`() {
        val customSome = someSetup {
            factory<List<Int>> { listOf(42) }
        }

        data class Holder(val items: List<Int>)
        assertEquals(listOf(42), customSome.some<Holder>().items)
    }

    @Test
    fun `explicit KType factory applies at runtime`() {
        val elementType = typeOf<String>()
        val customSome = someSetup {
            factory(List::class.createType(listOf(KTypeProjection.invariant(elementType)))) {
                listOf("runtime-type")
            }
        }

        assertEquals(listOf("runtime-type"), customSome.some<List<String>>())
    }

    @Test
    fun `type factory takes precedence over a class factory`() {
        val customSome = someSetup {
            factory(List::class) { listOf("class-factory") }
            factory<List<Int>> { listOf(7) }
        }

        assertEquals(listOf(7), customSome.some<List<Int>>())
        assertEquals(listOf("class-factory"), customSome.some<List<String>>())
    }

    @Test
    fun `per-call configuration can override a type factory`() {
        val baseSome = someSetup {
            factory<List<Int>> { listOf(1) }
        }

        val overridden = baseSome.invoke<List<Int>> {
            factory<List<Int>> { listOf(2) }
        }

        assertEquals(listOf(2), overridden)
        assertEquals(listOf(1), baseSome.some<List<Int>>())
    }

    @Test
    fun `aggregated configs work with custom type factories`() {
        data class Product(val name: String, val price: Double)

        // Base config with custom type factory
        val baseSome = someSetup {
            factory(String::class) { "base-string" }
        }

        val result1: Product = baseSome()
        assertEquals("base-string", result1.name)

        // Aggregate with another custom type factory - should override in the aggregated config
        // This should NOT mutate the base config
        val result2: Product = baseSome {
            factory(String::class) { "overridden-string" }
        }
        assertEquals("overridden-string", result2.name)

        // Base config should NOT be mutated, so it will still use the original type factory
        val result3: Product = baseSome()
        assertEquals("base-string", result3.name)
    }
}
