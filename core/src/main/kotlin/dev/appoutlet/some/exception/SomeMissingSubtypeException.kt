package dev.appoutlet.some.exception

import kotlin.reflect.KClass
import kotlin.reflect.KType

/**
 * Thrown when a non-sealed interface is requested and nothing tells Some how to create it.
 *
 * Some can pick a random subclass of a sealed interface, but a non-sealed interface has no known implementations, so
 * it needs a subtype mapping, or a factory when the implementations cannot be referenced, for example because they
 * are `internal` to another module.
 *
 * @param interfaceClass The interface that could not be resolved.
 * @param type The requested type, including any type arguments.
 */
class SomeMissingSubtypeException(
    interfaceClass: KClass<*>,
    type: KType,
) : Exception(buildMessage(interfaceClass, type))

private fun buildMessage(interfaceClass: KClass<*>, type: KType): String {
    val name = interfaceClass.simpleName ?: interfaceClass.java.name

    return "No subtype configured for interface $type. Some cannot create a non-sealed interface on its own. " +
        "Map it to an implementation using subType<$name, YourImplementation>() in someSetup { ... }, " +
        "or register a factory using factory<$name> { ... }."
}
