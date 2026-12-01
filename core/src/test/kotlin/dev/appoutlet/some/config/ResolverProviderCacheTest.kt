package dev.appoutlet.some.config

import dev.appoutlet.some.test.CountingResolverProvider
import java.util.concurrent.Callable
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import kotlin.random.Random
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class ResolverProviderCacheTest {
    @BeforeTest
    fun resetCache() {
        ResolverProviderCache.reset()
        CountingResolverProvider.reset()
    }

    @Test
    fun `providers are instantiated once across configurations`() {
        SomeConfig().buildResolvers()
        val instantiationsAfterFirstBuild = CountingResolverProvider.instantiations.get()

        SomeConfig().buildResolvers()
        SomeConfig().buildResolvers()

        assertEquals(1, instantiationsAfterFirstBuild)
        assertEquals(instantiationsAfterFirstBuild, CountingResolverProvider.instantiations.get())
    }

    @Test
    fun `createResolvers runs on every build with the current arguments`() {
        val config = SomeConfig()
        val firstRandom = Random(1)
        val secondRandom = Random(2)

        config.buildResolvers(firstRandom)
        config.buildResolvers(secondRandom)

        assertEquals(2, CountingResolverProvider.createCalls.get())
        assertEquals(1, CountingResolverProvider.instantiations.get())
        val recordedRandoms = CountingResolverProvider.randoms
        assertSame(firstRandom, recordedRandoms[0])
        assertSame(secondRandom, recordedRandoms[1])
    }

    @Test
    fun `concurrent builds discover providers once`() {
        val barrier = CyclicBarrier(THREAD_COUNT)
        val executor = Executors.newFixedThreadPool(THREAD_COUNT)

        try {
            val tasks = List(THREAD_COUNT) { index ->
                Callable {
                    barrier.await()
                    SomeConfig().buildResolvers(Random(index))
                }
            }
            executor.invokeAll(tasks).forEach { it.get() }
        } finally {
            executor.shutdownNow()
        }

        assertEquals(1, CountingResolverProvider.instantiations.get())
        assertEquals(THREAD_COUNT, CountingResolverProvider.createCalls.get())
    }

    private companion object {
        const val THREAD_COUNT = 16
    }
}
