package dev.appoutlet.some.exception

import kotlin.reflect.KType

class SomeUnresolvableTypeException(type: KType) :
    Exception(
        "No resolver found for type $type. Register a factory using SomeConfigBuilder.factory<T> { ... } or " +
            "factory(T::class) { ... }. For an abstract class or interface, you can also map it to a concrete " +
            "type using subType<Parent, Child>()."
    )
