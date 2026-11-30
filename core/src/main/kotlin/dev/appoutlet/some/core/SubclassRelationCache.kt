package dev.appoutlet.some.core

import java.util.concurrent.ConcurrentHashMap
import kotlin.reflect.KClass
import kotlin.reflect.full.isSubclassOf

internal object SubclassRelationCache {
    private val relations = ConcurrentHashMap<Relation, Boolean>()

    fun isSubclassOf(subclass: KClass<*>, superclass: KClass<*>): Boolean {
        return relations.computeIfAbsent(Relation(subclass, superclass)) {
            subclass.isSubclassOf(superclass)
        }
    }

    private data class Relation(
        val subclass: KClass<*>,
        val superclass: KClass<*>,
    )
}

internal fun KClass<*>.isSubclassOfCached(base: KClass<*>): Boolean {
    return SubclassRelationCache.isSubclassOf(this, base)
}
