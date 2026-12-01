package dev.appoutlet.some.resolver

import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

private sealed interface CachedShape {
    data class Circle(val radius: Int) : CachedShape

    data object Empty : CachedShape

    sealed interface Polygon : CachedShape {
        data class Square(val side: Int) : Polygon

        sealed class Triangle : Polygon {
            data object Equilateral : Triangle()

            data object Scalene : Triangle()
        }
    }
}

private sealed class OtherCachedSealed {
    data class First(val value: Int) : OtherCachedSealed()

    data class Second(val value: String) : OtherCachedSealed()
}

private sealed class ConcurrentCachedSealed {
    data class Alpha(val value: Int) : ConcurrentCachedSealed()

    data class Beta(val value: Long) : ConcurrentCachedSealed()
}

class SealedClassResolverCacheTest {
    @Test
    fun `leafSubclassesFor reuses the cached list for the same sealed class`() {
        val first = SealedClassResolverCache.leafSubclassesFor(CachedShape::class)
        val second = SealedClassResolverCache.leafSubclassesFor(CachedShape::class)

        assertSame(first, second)
    }

    @Test
    fun `leafSubclassesFor flattens nested sealed hierarchies to leaves`() {
        val leaves = SealedClassResolverCache.leafSubclassesFor(CachedShape::class)

        assertEquals(
            setOf(
                CachedShape.Circle::class,
                CachedShape.Empty::class,
                CachedShape.Polygon.Square::class,
                CachedShape.Polygon.Triangle.Equilateral::class,
                CachedShape.Polygon.Triangle.Scalene::class,
            ),
            leaves.toSet(),
        )
        assertTrue(CachedShape.Polygon::class !in leaves)
        assertTrue(CachedShape.Polygon.Triangle::class !in leaves)
    }

    @Test
    fun `leafSubclassesFor keeps distinct sealed classes independent`() {
        val shapeLeaves = SealedClassResolverCache.leafSubclassesFor(CachedShape::class)
        val otherLeaves = SealedClassResolverCache.leafSubclassesFor(OtherCachedSealed::class)

        assertEquals(
            setOf(OtherCachedSealed.First::class, OtherCachedSealed.Second::class),
            otherLeaves.toSet(),
        )
        assertTrue(shapeLeaves.none { it in otherLeaves })
        assertTrue(otherLeaves.none { it in shapeLeaves })
    }

    @Test
    fun `leafSubclassesFor is safe when shared across threads`() {
        val executor = Executors.newFixedThreadPool(4)

        try {
            val tasks = List(32) {
                Callable { SealedClassResolverCache.leafSubclassesFor(ConcurrentCachedSealed::class) }
            }
            val results = executor.invokeAll(tasks).map { it.get() }

            assertTrue(results.all { it === results.first() })
            assertEquals(
                setOf(ConcurrentCachedSealed.Alpha::class, ConcurrentCachedSealed.Beta::class),
                results.first().toSet(),
            )
        } finally {
            executor.shutdownNow()
        }
    }
}
