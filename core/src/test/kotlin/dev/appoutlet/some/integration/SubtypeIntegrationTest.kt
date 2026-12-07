package dev.appoutlet.some.integration

import dev.appoutlet.some.config.NullableStrategy
import dev.appoutlet.some.exception.SomeInstantiationException
import dev.appoutlet.some.exception.SomeMissingSubtypeException
import dev.appoutlet.some.exception.SomeSubtypeMappingException
import dev.appoutlet.some.exception.SomeUnresolvableTypeException
import dev.appoutlet.some.some
import dev.appoutlet.some.someSetup
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SubtypeIntegrationTest {
    sealed interface Payment {
        data class Card(val last4: String) : Payment
        data class Cash(val currency: String) : Payment
    }

    abstract class Animal {
        abstract val name: String
    }

    data class Dog(override val name: String, val age: Int) : Animal()

    interface Greeter {
        val message: String
    }

    data class Greeting(override val message: String) : Greeter

    open class Pet

    data class Cat(val name: String) : Pet()

    data class Order(val id: Int, val payment: Payment)

    data class Envelope(val greeter: Greeter)

    @Test
    fun `subtype mapping is deterministic for sealed parents`() {
        val somePayments = someSetup {
            subType<Payment, Payment.Card>()
        }

        val results = List(50) { somePayments.some<Payment>() }

        results.forEach { payment ->
            val card = assertIs<Payment.Card>(payment)
            assertTrue(card.last4.isNotEmpty())
        }
    }

    @Test
    fun `subtype mapping resolves abstract classes`() {
        val someAnimals = someSetup {
            subType<Animal, Dog>()
        }

        val animal = someAnimals.some<Animal>()

        assertIs<Dog>(animal)
        assertTrue(animal.name.isNotEmpty())
    }

    @Test
    fun `subtype mapping resolves non-sealed interfaces`() {
        val someGreeters = someSetup {
            subType<Greeter, Greeting>()
        }

        val greeter = someGreeters.some<Greeter>()

        assertIs<Greeting>(greeter)
        assertTrue(greeter.message.isNotEmpty())
    }

    @Test
    fun `subtype mapping forces a concrete parent to its subclass`() {
        val somePets = someSetup {
            subType<Pet, Cat>()
        }

        val pet = somePets.some<Pet>()

        assertIs<Cat>(pet)
        assertTrue(pet.name.isNotEmpty())
    }

    @Test
    fun `subtype mapping applies to nested properties`() {
        val someOrders = someSetup {
            subType<Payment, Payment.Cash>()
        }

        val order = someOrders.some<Order>()

        assertIs<Payment.Cash>(order.payment)
        assertTrue(order.payment.currency.isNotEmpty())
    }

    @Test
    fun `subtype mapping applies to collection elements`() {
        val someAnimals = someSetup {
            subType<Animal, Dog>()
        }

        val animals = someAnimals.some<List<Animal>>()

        assertTrue(animals.isNotEmpty())
        assertTrue(animals.all { it is Dog })
    }

    @Test
    fun `subtype mapping applies to nullable parent requests`() {
        val somePayments = someSetup {
            strategy(NullableStrategy.NeverNull)
            subType<Payment, Payment.Card>()
        }

        val payment = somePayments.some<Payment?>()

        assertIs<Payment.Card>(payment)
    }

    @Test
    fun `parent factory takes precedence over a subtype mapping`() {
        val animal = some<Animal> {
            factory(Animal::class) { Dog("class-factory-dog", 3) }
            subType<Animal, Dog>()
        }

        assertEquals("class-factory-dog", animal.name)
    }

    @Test
    fun `exact type factory takes precedence over a subtype mapping`() {
        val animal = some<Animal> {
            factory<Animal> { Dog("exact-factory-dog", 4) }
            subType<Animal, Dog>()
        }

        assertEquals("exact-factory-dog", animal.name)
    }

    @Test
    fun `property factories apply to the mapped subtype`() {
        val someAnimals = someSetup {
            subType<Animal, Dog>()
            property(Dog::name) { "Rex" }
        }

        assertEquals("Rex", someAnimals.some<Animal>().name)
    }

    @Test
    fun `per-call subtype mapping is isolated from the base setup`() {
        val base = someSetup()

        val dog = base.invoke<Animal> {
            subType<Animal, Dog>()
        }

        assertIs<Dog>(dog)
        assertFailsWith<SomeUnresolvableTypeException> { base.some<Animal>() }
    }

    @Test
    fun `non-sealed interface without a subtype fails asking for one`() {
        val exception = assertFailsWith<SomeMissingSubtypeException> { someSetup().some<Greeter>() }

        val message = assertNotNull(exception.message)
        assertContains(message, "subType<Greeter, YourImplementation>()")
        assertContains(message, "factory<Greeter> { ... }")
    }

    @Test
    fun `non-sealed interface without a subtype fails the same way when nullable values are disabled`() {
        val someGreeters = someSetup {
            strategy(NullableStrategy.NeverNull)
        }

        assertFailsWith<SomeMissingSubtypeException> { someGreeters.some<Greeter?>() }
    }

    @Test
    fun `nested non-sealed interface without a subtype reports the missing subtype`() {
        val exception = assertFailsWith<SomeInstantiationException> { someSetup().some<Envelope>() }

        assertContains(assertNotNull(exception.message), "subType<Greeter, YourImplementation>()")
    }

    @Test
    fun `nested non-sealed interface resolves once a subtype is mapped`() {
        val someEnvelopes = someSetup {
            subType<Greeter, Greeting>()
        }

        assertIs<Greeting>(someEnvelopes.some<Envelope>().greeter)
    }

    @Test
    fun `abstract class without a subtype keeps the generic error pointing at factory and subType`() {
        val exception = assertFailsWith<SomeUnresolvableTypeException> { someSetup().some<Animal>() }

        val message = assertNotNull(exception.message)
        assertContains(message, "factory<T> { ... }")
        assertContains(message, "subType<Parent, Child>()")
        assertFalse(message.contains("register"))
    }

    @Test
    fun `self subtype mapping fails with a clear error`() {
        assertFailsWith<SomeSubtypeMappingException> {
            some<Greeter> {
                subType<Greeter, Greeter>()
            }
        }
    }
}
