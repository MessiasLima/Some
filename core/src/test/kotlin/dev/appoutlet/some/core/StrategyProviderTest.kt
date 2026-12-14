package dev.appoutlet.some.core

import dev.appoutlet.some.config.CollectionStrategy
import dev.appoutlet.some.config.NullableStrategy
import dev.appoutlet.some.config.StringStrategy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StrategyProviderTest {
    @Test
    fun `strategyProviderOf with no strategies returns null for every key`() {
        val provider = strategyProviderOf()

        assertNull(provider[NullableStrategy::class])
        assertNull(provider.get<StringStrategy>())
    }

    @Test
    fun `strategyProviderOf returns a registered strategy`() {
        val strategy = CollectionStrategy(3)
        val provider = strategyProviderOf(strategy)

        assertEquals(strategy, provider[CollectionStrategy::class])
    }

    @Test
    fun `strategyProviderOf registers sealed variants under their parent key`() {
        val provider = strategyProviderOf(NullableStrategy.NeverNull, StringStrategy.Uuid)

        assertEquals(NullableStrategy.NeverNull, provider.get<NullableStrategy>())
        assertEquals(StringStrategy.Uuid, provider.get<StringStrategy>())
    }

    @Test
    fun `strategyProviderOf keeps the last strategy when keys repeat`() {
        val provider = strategyProviderOf(StringStrategy.Uuid, StringStrategy.Readable)

        assertEquals(StringStrategy.Readable, provider.get<StringStrategy>())
    }
}
